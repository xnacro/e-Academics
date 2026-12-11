export const apiOrigin = (import.meta.env.VITE_API_ORIGIN ?? (import.meta.env.DEV ? 'http://localhost:5000' : '')).replace(/\/+$/, '')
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
  if (!code) throw new Error('Missing Google handoff code')
  const response = await fetch(apiOrigin + '/api/auth/token', {
    method: 'POST',
    cache: 'no-store',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ code }),
  })
  if (!response.ok) throw new Error('Google session exchange failed')
  const { accessToken } = await response.json()
  if (!accessToken) throw new Error('Missing access token')
  return accessToken
}

