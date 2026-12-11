import { apiOrigin, CONNECTION_WAIT_MESSAGE } from '../../../services/httpClient'

export { apiOrigin }
const intentKey = 'eacademics.google.intent'
export const googleSignInUrl = apiOrigin + '/oauth2/authorization/google'

export function rememberIntent(intent) {
  sessionStorage.setItem(intentKey, intent)
}

export function takeIntent() {
  const intent = sessionStorage.getItem(intentKey)
  sessionStorage.removeItem(intentKey)
  return ['login', 'register'].includes(intent) ? intent : null
}

export function parseGoogleCallback(hash) {
  if (hash === '#google-failed') return { type: 'failed', code: '' }
  if (hash === '#google-complete') return { type: 'complete', code: '' }
  if (typeof hash === 'string' && hash.startsWith('#google-complete=')) {
    try {
      return { type: 'complete', code: decodeURIComponent(hash.slice('#google-complete='.length)) }
    } catch {
      return { type: 'complete', code: '' }
    }
  }
  return null
}

export async function exchangeGoogleSession(code) {
  if (!code) throw new Error(CONNECTION_WAIT_MESSAGE)
  const response = await fetch(apiOrigin + '/api/auth/token', {
    method: 'POST',
    cache: 'no-store',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ code }),
  }).catch(() => {
    throw new Error(CONNECTION_WAIT_MESSAGE)
  })
  if (!response.ok) throw new Error(CONNECTION_WAIT_MESSAGE)
  const { accessToken } = await response.json()
  if (!accessToken) throw new Error(CONNECTION_WAIT_MESSAGE)
  return accessToken
}

