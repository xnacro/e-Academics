import {
  apiRequest,
  buildQuery,
  downloadCsvFile,
} from '../../../services/httpClient'

export const getCampusContext = (token) => apiRequest('/account/campus-context', 'GET', token)
export const listDepartments = (token, activeOnly = true) =>
  apiRequest('/departments' + buildQuery({ activeOnly }), 'GET', token)
export const listSemesters = (token, activeOnly = true) =>
  apiRequest('/semesters' + buildQuery({ activeOnly }), 'GET', token)

export const submitStudentEnrollment = (token, payload) =>
  apiRequest('/students', 'POST', token, payload)
export const updateStudentEnrollment = (token, id, payload) =>
  apiRequest(`/students/${id}`, 'PUT', token, payload)
export const listDepartmentStudents = (token, { departmentId, status, activeOnly = true } = {}) =>
  apiRequest('/students' + buildQuery({
    departmentId,
    status: status && status !== 'ALL' ? status : '',
    activeOnly,
  }), 'GET', token)
export const verifyOrRejectStudent = (token, id, payload) =>
  apiRequest(`/students/${id}/verify`, 'PATCH', token, payload)
export const getStudentVerificationLogs = (token, id) =>
  apiRequest(`/students/${id}/verification-logs`, 'GET', token)

export const getStudentVisibleClasses = (token, userId) =>
  apiRequest(`/faculty-classes/for-student/${userId}`, 'GET', token)
export const joinClassByCode = (token, studentUserId, joinCode) =>
  apiRequest('/faculty-classes/join', 'POST', token, { studentUserId, joinCode })
export const listFacultyClasses = (token, facultyId, activeOnly = true) =>
  apiRequest('/faculty-classes' + buildQuery({ facultyId, activeOnly }), 'GET', token)
export const submitFacultySelfRequest = (token, payload) =>
  apiRequest('/faculty/request', 'POST', token, payload)
export const updateFacultySelfRequest = (token, payload) =>
  apiRequest('/faculty/request', 'PUT', token, payload)
export const cancelFacultySelfRequest = (token) =>
  apiRequest('/faculty/request', 'DELETE', token)
export const createFacultyClass = (token, payload) =>
  apiRequest('/faculty-classes', 'POST', token, payload)
export const updateFacultyClass = (token, id, payload) =>
  apiRequest(`/faculty-classes/${id}`, 'PUT', token, payload)
export const toggleFacultyClassStatus = (token, id, active) =>
  apiRequest(`/faculty-classes/${id}/status`, 'PATCH', token, { active })

export const getStudentTimetable = (token, userId) =>
  apiRequest(`/timetable-slots/for-student/${userId}`, 'GET', token)
export const listFacultyTimetable = (token, facultyId, activeOnly = false) =>
  apiRequest('/timetable-slots' + buildQuery({ facultyId, activeOnly }), 'GET', token)
export const createTimetableSlot = (token, payload) =>
  apiRequest('/timetable-slots', 'POST', token, payload)
export const toggleTimetableSlotStatus = (token, id, active) =>
  apiRequest(`/timetable-slots/${id}/status`, 'PATCH', token, { active })

export const getStudentOpenSessions = (token, userId) =>
  apiRequest(`/attendance-sessions/for-student/${userId}`, 'GET', token)
export const getStudentHistory = (token, userId) =>
  apiRequest(`/attendance-sessions/student-history/${userId}`, 'GET', token)
export const getStudentSummary = (token, userId) =>
  apiRequest(`/attendance-sessions/student-summary/${userId}`, 'GET', token)
export const getStudentAttendanceCalendar = (token, userId, filters = {}) =>
  apiRequest(`/attendance-sessions/student-calendar/${userId}` + buildQuery(filters), 'GET', token)
export const markAttendance = (token, sessionId, payload) =>
  apiRequest(`/attendance-sessions/${sessionId}/mark`, 'POST', token, payload)

export const getClassAttendanceReport = (token, facultyClassId, filters = {}, options = {}) =>
  apiRequest(
    `/faculty-classes/${facultyClassId}/attendance-report` + buildQuery(filters),
    'GET',
    token,
    undefined,
    undefined,
    options,
  )
export const downloadClassAttendanceReportCsv = (token, facultyClassId, filters = {}, filename = 'class-attendance-report.csv') =>
  downloadCsvFile(
    `/faculty-classes/${facultyClassId}/attendance-report/export` + buildQuery(filters),
    token,
    filename,
  )

export const listFacultySessions = (token, facultyId) =>
  apiRequest('/attendance-sessions' + buildQuery({ facultyId }), 'GET', token)
export const startAttendanceSession = (token, payload) =>
  apiRequest('/attendance-sessions', 'POST', token, payload)
export const regenerateSessionOtp = (token, sessionId, otpValidityMinutes = 5) =>
  apiRequest(`/attendance-sessions/${sessionId}/regenerate-otp`, 'POST', token, { otpValidityMinutes })
export const recordSessionHeadcount = (token, sessionId, actorUserId, physicalHeadcount) =>
  apiRequest(`/attendance-sessions/${sessionId}/headcount`, 'PATCH', token, {
    actorUserId,
    physicalHeadcount,
  })
export const closeAttendanceSession = (token, sessionId, payload) =>
  apiRequest(`/attendance-sessions/${sessionId}/close`, 'POST', token, payload)
export const cancelAttendanceSession = (token, sessionId) =>
  apiRequest(`/attendance-sessions/${sessionId}/cancel`, 'POST', token)
export const getSessionRecords = (token, sessionId, options = {}) =>
  apiRequest(`/attendance-sessions/${sessionId}/records`, 'GET', token, undefined, undefined, options)
export const getSessionSheet = (token, sessionId) =>
  apiRequest(`/attendance-sessions/${sessionId}/sheet`, 'GET', token)
export const getSessionReconciliation = (token, sessionId, options = {}) =>
  apiRequest(`/attendance-sessions/${sessionId}/reconciliation`, 'GET', token, undefined, undefined, options)
export const overrideAttendanceRecord = (token, sessionId, payload) =>
  apiRequest(`/attendance-sessions/${sessionId}/override`, 'POST', token, payload)

export const downloadFacultyCsv = (token, filters = {}) =>
  downloadCsvFile('/attendance-sessions/export' + buildQuery(filters), token, 'attendance-report.csv')

export function captureBrowserLocation() {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) {
      const error = new Error('GPS location is unavailable in this browser.')
      error.locationCode = 'GPS_UNAVAILABLE'
      reject(error)
      return
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        resolve({
          latitude: pos.coords.latitude,
          longitude: pos.coords.longitude,
          gpsAccuracyMeters: Math.max(1, Number(pos.coords.accuracy) || 15),
          locationCapturedAt: new Date(pos.timestamp || Date.now()).toISOString(),
        })
      },
      (err) => {
        if (err.code === err.PERMISSION_DENIED) {
          const error = new Error('Allow location access to verify you are on campus before marking attendance.')
          error.locationCode = 'PERMISSION_DENIED'
          reject(error)
        } else {
          const error = new Error('Unable to read your current GPS fix. Move near a window or try again.')
          error.locationCode = 'GPS_UNAVAILABLE'
          reject(error)
        }
      },
      { enableHighAccuracy: true, timeout: 12000, maximumAge: 15000 },
    )
  })
}
