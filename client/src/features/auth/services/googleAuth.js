const origin = import.meta.env.VITE_API_ORIGIN ?? (import.meta.env.DEV ? 'http://localhost:8080' : '')
const intentKey = 'eacademics.google.intent'
export const googleSignInUrl = origin + '/oauth2/authorization/google'

export function rememberIntent(intent) {
  sessionStorage.setItem(intentKey, intent)
}

export function takeIntent() {
  const intent = sessionStorage.getItem(intentKey)
  sessionStorage.removeItem(intentKey)
  return ['login', 'register'].includes(intent) ? intent : null
}

export async function exchangeGoogleSession() {
  const options = { credentials: 'include', cache: 'no-store' }
  const csrf = await fetch(origin + '/api/auth/csrf', options)
  if (!csrf.ok) throw new Error('Unable to start the token exchange')
  const { headerName, token } = await csrf.json()
  const response = await fetch(origin + '/api/auth/token', {
    ...options, method: 'POST', headers: { [headerName]: token },
  })
  if (!response.ok) throw new Error('Google session exchange failed')
  const { accessToken } = await response.json()
  if (!accessToken) throw new Error('Missing access token')
  return accessToken
}
