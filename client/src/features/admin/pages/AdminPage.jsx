import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Icon } from '../../../components/Icon'
import {
  changeOwnAdminPassword,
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
  { id: 'overview', label: 'Overview', icon: 'grid' },
  { id: 'users', label: 'Users & Roles', icon: 'users' },
  { id: 'academics', label: 'Academics Setup', icon: 'building' },
  { id: 'people', label: 'Faculty & Students', icon: 'shieldCheck' },
  { id: 'sessions', label: 'Sessions & Export', icon: 'clipboard' },
  { id: 'audit', label: 'Audit Logs', icon: 'fileText' },
]

function AdminWorkspaceSkeleton() {
  return (
    <div className="adm-shell" aria-busy="true" aria-label="Loading admin console">
      <header className="adm-topbar">
        <div className="adm-brand">
          <span className="adm-brand-icon" aria-hidden="true">
            <Icon name="shieldCheck" />
          </span>
          <span>e-Campus Admin</span>
          <span className="adm-skel-pill is-dark" aria-hidden="true" />
        </div>
        <div className="adm-row" aria-hidden="true">
          <span className="adm-skel-pill is-dark is-wide" />
          <span className="adm-skel-pill is-dark" />
        </div>
        <div className="adm-async-track is-bottom" aria-hidden="true">
          <span className="adm-async-bar" />
        </div>
      </header>

      <main className="adm-main">
        <div className="adm-tabs adm-skel-tabs" aria-hidden="true">
          {[0, 1, 2, 3, 4, 5].map((i) => (
            <span key={i} className="adm-skel-tab" />
          ))}
        </div>

        <div className="adm-hero-banner adm-skel-hero" aria-hidden="true">
          <div style={{ flex: 1, minWidth: 220, display: 'grid', gap: 10 }}>
            <span className="adm-skel-line w-sm" />
            <span className="adm-skel-line w-lg" />
          </div>
          <div className="adm-row">
            <span className="adm-skel-btn" />
            <span className="adm-skel-btn" />
          </div>
        </div>

        <div className="adm-grid-kpi" aria-hidden="true">
          {[0, 1, 2, 3, 4, 5].map((i) => (
            <div key={i} className="adm-kpi">
              <div className="adm-kpi-top">
                <span className="adm-skel-line w-sm" />
                <span className="adm-skel-square" />
              </div>
              <span className="adm-skel-num" />
              <span className="adm-skel-line w-md" />
            </div>
          ))}
        </div>

        <div className="adm-grid-2" aria-hidden="true">
          {[0, 1].map((card) => (
            <div key={card} className="adm-card">
              <div className="adm-card-header">
                <span className="adm-skel-line w-md" />
                <span className="adm-skel-btn" />
              </div>
              <div className="adm-skel-rows">
                {[0, 1, 2, 3].map((row) => (
                  <span key={row} className="adm-skel-row" />
                ))}
              </div>
            </div>
          ))}
        </div>
      </main>
    </div>
  )
}

