import { useMemo, useState } from 'react'
import {
  assignFaculty,
  grantAdmin,
  listUsers,
  updateAccountStatus,
  updateAdminStatus,
} from '../services/adminApi'

const ROLE_FILTERS = [
  { id: 'ALL', label: 'All Users' },
  { id: 'UNASSIGNED', label: 'Unassigned' },
  { id: 'PENDING_STUDENT', label: 'Pending Student' },
  { id: 'STUDENT', label: 'Students' },
  { id: 'CR', label: 'CR' },
  { id: 'FACULTY', label: 'Faculty' },
  { id: 'ADMIN', label: 'Admins' },
]

export function UsersTab({
  token,
  access,
  users,
  admins,
  departments,
  onUsersChange,
  onRefreshAll,
  onNotify,
}) {
  const [query, setQuery] = useState('')
  const [roleFilter, setRoleFilter] = useState('ALL')
  const [busyKey, setBusyKey] = useState('')
  const [facultyTarget, setFacultyTarget] = useState(null)
  const [facultyForm, setFacultyForm] = useState({ departmentId: '', employeeCode: '', designation: '' })
  const [adminTarget, setAdminTarget] = useState(null)
  const [adminForm, setAdminForm] = useState({ superAdmin: false, notes: '' })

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
        assignedByUserId: access.userId,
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

  function openAdminModal(user) {
    setAdminTarget(user)
    setAdminForm({ superAdmin: false, notes: '' })
  }

  async function submitGrantAdmin(event) {
    event.preventDefault()
    if (!adminTarget) return
    setBusyKey('grant-admin')
    try {
      await grantAdmin(token, {
        userId: adminTarget.userId,
        superAdmin: adminForm.superAdmin,
        notes: adminForm.notes.trim() || null,
      })
      onNotify('success', `Granted admin access to ${adminTarget.email}.`)
      setAdminTarget(null)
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
        `${adminRow.active ? 'Revoked' : 'Restored'} admin access for ${adminRow.email}.`,
      )
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusyKey('')
    }
  }

  return (
    <>
      <div className="adm-card">
        <div className="adm-card-header">
          <div>
            <h3 className="adm-title">Registered Accounts & Role Assignment</h3>
            <span className="adm-muted">
              Promote registered users to Faculty, grant Admin privileges, or manage account access.
            </span>
          </div>
          <div className="adm-row">
            <input
              className="adm-input"
              style={{ width: 240 }}
              placeholder="Search email, name, roll, dept..."
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter') applySearch()
              }}
            />
            <select
              className="adm-select"
              style={{ width: 160 }}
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
              Search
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
                <th>Campus Info</th>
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
                  <tr key={u.userId}>
                    <td>
                      <div><strong>{u.displayName || u.username || 'Unnamed User'}</strong></div>
                      <div className="adm-muted">{u.email || '—'}</div>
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
                        {u.superAdmin && <span className="adm-badge adm-badge-purple">SUPER ADMIN</span>}
                        {u.admin && !u.superAdmin && <span className="adm-badge adm-badge-purple">ADMIN</span>}
                        {u.faculty && (
                          <span className="adm-badge adm-badge-blue">
                            FACULTY ({u.facultyDepartmentCode}){!u.facultyActive ? ' INACTIVE' : ''}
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
                        {!u.admin && !u.faculty && !u.student && (
                          <span className="adm-badge adm-badge-gray">UNASSIGNED</span>
                        )}
                      </div>
                    </td>
                    <td>
                      <div>{u.collegeName || '—'}</div>
                      <div className="adm-muted">
                        {u.student
                          ? `${u.studentRollNumber} · ${u.studentBatchLabel || ''} · ${u.studentDepartmentCode}`
                          : u.branch || '—'}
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
                        {!u.admin && u.accountStatus === 'ACTIVE' && (
                          <button
                            type="button"
                            className="adm-btn adm-btn-sm"
                            onClick={() => openAdminModal(u)}
                          >
                            Grant Admin
                          </button>
                        )}
                        {u.userId !== access.userId && (
                          u.accountStatus === 'ACTIVE' ? (
                            <button
                              type="button"
                              className="adm-btn adm-btn-sm adm-btn-danger"
                              disabled={busyKey === 'acct-' + u.userId}
                              onClick={() => handleAccountStatus(u, 'SUSPENDED')}
                            >
                              Suspend
                            </button>
                          ) : (
                            <button
                              type="button"
                              className="adm-btn adm-btn-sm adm-btn-success"
                              disabled={busyKey === 'acct-' + u.userId}
                              onClick={() => handleAccountStatus(u, 'ACTIVE')}
                            >
                              Activate
                            </button>
                          )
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

      <div className="adm-card">
        <div className="adm-card-header">
          <h3 className="adm-title">Admin Role Registry</h3>
        </div>
        <div className="adm-table-wrap">
          <table className="adm-table">
            <thead>
              <tr>
                <th>Admin</th>
                <th>Level</th>
                <th>Assigned By</th>
                <th>Notes</th>
                <th>Status</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {admins.map((a) => (
                <tr key={a.id}>
                  <td>
                    <div><strong>{a.displayName || a.username || 'Admin'}</strong></div>
                    <div className="adm-muted">{a.email}</div>
                  </td>
                  <td>
                    <span className={`adm-badge ${a.superAdmin ? 'adm-badge-purple' : 'adm-badge-blue'}`}>
                      {a.superAdmin ? 'SUPER ADMIN' : 'ADMIN'}
                    </span>
                  </td>
                  <td className="adm-muted">{a.assignedByName || 'Bootstrap'}</td>
                  <td className="adm-muted">{a.notes || '—'}</td>
                  <td>
                    <span className={`adm-badge ${a.active ? 'adm-badge-green' : 'adm-badge-gray'}`}>
                      {a.active ? 'ACTIVE' : 'REVOKED'}
                    </span>
                  </td>
                  <td>
                    {a.userId !== access.userId && (!a.superAdmin || access.superAdmin) && (
                      <button
                        type="button"
                        className={`adm-btn adm-btn-sm ${a.active ? 'adm-btn-danger' : 'adm-btn-success'}`}
                        disabled={busyKey === 'admin-' + a.id}
                        onClick={() => handleAdminToggle(a)}
                      >
                        {a.active ? 'Revoke' : 'Restore'}
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {facultyTarget && (
        <div className="adm-modal-backdrop" role="dialog" aria-modal="true">
          <div className="adm-modal">
            <div className="adm-card-header">
              <h3 className="adm-title">Assign Faculty Role</h3>
              <button type="button" className="adm-btn adm-btn-sm" onClick={() => setFacultyTarget(null)}>
                Close
              </button>
            </div>
            <p className="adm-muted">
              Assigning <strong>{facultyTarget.displayName || facultyTarget.email}</strong> ({facultyTarget.email})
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
                    <option key={d.id} value={d.id}>{d.code} — {d.name}</option>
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
                  {busyKey === 'assign-faculty' ? 'Saving...' : 'Assign Faculty'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {adminTarget && (
        <div className="adm-modal-backdrop" role="dialog" aria-modal="true">
          <div className="adm-modal">
            <div className="adm-card-header">
              <h3 className="adm-title">Grant Admin Access</h3>
              <button type="button" className="adm-btn adm-btn-sm" onClick={() => setAdminTarget(null)}>
                Close
              </button>
            </div>
            <p className="adm-muted">
              Granting access to <strong>{adminTarget.displayName || adminTarget.email}</strong>
            </p>
            <form onSubmit={submitGrantAdmin} className="adm-field" style={{ gap: 10 }}>
              {access.superAdmin && (
                <label className="adm-row" style={{ cursor: 'pointer' }}>
                  <input
                    type="checkbox"
                    checked={adminForm.superAdmin}
                    onChange={(e) => setAdminForm({ ...adminForm, superAdmin: e.target.checked })}
                  />
                  <span>Grant Super Admin privileges</span>
                </label>
              )}
              <div className="adm-field">
                <label>Notes (optional)</label>
                <input
                  className="adm-input"
                  placeholder="Department coordinator / registrar"
                  value={adminForm.notes}
                  onChange={(e) => setAdminForm({ ...adminForm, notes: e.target.value })}
                />
              </div>
              <div className="adm-row" style={{ justifyContent: 'flex-end', marginTop: 6 }}>
                <button type="button" className="adm-btn" onClick={() => setAdminTarget(null)}>
                  Cancel
                </button>
                <button type="submit" className="adm-btn adm-btn-primary" disabled={busyKey === 'grant-admin'}>
                  {busyKey === 'grant-admin' ? 'Granting...' : 'Grant Admin'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </>
  )
}
