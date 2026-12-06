import { useEffect, useState } from 'react'
import { exchangeGoogleSession, takeIntent } from '../services/googleAuth'

// Spring consumes the handoff once. Share the request across StrictMode effect replays.
let pending
function resumeSession() {
  if (pending) return pending
  const intent = takeIntent()
  if (!intent) return null
  pending = { intent, request: exchangeGoogleSession() }
  return pending
}

export function useGoogleSession() {
  const [session, setSession] = useState({ status: 'idle' })
  useEffect(() => {
    const handoff = resumeSession()
    if (!handoff) return
    let subscribed = true
    const update = (status, token) => {
      if (subscribed) setSession({ status, token, intent: handoff.intent })
    }
    update('pending')
    handoff.request.then(token => update('ready', token), () => update('retry'))
      .finally(() => { pending = null })
    return () => { subscribed = false }
  }, [])
  return { session, dismiss: () => setSession({ status: 'idle' }) }
}
