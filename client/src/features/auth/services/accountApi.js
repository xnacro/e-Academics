import { apiOrigin, CONNECTION_WAIT_MESSAGE } from '../../../services/httpClient'

async function request(path, method, body, token) {
  const headers = {}
  if (body) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = 'Bearer ' + token
  const response = await fetch(apiOrigin + '/api/account/' + path, {
    method, headers, cache: 'no-store', body: body ? JSON.stringify(body) : undefined,
  }).catch(() => { throw new Error(CONNECTION_WAIT_MESSAGE) })
  if (!response.ok) {
    let payload = null
    try { payload = await response.json() } catch { payload = null }
    const messages = {
      400: 'Check the details you entered and try again.',
      401: path === 'login' ? 'Check your email and password.' : 'Your session expired. Sign in again.',
      403: 'This account cannot complete the request.',
      409: 'That email or username is already in use.',
    }
    const fallback = response.status >= 500
      ? CONNECTION_WAIT_MESSAGE
      : (path !== 'login' && payload?.message) || messages[response.status] || CONNECTION_WAIT_MESSAGE
    const err = new Error(fallback)
    err.status = response.status
    err.code = payload?.code
    throw err
  }
  return response.status === 204 ? null : response.json()
}

export const loginWithEmail = (credentials) => request('login', 'POST', credentials)
export const registerWithEmail = (credentials, profile) => request('register', 'POST', { ...credentials, profile })
export const loadProfile = (token) => request('profile', 'GET', null, token)
export const saveProfile = (token, profile) => request('profile', 'PUT', profile, token)
export const checkUsernameAvailability = (username, token) =>
  request('username-available?username=' + encodeURIComponent(username), 'GET', null, token)
