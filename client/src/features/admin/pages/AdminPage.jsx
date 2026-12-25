import { useCallback, useEffect, useRef, useState } from 'react'
import {
  getAuditLogs,
  getCallerAccess,
  getOverview,
  listAcademicYears,
  listAdmins,
  listAttendanceSessions,
  listDepartments,
  listFaculty,
  listFacultyClasses,
  listSemesters,
  listStudents,
  listUsers,
} from '../services/adminApi'
import { AcademicsTab } from '../components/AcademicsTab'
import { PeopleTab } from '../components/PeopleTab'
import { SessionsTab } from '../components/SessionsTab'
import { UsersTab } from '../components/UsersTab'
import '../admin.css'

const TABS = [
  { id: 'overview', label: 'Overview' },
  { id: 'users', label: 'Users & Roles' },
  { id: 'academics', label: 'Academics Setup' },
  { id: 'people', label: 'Faculty & Students' },
  { id: 'sessions', label: 'Sessions & Export' },
  { id: 'audit', label: 'Audit Logs' },
]

export function AdminPage({ token, initialAccess = null, onSignOut }) {
  const [tab, setTab] = useState('overview')
  const [loading, setLoading] = useState(true)
  const [refreshing, setRefreshing] = useState(false)
  const [access, setAccess] = useState(initialAccess)
  const [accessError, setAccessError] = useState('')
  const [notice, setNotice] = useState(null)

  const [overview, setOverview] = useState(null)
  const [users, setUsers] = useState([])
  const [admins, setAdmins] = useState([])
  const [departments, setDepartments] = useState([])
  const [academicYears, setAcademicYears] = useState([])
  const [semesters, setSemesters] = useState([])
  const [faculty, setFaculty] = useState([])
  const [students, setStudents] = useState([])
  const [classes, setClasses] = useState([])
  const [sessions, setSessions] = useState([])
  const [auditLogs, setAuditLogs] = useState([])

  const notify = useCallback((type, message) => {
    setNotice({ type, message })
  }, [])

  const loadWorkspaceData = useCallback(async (isSuperAdmin) => {
    const [
      ov,
      usr,
      adm,
      depts,
      years,
      sems,
      fac,
      studs,
      cls,
      sess,
      logs,
    ] = await Promise.all([
      getOverview(token),
      listUsers(token, { role: 'ALL' }),
      isSuperAdmin ? listAdmins(token, false) : Promise.resolve([]),
      listDepartments(token, false),
      listAcademicYears(token, false),
      listSemesters(token, null, false),
      listFaculty(token, null, false),
      listStudents(token, { activeOnly: false }),
      listFacultyClasses(token, null, false),
      listAttendanceSessions(token, {}),
      getAuditLogs(token, 60),
    ])

    setOverview(ov)
    setUsers(usr)
    setAdmins(adm)
    setDepartments(depts)
    setAcademicYears(years)
    setSemesters(sems)
    setFaculty(fac)
    setStudents(studs)
    setClasses(cls)
    setSessions(sess)
    setAuditLogs(logs)
  }, [token])

  const [reloadNonce, setReloadNonce] = useState(0)
  const onSignOutRef = useRef(onSignOut)

  useEffect(() => {
    onSignOutRef.current = onSignOut
  }, [onSignOut])

  useEffect(() => {
    let active = true
    ;(async () => {
      try {
        const me = await getCallerAccess(token)
        if (!active) return
        setAccess(me)
        setAccessError('')
        await loadWorkspaceData(Boolean(me.superAdmin))
      } catch (err) {
        if (active) {
          if (err?.status === 401) {
            onSignOutRef.current()
            return
          }
          setAccessError(err.message || 'Unable to load admin console.')
        }
      } finally {
        if (active) {
          setLoading(false)
          setRefreshing(false)
        }
      }
    })()
    return () => {
      active = false
    }
  }, [token, reloadNonce, loadWorkspaceData])

  function retryInitialLoad() {
    setLoading(true)
    setAccessError('')
    setReloadNonce((n) => n + 1)
  }

  async function refreshDataOnly() {
    setRefreshing(true)
    try {
      await loadWorkspaceData(Boolean(access?.superAdmin))
    } catch (err) {
      notify('error', err.message)
    } finally {
      setRefreshing(false)
    }
  }

  if (loading) {
    return (
      <div className="adm-login-wrap">
        <div className="adm-login-card" style={{ textAlign: 'center', padding: '28px 24px' }}>
          <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
          <div style={{ display: 'inline-flex', alignItems: 'center', gap: 10, fontWeight: 600 }}>
            <span className="adm-spinner" style={{ color: '#2563eb' }} aria-hidden="true" />
            <span>Loading Admin Console...</span>
          </div>
        </div>
      </div>
    )
  }

  if (accessError) {
    return (
      <div className="adm-login-wrap">
        <div className="adm-login-card">
          <h2 style={{ margin: '0 0 8px', fontSize: 18 }}>Admin Console Unavailable</h2>
          <div className="adm-alert adm-alert-error">{accessError}</div>
          <div className="adm-row">
            <button type="button" className="adm-btn adm-btn-primary" onClick={retryInitialLoad}>
              Retry
            </button>
            <button type="button" className="adm-btn" onClick={onSignOut}>
              Sign Out
            </button>
          </div>
        </div>
      </div>
    )
  }

  if (!access?.adminId) {
    return (
      <div className="adm-login-wrap">
        <div className="adm-login-card">
          <h2 style={{ margin: '0 0 8px', fontSize: 18 }}>403 · Admin Access Required</h2>
          <p className="adm-muted" style={{ margin: '0 0 16px' }}>
            Admin operator privileges are required to view this console.
          </p>
          <div className="adm-row">
            <a href="/" className="adm-btn adm-btn-primary">
              Back to Campus Portal
            </a>
            <button type="button" className="adm-btn" onClick={onSignOut}>
              Sign Out
            </button>
          </div>
        </div>
      </div>
    )
  }

  const pendingStudentsList = students.filter((s) => s.verificationStatus === 'PENDING' && s.active)
  const pendingFacultyList = faculty.filter((f) => f.verificationStatus === 'PENDING' && f.active)
  const totalPendingPeople = pendingStudentsList.length + pendingFacultyList.length

  return (
    <div className="adm-shell">
      <header className="adm-topbar">
        <div className="adm-brand">
          <span>e-Campus Admin</span>
          <span className="adm-badge adm-badge-purple">
            {access.superAdmin ? 'SUPER ADMIN' : 'ADMIN'}
          </span>
        </div>

        <div className="adm-row">
          <span style={{ fontSize: 13, color: '#cbd5e1' }}>
            {access.displayName} ({access.loginId})
          </span>
          <button
            type="button"
            className="adm-btn adm-btn-dark adm-btn-sm"
            disabled={refreshing}
            onClick={refreshDataOnly}
          >
            {refreshing && <span className="adm-spinner is-sm" aria-hidden="true" />}
            {refreshing ? 'Refreshing...' : 'Refresh'}
          </button>
          <a href="/" className="adm-btn adm-btn-dark adm-btn-sm">
            e-Campus
          </a>
          <button type="button" className="adm-btn adm-btn-danger adm-btn-sm" onClick={onSignOut}>
            Sign Out
          </button>
        </div>
        {refreshing && (
          <div className="adm-async-track is-bottom" aria-hidden="true">
            <span className="adm-async-bar" />
          </div>
        )}
      </header>

      <main className="adm-main">
        {notice && (
          <div
            className={`adm-alert ${notice.type === 'error' ? 'adm-alert-error' : 'adm-alert-success'}`}
            role="status"
          >
            <span>{notice.message}</span>
            <button
              type="button"
              className="adm-btn adm-btn-sm"
              onClick={() => setNotice(null)}
            >
              Dismiss
            </button>
          </div>
        )}

        <nav className="adm-tabs" aria-label="Admin sections">
          {TABS.map((t) => (
            <button
              key={t.id}
              type="button"
              className={`adm-tab ${tab === t.id ? 'is-active' : ''}`}
              onClick={() => setTab(t.id)}
            >
              {t.label}
              {t.id === 'people' && totalPendingPeople > 0
                ? ` (${totalPendingPeople} pending)`
                : ''}
            </button>
          ))}
        </nav>

        {tab === 'overview' && overview && (
          <>
            {pendingFacultyList.length > 0 && (
              <div className="adm-alert adm-alert-warn" role="status" style={{ marginBottom: 14 }}>
                <span>
                  <strong>Action needed:</strong> {pendingFacultyList.length} faculty access request(s) awaiting Admin verification before they can access campus tools.
                </span>
                <button
                  type="button"
                  className="adm-btn adm-btn-sm adm-btn-primary"
                  onClick={() => setTab('people')}
                >
                  Review Faculty Requests
                </button>
              </div>
            )}

            <div className="adm-grid-kpi">
              <div className="adm-kpi">
                <div className="adm-kpi-label">Registered Accounts</div>
                <div className="adm-kpi-value">{overview.totalAccounts}</div>
                <div className="adm-kpi-sub">{overview.activeAccounts} active · {overview.activeAdmins} admins</div>
              </div>
              <div className="adm-kpi">
                <div className="adm-kpi-label">Departments</div>
                <div className="adm-kpi-value">{overview.activeDepartments}</div>
                <div className="adm-kpi-sub">{overview.totalDepartments} total configured</div>
              </div>
              <div className="adm-kpi">
                <div className="adm-kpi-label">Years & Semesters</div>
                <div className="adm-kpi-value">{overview.activeSemesters}</div>
                <div className="adm-kpi-sub">{overview.totalAcademicYears} academic years · {overview.totalSemesters} semesters</div>
              </div>
              <div className="adm-kpi">
                <div className="adm-kpi-label">Faculty</div>
                <div className="adm-kpi-value">{overview.activeFaculty}</div>
                <div className="adm-kpi-sub">{overview.pendingFaculty || 0} pending · {overview.totalFaculty} total records</div>
              </div>
              <div className="adm-kpi">
                <div className="adm-kpi-label">Students</div>
                <div className="adm-kpi-value">{overview.verifiedStudents}</div>
                <div className="adm-kpi-sub">{overview.pendingStudents} pending · {overview.totalStudents} total</div>
              </div>
              <div className="adm-kpi">
                <div className="adm-kpi-label">Classes & Live Sessions</div>
                <div className="adm-kpi-value">{overview.openAttendanceSessions}</div>
                <div className="adm-kpi-sub">open now · {overview.activeClasses} active classes</div>
              </div>
            </div>

            <div className="adm-grid-2">
              <div className="adm-card">
                <div className="adm-card-header">
                  <h3 className="adm-title">Pending Faculty Requests ({pendingFacultyList.length})</h3>
                  <button
                    type="button"
                    className="adm-btn adm-btn-sm adm-btn-primary"
                    onClick={() => setTab('people')}
                  >
                    Review Faculty
                  </button>
                </div>
                {pendingFacultyList.length === 0 ? (
                  <p className="adm-muted" style={{ margin: 0 }}>No pending faculty verification requests.</p>
                ) : (
                  <div className="adm-table-wrap">
                    <table className="adm-table">
                      <thead>
                        <tr>
                          <th>Code</th>
                          <th>Name</th>
                          <th>Department</th>
                          <th>Designation</th>
                        </tr>
                      </thead>
                      <tbody>
                        {pendingFacultyList.slice(0, 6).map((f) => (
                          <tr key={f.id}>
                            <td className="adm-mono">{f.employeeCode}</td>
                            <td>{f.displayName || f.username}</td>
                            <td><span className="adm-badge adm-badge-blue">{f.departmentCode}</span></td>
                            <td className="adm-muted">{f.designation}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>

              <div className="adm-card">
                <div className="adm-card-header">
                  <h3 className="adm-title">Pending Student Verifications ({pendingStudentsList.length})</h3>
                  <button
                    type="button"
                    className="adm-btn adm-btn-sm adm-btn-primary"
                    onClick={() => setTab('people')}
                  >
                    Review All
                  </button>
                </div>
                {pendingStudentsList.length === 0 ? (
                  <p className="adm-muted" style={{ margin: 0 }}>All enrolled students are reviewed.</p>
                ) : (
                  <div className="adm-table-wrap">
                    <table className="adm-table">
                      <thead>
                        <tr>
                          <th>Roll</th>
                          <th>Name</th>
                          <th>Branch</th>
                          <th>Batch</th>
                        </tr>
                      </thead>
                      <tbody>
                        {pendingStudentsList.slice(0, 6).map((s) => (
                          <tr key={s.id}>
                            <td className="adm-mono">
                              <div>{s.rollNumber}</div>
                              {s.registrationNumber && (
                                <div className="adm-muted">Reg: {s.registrationNumber}</div>
                              )}
                            </td>
                            <td>{s.displayName}</td>
                            <td><span className="adm-badge adm-badge-blue">{s.departmentCode}</span></td>
                            <td className="adm-muted">{s.batchLabel}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>

              <div className="adm-card">
                <div className="adm-card-header">
                  <h3 className="adm-title">Recent Activity</h3>
                  <button type="button" className="adm-btn adm-btn-sm" onClick={() => setTab('audit')}>
                    Full Log
                  </button>
                </div>
                {auditLogs.length === 0 ? (
                  <p className="adm-muted" style={{ margin: 0 }}>No admin audit events recorded yet.</p>
                ) : (
                  <div className="adm-table-wrap">
                    <table className="adm-table">
                      <thead>
                        <tr>
                          <th>Action</th>
                          <th>Target</th>
                          <th>Summary</th>
                        </tr>
                      </thead>
                      <tbody>
                        {auditLogs.slice(0, 6).map((l) => (
                          <tr key={l.id}>
                            <td><span className="adm-badge adm-badge-gray">{l.action}</span></td>
                            <td className="adm-mono">{l.targetType}</td>
                            <td className="adm-muted">{l.summary || '-'}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </div>
          </>
        )}

        {tab === 'users' && (
          <UsersTab
            token={token}
            access={access}
            users={users}
            admins={admins}
            departments={departments}
            onUsersChange={setUsers}
            onRefreshAll={refreshDataOnly}
            onNotify={notify}
          />
        )}

        {tab === 'academics' && (
          <AcademicsTab
            token={token}
            departments={departments}
            academicYears={academicYears}
            semesters={semesters}
            onRefreshAll={refreshDataOnly}
            onNotify={notify}
          />
        )}

        {tab === 'people' && (
          <PeopleTab
            token={token}
            departments={departments}
            semesters={semesters}
            faculty={faculty}
            students={students}
            onRefreshAll={refreshDataOnly}
            onNotify={notify}
          />
        )}

        {tab === 'sessions' && (
          <SessionsTab
            token={token}
            faculty={faculty}
            classes={classes}
            sessions={sessions}
            onSessionsChange={setSessions}
            onNotify={notify}
          />
        )}

        {tab === 'audit' && (
          <div className="adm-card">
            <div className="adm-card-header">
              <h3 className="adm-title">Audit Logs ({auditLogs.length})</h3>
            </div>
            <div className="adm-table-wrap">
              <table className="adm-table">
                <thead>
                  <tr>
                    <th>Time</th>
                    <th>Actor</th>
                    <th>Action</th>
                    <th>Target</th>
                    <th>Summary</th>
                  </tr>
                </thead>
                <tbody>
                  {auditLogs.length === 0 ? (
                    <tr>
                      <td colSpan={5} className="adm-muted">No audit logs found.</td>
                    </tr>
                  ) : (
                    auditLogs.map((l) => (
                      <tr key={l.id}>
                        <td className="adm-muted">{new Date(l.createdAt).toLocaleString()}</td>
                        <td>
                          <div><strong>{l.actorName}</strong></div>
                          <div className="adm-muted">{l.actorLoginId}</div>
                        </td>
                        <td><span className="adm-badge adm-badge-blue">{l.action}</span></td>
                        <td className="adm-mono">{l.targetType} #{l.targetId}</td>
                        <td>{l.summary || '-'}</td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </main>
    </div>
  )
}
