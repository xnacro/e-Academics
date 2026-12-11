import { useEffect, useState } from 'react'
import { loadProfile } from '../services/accountApi'
import { exchangeGoogleSession, parseGoogleCallback, takeIntent } from '../services/googleAuth'

// Spring consumes the handoff once. Share the request across StrictMode effect replays.
let pending
function resumeSession() {
  if (pending) return pending
  const callback = parseGoogleCallback(window.location.hash)
  const remembered = takeIntent()
  if (!callback) return null
  window.history.replaceState(null, '', window.location.pathname + window.location.search)
  const intent = remembered || 'login'
  if (callback.type === 'failed') {
    pending = { intent, request: Promise.resolve({ status: 'oauth-error' }) }
    return pending
  }
  pending = {
    intent,
    request: exchangeGoogleSession(callback.code).then(async token => {
      try {
        const profile = await loadProfile(token)
        return { status: 'ready', token, profile }
      } catch {
        return { status: 'profile-error', token, profile: null }
      }
    }),
  }
  return pending
}

export function useGoogleSession() {
  const [session, setSession] = useState({ status: 'idle' })
  useEffect(() => {
    const handoff = resumeSession()
    if (!handoff) return
    let subscribed = true
    setSession({ status: 'pending', intent: handoff.intent })
    handoff.request.then(
      result => {
        if (subscribed) setSession({ ...result, intent: handoff.intent })
      },
      () => {
        if (subscribed) setSession({ status: 'retry', intent: handoff.intent })
      },
    ).finally(() => { pending = null })
    return () => { subscribed = false }
  }, [])

  async function retryProfile() {
    if (!session.token) return
    setSession(current => ({ ...current, status: 'pending' }))
    try {
      const profile = await loadProfile(session.token)
      setSession(current => ({ ...current, status: 'ready', profile }))
    } catch {
      setSession(current => ({ ...current, status: 'profile-error' }))
    }
  }

  return { session, retryProfile, dismiss: () => setSession({ status: 'idle' }) }
}
