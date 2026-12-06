import { apiOrigin } from './googleAuth'

async function request(path, method, body, token) {
  const headers = {}
  if (body) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = 'Bearer ' + token
  const response = await fetch(apiOrigin + '/api/account/' + path, {
    method, headers, cache: 'no-store', body: body ? JSON.stringify(body) : undefined,
  }).catch(() => { throw new Error('Cannot reach E-Academics. Check your connection and try again.') })
  if (!response.ok) {
    const messages = {
      400: 'Check the details you entered and try again.',
      401: path === 'login' ? 'Check your email and password.' : 'Your session expired. Sign in again.',
      403: 'This account cannot complete the request.',
      409: 'That email or username is already in use.',
    }
    throw new Error(messages[response.status] || 'The service is unavailable. Please try again.')
  }
  return response.status === 204 ? null : response.json()
}

export const loginWithEmail = (credentials) => request('login', 'POST', credentials)
export const registerWithEmail = (credentials, profile) => request('register', 'POST', { ...credentials, profile })
export const loadProfile = (token) => request('profile', 'GET', null, token)
export const saveProfile = (token, profile) => request('profile', 'PUT', profile, token)
