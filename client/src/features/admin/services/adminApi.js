import {
  apiRequest as baseApiRequest,
  buildQuery,
  downloadCsvFile,
} from '../../../services/httpClient'

const ADMIN_FORBIDDEN = 'Admin permissions are required for this action.'
const apiRequest = (path, method, token, body) =>
  baseApiRequest(path, method, token, body, ADMIN_FORBIDDEN)

export const loginAdmin = (payload) => apiRequest('/admin/auth/login', 'POST', null, payload)
export const getCallerAccess = (token) => apiRequest('/admin/me', 'GET', token)
export const changeOwnAdminPassword = (token, payload) =>
  apiRequest('/admin/me/password', 'PATCH', token, payload)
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
export const verifyFaculty = (token, id, payload) =>
  apiRequest(`/admin/faculty/${id}/verify`, 'PATCH', token, payload)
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

export const downloadAttendanceCsv = (token, filters = {}) =>
  downloadCsvFile(
    '/attendance-sessions/export' + buildQuery(filters),
    token,
    'attendance-report.csv',
    ADMIN_FORBIDDEN,
  )
