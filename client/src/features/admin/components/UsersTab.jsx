import { useMemo, useState } from 'react'
import { Icon } from '../../../components/Icon'
import {
  assignFaculty,
  grantAdmin,
  listUsers,
  resetAdminPassword,
  updateAccountStatus,
  updateAdminStatus,
} from '../services/adminApi'

const ROLE_FILTERS = [
  { id: 'ALL', label: 'All Users' },
  { id: 'UNASSIGNED', label: 'Unassigned' },
  { id: 'PENDING_FACULTY', label: 'Pending Faculty' },
  { id: 'PENDING_STUDENT', label: 'Pending Student' },
  { id: 'STUDENT', label: 'Students' },
  { id: 'CR', label: 'CR' },
  { id: 'FACULTY', label: 'Faculty' },
]

export function UsersTab({
  token,
  access,
  users,
  admins,
  departments,
  showCreateAdmin,
  onOpenCreateAdmin,
  onCloseCreateAdmin,
  onUsersChange,
  onRefreshAll,
  onNotify,
}) {
  const [query, setQuery] = useState('')
  const [roleFilter, setRoleFilter] = useState('ALL')
  const [busyKey, setBusyKey] = useState('')
  const [facultyTarget, setFacultyTarget] = useState(null)
  const [facultyForm, setFacultyForm] = useState({ departmentId: '', employeeCode: '', designation: '' })

  const [localCreateAdmin, setLocalCreateAdmin] = useState(false)
  const [showCreatePassword, setShowCreatePassword] = useState(false)
  const [createAdminForm, setCreateAdminForm] = useState({
    loginId: '',
    displayName: '',
    password: '',
    notes: '',
  })
  const [passwordTarget, setPasswordTarget] = useState(null)
  const [nextAdminPassword, setNextAdminPassword] = useState('')
  const [showResetPassword, setShowResetPassword] = useState(false)

  const isCreateAdminOpen = typeof showCreateAdmin === 'boolean' ? showCreateAdmin : localCreateAdmin

  function openCreateAdminModal() {
    setCreateAdminForm({ loginId: '', displayName: '', password: '', notes: '' })
    setShowCreatePassword(false)
    if (onOpenCreateAdmin) onOpenCreateAdmin()
    else setLocalCreateAdmin(true)
  }

  function closeCreateAdminModal() {
    if (onCloseCreateAdmin) onCloseCreateAdmin()
    else setLocalCreateAdmin(false)
  }

  const activeDepartments = useMemo(
    () => (departments || []).filter((d) => d.active),
    [departments],
  )

  async function applySearch(nextQuery = query, nextRole = roleFilter) {
    setBusyKey('search')
    try {
      const result = await listUsers(token, { query: nextQuery.trim(), role: nextRole })
      onUsersChange(result)
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusyKey('')
    }
  }

  async function handleAccountStatus(user, nextStatus) {
    setBusyKey('acct-' + user.userId)
    try {
      await updateAccountStatus(token, user.userId, nextStatus)
      onNotify('success', `Updated ${user.email || user.username} status to ${nextStatus}.`)
      await applySearch()
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusyKey('')
    }
  }

  function openFacultyModal(user) {
    setFacultyTarget(user)
    setFacultyForm({
      departmentId: activeDepartments[0] ? String(activeDepartments[0].id) : '',
      employeeCode: '',
      designation: 'Assistant Professor',
    })
  }

  async function submitFacultyAssign(event) {
    event.preventDefault()
    if (!facultyTarget) return
    setBusyKey('assign-faculty')
    try {
      await assignFaculty(token, {
        userId: facultyTarget.userId,
        departmentId: Number(facultyForm.departmentId),
        employeeCode: facultyForm.employeeCode.trim(),
        designation: facultyForm.designation.trim(),
      })
      onNotify('success', `Assigned ${facultyTarget.displayName || facultyTarget.email} as Faculty.`)
      setFacultyTarget(null)
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusyKey('')
    }
  }

  async function submitCreateAdmin(event) {
    event.preventDefault()
    setBusyKey('grant-admin')
    try {
      const created = await grantAdmin(token, {
        loginId: createAdminForm.loginId.trim(),
        displayName: createAdminForm.displayName.trim(),
        password: createAdminForm.password,
        notes: createAdminForm.notes.trim() || null,
      })
      onNotify('success', `Created admin ${created.loginId}.`)
      setCreateAdminForm({ loginId: '', displayName: '', password: '', notes: '' })
      closeCreateAdminModal()
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusyKey('')
    }
  }

  async function handleAdminToggle(adminRow) {
    setBusyKey('admin-' + adminRow.id)
    try {
      await updateAdminStatus(token, adminRow.id, !adminRow.active)
      onNotify(
        'success',
        `${adminRow.active ? 'Revoked' : 'Restored'} admin access for ${adminRow.loginId}.`,
      )
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusyKey('')
    }
  }

  async function submitResetPassword(event) {
    event.preventDefault()
    if (!passwordTarget) return
    setBusyKey('reset-pwd-' + passwordTarget.id)
    try {
      await resetAdminPassword(token, passwordTarget.id, nextAdminPassword)
      onNotify('success', `Reset password for ${passwordTarget.loginId}.`)
      setPasswordTarget(null)
      setNextAdminPassword('')
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusyKey('')
    }
  }

  const managedAdmins = admins.filter((a) => !a.superAdmin)

  return (
    <>
      {access.superAdmin ? (
        <div className="adm-card is-admin-featured">
          {busyKey.startsWith('admin-') && (
            <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
          )}
          <div className="adm-card-header">
            <div className="adm-title-wrap">
              <span className="adm-head-icon tone-purple" aria-hidden="true"><Icon name="shieldCheck" /></span>
              <div>
                <h3 className="adm-title">Admin Operators ({managedAdmins.length})</h3>
                <span className="adm-muted">
                  Add delegated Admin logins for /e-apple, revoke access, or reset operator passwords.
                </span>
              </div>
            </div>
            <button type="button" className="adm-btn adm-btn-primary" onClick={openCreateAdminModal}>
              + Create Admin
            </button>
          </div>
          <div className="adm-table-wrap">
            <table className="adm-table">
              <thead>
                <tr>
                  <th>Name</th>
                  <th>Assigned By</th>
                  <th>Last Login</th>
                  <th>Notes</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {managedAdmins.length === 0 ? (
                  <tr>
                    <td colSpan={6} className="adm-muted">
                      No delegated admins created yet. Click &ldquo;+ Create Admin&rdquo; to add one.
                    </td>
                  </tr>
                ) : (
                  managedAdmins.map((a) => (
                    <tr key={a.id} className={busyKey === 'admin-' + a.id ? 'adm-row-updating' : ''}>
                      <td>
                        <div><strong>{a.displayName}</strong></div>
                        <div className="adm-mono adm-muted">{a.loginId}</div>
                      </td>
                      <td className="adm-muted">{a.assignedByName || '-'}</td>
                      <td className="adm-muted">
                        {a.lastLoginAt ? new Date(a.lastLoginAt).toLocaleString() : 'Never'}
                      </td>
                      <td className="adm-muted">{a.notes || '-'}</td>
                      <td>
                        <span className={`adm-badge ${a.active ? 'adm-badge-green' : 'adm-badge-gray'}`}>
                          {a.active ? 'ACTIVE' : 'REVOKED'}
                        </span>
                      </td>
                      <td>
                        <div className="adm-row" style={{ gap: 6 }}>
                          <button
                            type="button"
                            className="adm-btn adm-btn-sm"
                            onClick={() => {
                              setPasswordTarget(a)
                              setNextAdminPassword('')
                              setShowResetPassword(false)
                            }}
                          >
                            Reset Password
                          </button>
                          <button
                            type="button"
                            className={`adm-btn adm-btn-sm ${a.active ? 'adm-btn-danger' : 'adm-btn-success'}`}
                            disabled={busyKey === 'admin-' + a.id}
                            onClick={() => handleAdminToggle(a)}
                          >
                            {busyKey === 'admin-' + a.id && <span className="adm-spinner is-sm" aria-hidden="true" />}
                            {busyKey === 'admin-' + a.id ? 'Updating...' : a.active ? 'Revoke' : 'Restore'}
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      ) : (
        <div className="adm-alert adm-alert-info" role="note">
          <span>
            <strong>Admin Operator Management:</strong> You are signed in as a standard Admin. Only the Super Admin configured via server environment can view or create additional Admin accounts.
          </span>
        </div>
      )}

      <div className="adm-card">
        {(busyKey === 'search' || busyKey.startsWith('acct-')) && (
          <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
        )}
        <div className="adm-card-header">
          <div className="adm-title-wrap">
            <span className="adm-head-icon" aria-hidden="true"><Icon name="users" /></span>
            <h3 className="adm-title">Campus Users ({users.length})</h3>
          </div>
          <div className="adm-row">
            <div className="adm-input-wrap" style={{ width: 250 }}>
              <span className="adm-input-icon" aria-hidden="true"><Icon name="search" /></span>
              <input
                className="adm-input has-icon"
                placeholder="Search email, name, roll, reg no..."
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') applySearch()
                }}
              />
            </div>
            <select
              className="adm-select"
              style={{ width: 165 }}
              value={roleFilter}
              onChange={(e) => {
                const next = e.target.value
                setRoleFilter(next)
                applySearch(query, next)
              }}
            >
              {ROLE_FILTERS.map((f) => (
                <option key={f.id} value={f.id}>{f.label}</option>
              ))}
            </select>
            <button
              type="button"
              className="adm-btn adm-btn-primary"
              disabled={busyKey === 'search'}
              onClick={() => applySearch()}
            >
              {busyKey === 'search' && <span className="adm-spinner is-sm" aria-hidden="true" />}
              {busyKey === 'search' ? 'Searching...' : 'Search'}
            </button>
          </div>
        </div>

        <div className="adm-table-wrap">
          <table className="adm-table">
            <thead>
              <tr>
                <th>User</th>
                <th>Status</th>
                <th>Roles</th>
                <th>Department / College</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {users.length === 0 ? (
                <tr>
                  <td colSpan={5} className="adm-muted">No matching users found.</td>
                </tr>
              ) : (
                users.map((u) => (
                  <tr key={u.userId} className={busyKey === 'acct-' + u.userId ? 'adm-row-updating' : ''}>
                    <td>
                      <div><strong>{u.displayName || u.username || 'Unnamed User'}</strong></div>
                      <div className="adm-muted">{u.email || '-'}</div>
                      {u.username && <div className="adm-mono adm-muted">@{u.username}</div>}
                    </td>
                    <td>
                      <span
                        className={`adm-badge ${
                          u.accountStatus === 'ACTIVE'
                            ? 'adm-badge-green'
                            : u.accountStatus === 'SUSPENDED'
                              ? 'adm-badge-amber'
                              : 'adm-badge-red'
                        }`}
                      >
                        {u.accountStatus}
                      </span>
                    </td>
                    <td>
                      <div className="adm-row" style={{ gap: 4 }}>
                        {u.faculty && (
                          <span
                            className={`adm-badge ${
                              u.facultyVerificationStatus === 'PENDING'
                                ? 'adm-badge-amber'
                                : u.facultyVerificationStatus === 'REJECTED'
                                  ? 'adm-badge-red'
                                  : 'adm-badge-blue'
                            }`}
                          >
                            FACULTY ({u.facultyDepartmentCode}) · {u.facultyVerificationStatus || 'VERIFIED'}
                            {!u.facultyActive ? ' · INACTIVE' : ''}
                          </span>
                        )}
                        {u.student && (
                          <span
                            className={`adm-badge ${
                              u.studentVerificationStatus === 'VERIFIED'
                                ? 'adm-badge-green'
                                : u.studentVerificationStatus === 'PENDING'
                                  ? 'adm-badge-amber'
                                  : 'adm-badge-red'
                            }`}
                          >
                            STUDENT · {u.studentVerificationStatus}
                          </span>
                        )}
                        {u.cr && <span className="adm-badge adm-badge-green">CR</span>}
                        {!u.faculty && !u.student && (
                          <span className="adm-badge adm-badge-gray">UNASSIGNED</span>
                        )}
                      </div>
                    </td>
                    <td>
                      <div>{u.collegeName || '-'}</div>
                      <div className="adm-muted">
                        {u.student
                          ? [
                              u.studentRollNumber,
                              u.studentRegistrationNumber ? `Reg ${u.studentRegistrationNumber}` : '',
                              u.studentBatchLabel,
                              u.studentDepartmentCode,
                            ]
                              .filter(Boolean)
                              .join(' · ')
                          : u.branch || '-'}
                      </div>
                    </td>
                    <td>
                      <div className="adm-row" style={{ gap: 6 }}>
                        {!u.faculty && !u.student && u.accountStatus === 'ACTIVE' && (
                          <button
                            type="button"
                            className="adm-btn adm-btn-sm adm-btn-primary"
                            disabled={activeDepartments.length === 0}
                            onClick={() => openFacultyModal(u)}
                          >
                            Assign Faculty
                          </button>
                        )}
                        {u.accountStatus === 'ACTIVE' ? (
                          <button
                            type="button"
                            className="adm-btn adm-btn-sm adm-btn-danger"
                            disabled={busyKey === 'acct-' + u.userId}
                            onClick={() => handleAccountStatus(u, 'SUSPENDED')}
                          >
                            {busyKey === 'acct-' + u.userId && <span className="adm-spinner is-sm" aria-hidden="true" />}
                            {busyKey === 'acct-' + u.userId ? 'Updating...' : 'Suspend'}
                          </button>
                        ) : (
                          <button
                            type="button"
                            className="adm-btn adm-btn-sm adm-btn-success"
                            disabled={busyKey === 'acct-' + u.userId}
                            onClick={() => handleAccountStatus(u, 'ACTIVE')}
                          >
                            {busyKey === 'acct-' + u.userId && <span className="adm-spinner is-sm" aria-hidden="true" />}
                            {busyKey === 'acct-' + u.userId ? 'Updating...' : 'Activate'}
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {facultyTarget && (
        <div className="adm-modal-backdrop" role="dialog" aria-modal="true">
          <div className="adm-modal">
            {busyKey === 'assign-faculty' && (
              <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
            )}
            <div className="adm-card-header">
              <div className="adm-title-wrap">
                <span className="adm-head-icon" aria-hidden="true"><Icon name="shieldCheck" /></span>
                <h3 className="adm-title">Assign Faculty Role</h3>
              </div>
              <button type="button" className="adm-btn adm-btn-sm" onClick={() => setFacultyTarget(null)}>
                Close
              </button>
            </div>
            <p className="adm-muted">
              <strong>{facultyTarget.displayName || facultyTarget.email}</strong> ({facultyTarget.email})
            </p>
            <form onSubmit={submitFacultyAssign} className="adm-field" style={{ gap: 10 }}>
              <div className="adm-field">
                <label>Department</label>
                <select
                  className="adm-select"
                  required
                  value={facultyForm.departmentId}
                  onChange={(e) => setFacultyForm({ ...facultyForm, departmentId: e.target.value })}
                >
                  {activeDepartments.map((d) => (
                    <option key={d.id} value={d.id}>{d.code} - {d.name}</option>
                  ))}
                </select>
              </div>
              <div className="adm-field">
                <label>Employee Code</label>
                <input
                  className="adm-input"
                  required
                  placeholder="FAC-101"
                  value={facultyForm.employeeCode}
                  onChange={(e) => setFacultyForm({ ...facultyForm, employeeCode: e.target.value })}
                />
              </div>
              <div className="adm-field">
                <label>Designation</label>
                <input
                  className="adm-input"
                  required
                  placeholder="Assistant Professor"
                  value={facultyForm.designation}
                  onChange={(e) => setFacultyForm({ ...facultyForm, designation: e.target.value })}
                />
              </div>
              <div className="adm-row" style={{ justifyContent: 'flex-end', marginTop: 6 }}>
                <button type="button" className="adm-btn" onClick={() => setFacultyTarget(null)}>
                  Cancel
                </button>
                <button type="submit" className="adm-btn adm-btn-primary" disabled={busyKey === 'assign-faculty'}>
                  {busyKey === 'assign-faculty' && <span className="adm-spinner is-sm" aria-hidden="true" />}
                  {busyKey === 'assign-faculty' ? 'Saving...' : 'Assign Faculty'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {isCreateAdminOpen && (
        <div className="adm-modal-backdrop" role="dialog" aria-modal="true">
          <div className="adm-modal">
            {busyKey === 'grant-admin' && (
              <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
            )}
            <div className="adm-card-header">
              <div className="adm-title-wrap">
                <span className="adm-head-icon tone-purple" aria-hidden="true"><Icon name="shieldCheck" /></span>
                <div>
                  <h3 className="adm-title">Create New Admin</h3>
                  <span className="adm-muted">Signs in at /e-apple with these operator credentials.</span>
                </div>
              </div>
              <button type="button" className="adm-btn adm-btn-sm" onClick={closeCreateAdminModal}>
                Close
              </button>
            </div>
            <form onSubmit={submitCreateAdmin} className="adm-field" style={{ gap: 11 }}>
              <div className="adm-field">
                <label>Login ID</label>
                <div className="adm-input-wrap">
                  <span className="adm-input-icon" aria-hidden="true"><Icon name="mail" /></span>
                  <input
                    className="adm-input has-icon"
                    required
                    placeholder="registrar@college.edu"
                    value={createAdminForm.loginId}
                    onChange={(e) => setCreateAdminForm({ ...createAdminForm, loginId: e.target.value })}
                  />
                </div>
              </div>
              <div className="adm-field">
                <label>Full Name</label>
                <div className="adm-input-wrap">
                  <span className="adm-input-icon" aria-hidden="true"><Icon name="user" /></span>
                  <input
                    className="adm-input has-icon"
                    required
                    placeholder="Academic Incharge"
                    value={createAdminForm.displayName}
                    onChange={(e) => setCreateAdminForm({ ...createAdminForm, displayName: e.target.value })}
                  />
                </div>
              </div>
              <div className="adm-field">
                <label>Password (min 8 characters)</label>
                <div className="adm-input-wrap">
                  <span className="adm-input-icon" aria-hidden="true"><Icon name="lock" /></span>
                  <input
                    className="adm-input has-icon has-eye"
                    type={showCreatePassword ? 'text' : 'password'}
                    required
                    minLength={8}
                    maxLength={128}
                    placeholder="At least 8 characters"
                    value={createAdminForm.password}
                    onChange={(e) => setCreateAdminForm({ ...createAdminForm, password: e.target.value })}
                  />
                  <button
                    type="button"
                    className="adm-eye-btn"
                    onClick={() => setShowCreatePassword((prev) => !prev)}
                    aria-label={showCreatePassword ? 'Hide password' : 'Show password'}
                  >
                    <Icon name={showCreatePassword ? 'eyeOff' : 'eye'} />
                  </button>
                </div>
              </div>
              <div className="adm-field">
                <label>Notes (optional)</label>
                <input
                  className="adm-input"
                  placeholder="Department or exam cell lead"
                  value={createAdminForm.notes}
                  onChange={(e) => setCreateAdminForm({ ...createAdminForm, notes: e.target.value })}
                />
              </div>
              <div className="adm-row" style={{ justifyContent: 'flex-end', marginTop: 6 }}>
                <button type="button" className="adm-btn" onClick={closeCreateAdminModal}>
                  Cancel
                </button>
                <button type="submit" className="adm-btn adm-btn-primary" disabled={busyKey === 'grant-admin'}>
                  {busyKey === 'grant-admin' && <span className="adm-spinner is-sm" aria-hidden="true" />}
                  {busyKey === 'grant-admin' ? 'Creating...' : 'Create Admin'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {passwordTarget && (
        <div className="adm-modal-backdrop" role="dialog" aria-modal="true">
          <div className="adm-modal">
            {busyKey === 'reset-pwd-' + passwordTarget.id && (
              <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
            )}
            <div className="adm-card-header">
              <div className="adm-title-wrap">
                <span className="adm-head-icon tone-amber" aria-hidden="true"><Icon name="lock" /></span>
                <h3 className="adm-title">Reset Password</h3>
              </div>
              <button type="button" className="adm-btn adm-btn-sm" onClick={() => setPasswordTarget(null)}>
                Close
              </button>
            </div>
            <p className="adm-muted">
              <strong>{passwordTarget.displayName}</strong> ({passwordTarget.loginId})
            </p>
            <form onSubmit={submitResetPassword} className="adm-field" style={{ gap: 10 }}>
              <div className="adm-field">
                <label>New Password (min 8 characters)</label>
                <div className="adm-input-wrap">
                  <span className="adm-input-icon" aria-hidden="true"><Icon name="lock" /></span>
                  <input
                    className="adm-input has-icon has-eye"
                    type={showResetPassword ? 'text' : 'password'}
                    required
                    minLength={8}
                    maxLength={128}
                    value={nextAdminPassword}
                    onChange={(e) => setNextAdminPassword(e.target.value)}
                  />
                  <button
                    type="button"
                    className="adm-eye-btn"
                    onClick={() => setShowResetPassword((prev) => !prev)}
                    aria-label={showResetPassword ? 'Hide password' : 'Show password'}
                  >
                    <Icon name={showResetPassword ? 'eyeOff' : 'eye'} />
                  </button>
                </div>
              </div>
              <div className="adm-row" style={{ justifyContent: 'flex-end', marginTop: 6 }}>
                <button type="button" className="adm-btn" onClick={() => setPasswordTarget(null)}>
                  Cancel
                </button>
                <button
                  type="submit"
                  className="adm-btn adm-btn-primary"
                  disabled={busyKey === 'reset-pwd-' + passwordTarget.id}
                >
                  {busyKey === 'reset-pwd-' + passwordTarget.id && (
                    <span className="adm-spinner is-sm" aria-hidden="true" />
                  )}
                  {busyKey === 'reset-pwd-' + passwordTarget.id ? 'Saving...' : 'Save Password'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </>
  )
}