export function AdminPage({ token, initialAccess = null, onSignOut }) {
  const [tab, setTab] = useState('overview')
  const [loading, setLoading] = useState(true)
  const [refreshing, setRefreshing] = useState(false)
  const [access, setAccess] = useState(initialAccess)
  const [accessError, setAccessError] = useState('')
  const [notice, setNotice] = useState(null)
  const [showCreateAdmin, setShowCreateAdmin] = useState(false)
  const [changePwdOpen, setChangePwdOpen] = useState(false)
  const [pwdForm, setPwdForm] = useState({ currentPassword: '', newPassword: '', confirmPassword: '' })
  const [showPwdFields, setShowPwdFields] = useState({ current: false, next: false, confirm: false })
  const [pwdBusy, setPwdBusy] = useState(false)
  const [pwdError, setPwdError] = useState('')
  const [auditQuery, setAuditQuery] = useState('')
  const [auditAction, setAuditAction] = useState('ALL')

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

  const noticeTimerRef = useRef(null)

  useEffect(() => {
    return () => {
      if (noticeTimerRef.current) clearTimeout(noticeTimerRef.current)
    }
  }, [])

  const notify = useCallback((type, message) => {
    if (!message) return
    if (noticeTimerRef.current) clearTimeout(noticeTimerRef.current)
    setNotice({ id: Date.now(), type: type || 'success', message })
    noticeTimerRef.current = setTimeout(() => {
      setNotice(null)
    }, 3600)
  }, [])

  const dismissNotice = useCallback(() => {
    if (noticeTimerRef.current) clearTimeout(noticeTimerRef.current)
    setNotice(null)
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
      notify('success', 'Admin workspace synced.')
    } catch (err) {
      notify('error', err.message)
    } finally {
      setRefreshing(false)
    }
  }

  function openCreateAdminFlow() {
    setTab('users')
    setShowCreateAdmin(true)
  }

  function openChangePasswordModal() {
    setPwdForm({ currentPassword: '', newPassword: '', confirmPassword: '' })
    setShowPwdFields({ current: false, next: false, confirm: false })
    setPwdError('')
    setChangePwdOpen(true)
  }

  function closeChangePasswordModal() {
    if (pwdBusy) return
    setChangePwdOpen(false)
    setPwdForm({ currentPassword: '', newPassword: '', confirmPassword: '' })
    setPwdError('')
  }

  async function submitChangeOwnPassword(event) {
    event.preventDefault()
    if (pwdBusy) return
    setPwdError('')

    if (pwdForm.newPassword.length < 8) {
      setPwdError('New password must be at least 8 characters.')
      return
    }
    if (pwdForm.newPassword !== pwdForm.confirmPassword) {
      setPwdError('New password and confirmation do not match.')
      return
    }
    if (pwdForm.currentPassword === pwdForm.newPassword) {
      setPwdError('New password must be different from your current password.')
      return
    }

    setPwdBusy(true)
    try {
      await changeOwnAdminPassword(token, {
        currentPassword: pwdForm.currentPassword,
        newPassword: pwdForm.newPassword,
      })
      setChangePwdOpen(false)
      setPwdForm({ currentPassword: '', newPassword: '', confirmPassword: '' })
      notify('success', 'Your password has been updated.')
      void getAuditLogs(token, 60).then(setAuditLogs).catch(() => {})
    } catch (err) {
      setPwdError(err.message || 'Unable to update password.')
    } finally {
      setPwdBusy(false)
    }
  }

  const auditActions = useMemo(() => {
    const unique = Array.from(new Set(auditLogs.map((l) => l.action).filter(Boolean)))
    return unique.sort()
  }, [auditLogs])

  const filteredAuditLogs = useMemo(() => {
    const needle = auditQuery.trim().toLowerCase()
    return auditLogs.filter((l) => {
      if (auditAction !== 'ALL' && l.action !== auditAction) return false
      if (!needle) return true
      const text = [l.actorName, l.actorLoginId, l.action, l.targetType, l.summary]
        .filter(Boolean)
        .join(' ')
        .toLowerCase()
      return text.includes(needle)
    })
  }, [auditLogs, auditQuery, auditAction])

  if (loading) {
    return <AdminWorkspaceSkeleton />
  }

  if (accessError) {
    return (
      <div className="adm-login-wrap">
        <div className="adm-login-card">
          <div className="adm-login-hero">
            <div className="adm-login-emblem" style={{ background: '#dc2626' }} aria-hidden="true">
              <Icon name="lock" />
            </div>
            <div>
              <span className="adm-login-kicker">Connection Issue</span>
              <h2 className="adm-login-title">Admin Console Unavailable</h2>
            </div>
          </div>
          <div className="adm-alert adm-alert-error">{accessError}</div>
          <div className="adm-row" style={{ justifyContent: 'flex-end' }}>
            <button type="button" className="adm-btn" onClick={onSignOut}>
              <Icon name="logOut" />
              <span>Sign Out</span>
            </button>
            <button type="button" className="adm-btn adm-btn-primary" onClick={retryInitialLoad}>
              <Icon name="refresh" />
              <span>Retry</span>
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
          <div className="adm-login-hero">
            <div className="adm-login-emblem" aria-hidden="true">
              <Icon name="lock" />
            </div>
            <div>
              <span className="adm-login-kicker">403 · Restricted</span>
              <h2 className="adm-login-title">Admin Access Required</h2>
              <p className="adm-login-sub">
                Admin operator privileges are required to open this console.
              </p>
            </div>
          </div>
          <div className="adm-row" style={{ justifyContent: 'flex-end' }}>
            <button type="button" className="adm-btn" onClick={onSignOut}>
              <Icon name="logOut" />
              <span>Sign Out</span>
            </button>
            <a href="/" className="adm-btn adm-btn-primary">
              <Icon name="home" />
              <span>Back to Campus Portal</span>
            </a>
          </div>
        </div>
      </div>
    )
  }

  const pendingStudentsList = students.filter((s) => s.verificationStatus === 'PENDING' && s.active)
  const pendingFacultyList = faculty.filter((f) => f.verificationStatus === 'PENDING' && f.active)
  const totalPendingPeople = pendingStudentsList.length + pendingFacultyList.length
  const managedAdminsCount = admins.filter((a) => !a.superAdmin).length

  return (
    <div className="adm-shell">
      <header className="adm-topbar">
        <div className="adm-brand">
          <span className="adm-brand-icon" aria-hidden="true">
            <Icon name="shieldCheck" />
          </span>
          <span>e-Campus Admin</span>
          <span className={`adm-badge ${access.superAdmin ? 'adm-badge-purple' : 'adm-badge-blue'}`}>
            {access.superAdmin ? 'SUPER ADMIN' : 'ADMIN'}
          </span>
        </div>

        <div className="adm-row">
          <span className="adm-operator-chip" title={access.loginId}>
            <Icon name="user" />
            <span>{access.displayName}</span>
          </span>
          {access.superAdmin && (
            <button
              type="button"
              className="adm-btn adm-btn-primary adm-btn-sm"
              onClick={openCreateAdminFlow}
            >
              <span>+ Create Admin</span>
            </button>
          )}
          {!access.superAdmin && (
            <button
              type="button"
              className="adm-btn adm-btn-dark adm-btn-sm"
              onClick={openChangePasswordModal}
            >
              <Icon name="lock" />
              <span>Change Password</span>
            </button>
          )}
          <button
            type="button"
            className="adm-btn adm-btn-dark adm-btn-sm"
            disabled={refreshing}
            onClick={refreshDataOnly}
          >
            <span className={refreshing ? 'adm-spin-icon' : ''} aria-hidden="true">
              <Icon name="refresh" />
            </span>
            <span>{refreshing ? 'Syncing...' : 'Refresh'}</span>
          </button>
          <a href="/" className="adm-btn adm-btn-dark adm-btn-sm">
            <Icon name="home" />
            <span>e-Campus</span>
          </a>
          <button type="button" className="adm-btn adm-btn-danger adm-btn-sm" onClick={onSignOut}>
            <Icon name="logOut" />
            <span>Sign Out</span>
          </button>
        </div>
        {refreshing && (
          <div className="adm-async-track is-bottom" aria-hidden="true">
            <span className="adm-async-bar" />
          </div>
        )}
      </header>

      <main className="adm-main">
        <nav className="adm-tabs" aria-label="Admin sections">
          {TABS.map((t) => (
            <button
              key={t.id}
              type="button"
              className={`adm-tab ${tab === t.id ? 'is-active' : ''}`}
              onClick={() => setTab(t.id)}
            >
              <Icon name={t.icon} />
              <span>{t.label}</span>
              {t.id === 'people' && totalPendingPeople > 0 && (
                <span className="adm-tab-pill">{totalPendingPeople}</span>
              )}
              {t.id === 'users' && access.superAdmin && managedAdminsCount > 0 && (
                <span className="adm-tab-pill" style={{ background: '#e0e7ff', color: '#3730a3' }}>
                  {managedAdminsCount} admins
                </span>
              )}
            </button>
          ))}
        </nav>

        {tab === 'overview' && overview && (
          <>
            <section className="adm-hero-banner" aria-label="Admin quick actions">
              <div>
                <h2>Welcome back, {access.displayName}</h2>
                <p>
                  {access.superAdmin
                    ? 'You have Super Admin privileges: manage campus academics, verify faculty and students, and provision new Admins.'
                    : 'Manage verification requests, user statuses, academic structure, and attendance reports.'}
                </p>
              </div>
              <div className="adm-row">
                {access.superAdmin && (
                  <button type="button" className="adm-btn adm-btn-primary" onClick={openCreateAdminFlow}>
                    <Icon name="shieldCheck" />
                    <span>+ Create New Admin</span>
                  </button>
                )}
                <button type="button" className="adm-btn" onClick={() => setTab('sessions')}>
                  <Icon name="download" />
                  <span>Sessions & Export</span>
                </button>
              </div>
            </section>

            {pendingFacultyList.length > 0 && (
              <div className="adm-alert adm-alert-warn" role="status">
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
              <button type="button" className="adm-kpi is-clickable" onClick={() => setTab('users')}>
                <div className="adm-kpi-top">
                  <span className="adm-kpi-label">Registered Accounts</span>
                  <span className="adm-kpi-icon tone-blue" aria-hidden="true"><Icon name="users" /></span>
                </div>
                <div className="adm-kpi-value">{overview.totalAccounts}</div>
                <div className="adm-kpi-sub">{overview.activeAccounts} active · {overview.activeAdmins} admins</div>
              </button>

              <button type="button" className="adm-kpi is-clickable" onClick={() => setTab('academics')}>
                <div className="adm-kpi-top">
                  <span className="adm-kpi-label">Departments</span>
                  <span className="adm-kpi-icon tone-indigo" aria-hidden="true"><Icon name="building" /></span>
                </div>
                <div className="adm-kpi-value">{overview.activeDepartments}</div>
                <div className="adm-kpi-sub">{overview.totalDepartments} total configured</div>
              </button>

              <button type="button" className="adm-kpi is-clickable" onClick={() => setTab('academics')}>
                <div className="adm-kpi-top">
                  <span className="adm-kpi-label">Years & Semesters</span>
                  <span className="adm-kpi-icon tone-purple" aria-hidden="true"><Icon name="calendar" /></span>
                </div>
                <div className="adm-kpi-value">{overview.activeSemesters}</div>
                <div className="adm-kpi-sub">{overview.totalAcademicYears} academic years · {overview.totalSemesters} semesters</div>
              </button>

              <button type="button" className="adm-kpi is-clickable" onClick={() => setTab('people')}>
                <div className="adm-kpi-top">
                  <span className="adm-kpi-label">Faculty</span>
                  <span className="adm-kpi-icon tone-amber" aria-hidden="true"><Icon name="shieldCheck" /></span>
                </div>
                <div className="adm-kpi-value">{overview.activeFaculty}</div>
                <div className="adm-kpi-sub">{overview.pendingFaculty || 0} pending · {overview.totalFaculty} total records</div>
              </button>

              <button type="button" className="adm-kpi is-clickable" onClick={() => setTab('people')}>
                <div className="adm-kpi-top">
                  <span className="adm-kpi-label">Students</span>
                  <span className="adm-kpi-icon tone-green" aria-hidden="true"><Icon name="cap" /></span>
                </div>
                <div className="adm-kpi-value">{overview.verifiedStudents}</div>
                <div className="adm-kpi-sub">{overview.pendingStudents} pending · {overview.totalStudents} total</div>
              </button>

              <button type="button" className="adm-kpi is-clickable" onClick={() => setTab('sessions')}>
                <div className="adm-kpi-top">
                  <span className="adm-kpi-label">Classes & Live Sessions</span>
                  <span className="adm-kpi-icon tone-teal" aria-hidden="true"><Icon name="barChart" /></span>
                </div>
                <div className="adm-kpi-value">{overview.openAttendanceSessions}</div>
                <div className="adm-kpi-sub">open now · {overview.activeClasses} active classes</div>
              </button>
            </div>

            <div className="adm-grid-2">
              <div className="adm-card">
                <div className="adm-card-header">
                  <div className="adm-title-wrap">
                    <span className="adm-head-icon tone-amber" aria-hidden="true"><Icon name="shieldCheck" /></span>
                    <h3 className="adm-title">Pending Faculty Requests ({pendingFacultyList.length})</h3>
                  </div>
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
                  <div className="adm-title-wrap">
                    <span className="adm-head-icon tone-green" aria-hidden="true"><Icon name="cap" /></span>
                    <h3 className="adm-title">Pending Student Verifications ({pendingStudentsList.length})</h3>
                  </div>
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
                  <div className="adm-title-wrap">
                    <span className="adm-head-icon tone-purple" aria-hidden="true"><Icon name="fileText" /></span>
                    <h3 className="adm-title">Recent Activity</h3>
                  </div>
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
            showCreateAdmin={showCreateAdmin}
            onOpenCreateAdmin={() => setShowCreateAdmin(true)}
            onCloseCreateAdmin={() => setShowCreateAdmin(false)}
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
              <div className="adm-title-wrap">
                <span className="adm-head-icon tone-purple" aria-hidden="true"><Icon name="fileText" /></span>
                <h3 className="adm-title">Audit Logs ({filteredAuditLogs.length})</h3>
              </div>
              <div className="adm-row">
                <div className="adm-input-wrap" style={{ width: 220 }}>
                  <span className="adm-input-icon" aria-hidden="true"><Icon name="search" /></span>
                  <input
                    className="adm-input has-icon"
                    placeholder="Filter actor, target, summary..."
                    value={auditQuery}
                    onChange={(e) => setAuditQuery(e.target.value)}
                  />
                </div>
                <select
                  className="adm-select"
                  style={{ width: 190 }}
                  value={auditAction}
                  onChange={(e) => setAuditAction(e.target.value)}
                >
                  <option value="ALL">All Actions</option>
                  {auditActions.map((act) => (
                    <option key={act} value={act}>{act}</option>
                  ))}
                </select>
              </div>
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
                  {filteredAuditLogs.length === 0 ? (
                    <tr>
                      <td colSpan={5} className="adm-muted">No matching audit logs found.</td>
                    </tr>
                  ) : (
                    filteredAuditLogs.map((l) => (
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

      {changePwdOpen && (
        <div className="adm-modal-backdrop" role="dialog" aria-modal="true">
          <div className="adm-modal">
            {pwdBusy && (
              <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
            )}
            <div className="adm-card-header">
              <div className="adm-title-wrap">
                <span className="adm-head-icon tone-amber" aria-hidden="true"><Icon name="lock" /></span>
                <div>
                  <h3 className="adm-title">Change Password</h3>
                  <span className="adm-muted">Update your sign-in password.</span>
                </div>
              </div>
              <button type="button" className="adm-btn adm-btn-sm" disabled={pwdBusy} onClick={closeChangePasswordModal}>
                Close
              </button>
            </div>

            {pwdError && (
              <div className="adm-alert adm-alert-error" role="alert">
                <span>{pwdError}</span>
              </div>
            )}

            <form onSubmit={submitChangeOwnPassword} className="adm-field" style={{ gap: 11 }}>
              <div className="adm-field">
                <label htmlFor="adm-cur-pwd">Current Password</label>
                <div className="adm-input-wrap">
                  <span className="adm-input-icon" aria-hidden="true"><Icon name="lock" /></span>
                  <input
                    id="adm-cur-pwd"
                    className="adm-input has-icon has-eye"
                    type={showPwdFields.current ? 'text' : 'password'}
                    required
                    autoComplete="current-password"
                    placeholder="Enter current password"
                    value={pwdForm.currentPassword}
                    onChange={(e) => setPwdForm((p) => ({ ...p, currentPassword: e.target.value }))}
                  />
                  <button
                    type="button"
                    className="adm-eye-btn"
                    onClick={() => setShowPwdFields((s) => ({ ...s, current: !s.current }))}
                    aria-label={showPwdFields.current ? 'Hide password' : 'Show password'}
                  >
                    <Icon name={showPwdFields.current ? 'eyeOff' : 'eye'} />
                  </button>
                </div>
              </div>

              <div className="adm-field">
                <label htmlFor="adm-new-pwd">New Password (min 8 characters)</label>
                <div className="adm-input-wrap">
                  <span className="adm-input-icon" aria-hidden="true"><Icon name="lock" /></span>
                  <input
                    id="adm-new-pwd"
                    className="adm-input has-icon has-eye"
                    type={showPwdFields.next ? 'text' : 'password'}
                    required
                    minLength={8}
                    maxLength={128}
                    autoComplete="new-password"
                    placeholder="At least 8 characters"
                    value={pwdForm.newPassword}
                    onChange={(e) => setPwdForm((p) => ({ ...p, newPassword: e.target.value }))}
                  />
                  <button
                    type="button"
                    className="adm-eye-btn"
                    onClick={() => setShowPwdFields((s) => ({ ...s, next: !s.next }))}
                    aria-label={showPwdFields.next ? 'Hide password' : 'Show password'}
                  >
                    <Icon name={showPwdFields.next ? 'eyeOff' : 'eye'} />
                  </button>
                </div>
              </div>

              <div className="adm-field">
                <label htmlFor="adm-confirm-pwd">Confirm New Password</label>
                <div className="adm-input-wrap">
                  <span className="adm-input-icon" aria-hidden="true"><Icon name="lock" /></span>
                  <input
                    id="adm-confirm-pwd"
                    className="adm-input has-icon has-eye"
                    type={showPwdFields.confirm ? 'text' : 'password'}
                    required
                    minLength={8}
                    maxLength={128}
                    autoComplete="new-password"
                    placeholder="Re-enter new password"
                    value={pwdForm.confirmPassword}
                    onChange={(e) => setPwdForm((p) => ({ ...p, confirmPassword: e.target.value }))}
                  />
                  <button
                    type="button"
                    className="adm-eye-btn"
                    onClick={() => setShowPwdFields((s) => ({ ...s, confirm: !s.confirm }))}
                    aria-label={showPwdFields.confirm ? 'Hide password' : 'Show password'}
                  >
                    <Icon name={showPwdFields.confirm ? 'eyeOff' : 'eye'} />
                  </button>
                </div>
              </div>

              <div className="adm-row" style={{ justifyContent: 'flex-end', marginTop: 6 }}>
                <button type="button" className="adm-btn" disabled={pwdBusy} onClick={closeChangePasswordModal}>
                  Cancel
                </button>
                <button type="submit" className="adm-btn adm-btn-primary" disabled={pwdBusy}>
                  {pwdBusy && <span className="adm-spinner is-sm" aria-hidden="true" />}
                  {pwdBusy ? 'Updating...' : 'Update Password'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {notice?.message && (
        <div className="adm-snackbar-wrap" aria-live="polite" aria-atomic="true">
          <div className={`adm-snackbar ${notice.type === 'error' ? 'tone-error' : ''}`} role="status">
            <span className="adm-snackbar-icon" aria-hidden="true">
              <Icon name={notice.type === 'error' ? 'lock' : 'check'} />
            </span>
            <span>{notice.message}</span>
            <button
              type="button"
              className="adm-snackbar-close"
              onClick={dismissNotice}
              aria-label="Dismiss notification"
            >
              ×
            </button>
          </div>
        </div>
      )}
    </div>
  )
}
