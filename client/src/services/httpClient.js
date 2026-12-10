import { apiOrigin } from '../features/auth/services/googleAuth'

export function buildQuery(params) {
  const search = new URLSearchParams()
  for (const [key, value] of Object.entries(params || {})) {
    if (value !== undefined && value !== null && value !== '') {
      search.set(key, String(value))
    }
  }
  const qs = search.toString()
  return qs ? '?' + qs : ''
}

export async function parseErrorMessage(response, forbiddenFallback = 'Permission denied for this action.') {
  let payload = null
  try {
    payload = await response.json()
  } catch {
    payload = null
  }
  if (payload?.fieldErrors && typeof payload.fieldErrors === 'object') {
    const details = Object.values(payload.fieldErrors).filter(Boolean).join(' ')
    if (details) return details
  }
  if (payload?.message) return payload.message
  if (response.status === 401) return 'Session expired. Please sign in again.'
  if (response.status === 403) return forbiddenFallback
  return 'Request failed (' + response.status + ')'
}

export async function apiRequest(path, method, token, body, forbiddenFallback) {
  const headers = {}
  if (token) headers.Authorization = 'Bearer ' + token
  if (body !== undefined) headers['Content-Type'] = 'application/json'

  const response = await fetch(apiOrigin + '/api' + path, {
    method,
    headers,
    cache: 'no-store',
    body: body !== undefined ? JSON.stringify(body) : undefined,
  }).catch(() => {
    throw new Error('Cannot reach E-Academics backend. Check your connection and try again.')
  })

  if (!response.ok) {
    const err = new Error(await parseErrorMessage(response, forbiddenFallback))
    err.status = response.status
    throw err
  }
  if (response.status === 204) return null
  return response.json()
}

export async function downloadCsvFile(path, token, filename = 'attendance-report.csv', forbiddenFallback) {
  const response = await fetch(apiOrigin + '/api' + path, {
    method: 'GET',
    headers: { Authorization: 'Bearer ' + token },
    cache: 'no-store',
  }).catch(() => {
    throw new Error('Cannot reach E-Academics backend.')
  })

  if (!response.ok) {
    throw new Error(await parseErrorMessage(response, forbiddenFallback))
  }
  const blob = await response.blob()
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}
