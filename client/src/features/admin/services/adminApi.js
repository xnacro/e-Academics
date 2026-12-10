import { apiOrigin } from '../../auth/services/googleAuth'

function buildQuery(params) {
  const search = new URLSearchParams()
  for (const [key, value] of Object.entries(params || {})) {
    if (value !== undefined && value !== null && value !== '') {
      search.set(key, String(value))
    }
  }
  const qs = search.toString()
  return qs ? '?' + qs : ''
}

async function parseErrorMessage(response) {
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
  if (response.status === 403) return 'Admin permissions are required for this action.'
  return 'Request failed (' + response.status + ')'
}

async function apiRequest(path, method, token, body) {
  const headers = {}
  if (token) headers.Authorization = 'Bearer ' + token
  if (body !== undefined) headers['Content-Type'] = 'application/json'

  const response = await fetch(apiOrigin + '/api' + path, {
    method,
    headers,
    cache: 'no-store',
    body: body !== undefined ? JSON.stringify(body) : undefined,
  }).catch(() => {
    throw new Error('Cannot reach backend server. Check that the server is running.')
  })

  if (!response.ok) {
    const err = new Error(await parseErrorMessage(response))
    err.status = response.status
    throw err
  }
  if (response.status === 204) return null
  return response.json()
}

export const loginAdmin = (payload) => apiRequest('/admin/auth/login', 'POST', null, payload)
export const getCallerAccess = (token) => apiRequest('/admin/me', 'GET', token)
export const getOverview = (token) => apiRequest('/admin/overview', 'GET', token)
export const listUsers = (token, { query, role } = {}) =>
  apiRequest('/admin/users' + buildQuery({ query, role }), 'GET', token)
export const updateAccountStatus = (token, userId, status) =>
  apiRequest(`/admin/users/${userId}/status`, 'PATCH', token, { status })
export const listAdmins = (token, activeOnly = false) =>
  apiRequest('/admin/admins' + buildQuery({ activeOnly }), 'GET', token)
export const grantAdmin = (token, payload) => apiRequest('/admin/admins', 'POST', token, payload)
export const updateAdminStatus = (token, adminId, active) =>
  apiRequest(`/admin/admins/${adminId}/status`, 'PATCH', token, { active })
export const resetAdminPassword = (token, adminId, password) =>
  apiRequest(`/admin/admins/${adminId}/password`, 'PATCH', token, { password })
export const getAuditLogs = (token, limit = 60) =>
  apiRequest('/admin/audit-logs' + buildQuery({ limit }), 'GET', token)

export const listDepartments = (token, activeOnly = false) =>
  apiRequest('/departments' + buildQuery({ activeOnly }), 'GET', token)
export const createDepartment = (token, payload) => apiRequest('/departments', 'POST', token, payload)
export const updateDepartment = (token, id, payload) => apiRequest(`/departments/${id}`, 'PUT', token, payload)
export const toggleDepartmentStatus = (token, id, active) =>
  apiRequest(`/departments/${id}/status`, 'PATCH', token, { active })

export const listAcademicYears = (token, activeOnly = false) =>
  apiRequest('/academic-years' + buildQuery({ activeOnly }), 'GET', token)
export const createAcademicYear = (token, payload) => apiRequest('/academic-years', 'POST', token, payload)
export const setCurrentAcademicYear = (token, id) =>
  apiRequest(`/academic-years/${id}/set-current`, 'PATCH', token)
export const toggleAcademicYearStatus = (token, id, active) =>
  apiRequest(`/academic-years/${id}/status`, 'PATCH', token, { active })

export const listSemesters = (token, academicYearId = null, activeOnly = false) =>
  apiRequest('/semesters' + buildQuery({ academicYearId, activeOnly }), 'GET', token)
export const createSemester = (token, payload) => apiRequest('/semesters', 'POST', token, payload)
export const toggleSemesterStatus = (token, id, active) =>
  apiRequest(`/semesters/${id}/status`, 'PATCH', token, { active })

export const listFaculty = (token, departmentId = null, activeOnly = false) =>
  apiRequest('/faculty' + buildQuery({ departmentId, activeOnly }), 'GET', token)
export const assignFaculty = (token, payload) => apiRequest('/faculty', 'POST', token, payload)
export const toggleFacultyStatus = (token, id, active) =>
  apiRequest(`/faculty/${id}/status`, 'PATCH', token, { active })

export const listStudents = (token, filters = {}) =>
  apiRequest('/students' + buildQuery({ activeOnly: false, ...filters }), 'GET', token)
export const verifyStudent = (token, id, payload) =>
  apiRequest(`/students/${id}/verify`, 'PATCH', token, payload)
export const toggleStudentCr = (token, id, cr) =>
  apiRequest(`/admin/students/${id}/cr`, 'PATCH', token, { cr })
export const getStudentVerificationLogs = (token, id) =>
  apiRequest(`/students/${id}/verification-logs`, 'GET', token)

export const listFacultyClasses = (token, facultyId = null, activeOnly = false) =>
  apiRequest('/faculty-classes' + buildQuery({ facultyId, activeOnly }), 'GET', token)
export const listAttendanceSessions = (token, filters = {}) =>
  apiRequest('/attendance-sessions' + buildQuery(filters), 'GET', token)

export async function downloadAttendanceCsv(token, filters = {}) {
  const response = await fetch(
    apiOrigin + '/api/attendance-sessions/export' + buildQuery(filters),
    {
      method: 'GET',
      headers: { Authorization: 'Bearer ' + token },
      cache: 'no-store',
    },
  ).catch(() => {
    throw new Error('Cannot reach backend server.')
  })

  if (!response.ok) {
    throw new Error(await parseErrorMessage(response))
  }
  const blob = await response.blob()
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = 'attendance-report.csv'
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}
