import { useMemo, useState } from 'react'
import { Icon } from '../../../components/Icon'
import {
  getStudentVerificationLogs,
  toggleFacultyStatus,
  toggleStudentCr,
  verifyFaculty,
  verifyStudent,
} from '../services/adminApi'

export function PeopleTab({
  token,
  departments,
  semesters,
  faculty,
  students,
  onRefreshAll,
  onNotify,
}) {
  const [busyKey, setBusyKey] = useState('')
  const [facultyDeptFilter, setFacultyDeptFilter] = useState('')
  const [facultyStatusFilter, setFacultyStatusFilter] = useState('ALL')
  const [facultyReview, setFacultyReview] = useState(null)
  const [facultyApproved, setFacultyApproved] = useState(true)
  const [facultyRemarks, setFacultyRemarks] = useState('')
  const [studentDeptFilter, setStudentDeptFilter] = useState('')
  const [studentSemFilter, setStudentSemFilter] = useState('')
  const [studentStatusFilter, setStudentStatusFilter] = useState('ALL')
  const [reviewTarget, setReviewTarget] = useState(null)
  const [reviewApproved, setReviewApproved] = useState(true)
  const [reviewRemarks, setReviewRemarks] = useState('')
  const [logsModal, setLogsModal] = useState(null)

  const filteredFaculty = useMemo(() => {
    return faculty.filter((f) => {
      if (facultyDeptFilter && String(f.departmentId) !== facultyDeptFilter) return false
      if (facultyStatusFilter !== 'ALL' && f.verificationStatus !== facultyStatusFilter) return false
      return true
    })
  }, [faculty, facultyDeptFilter, facultyStatusFilter])

  const filteredStudents = useMemo(() => {
    return students.filter((s) => {
      if (studentDeptFilter && String(s.departmentId) !== studentDeptFilter) return false
      if (studentSemFilter && String(s.semesterId) !== studentSemFilter) return false
      if (studentStatusFilter !== 'ALL' && s.verificationStatus !== studentStatusFilter) return false
      return true
    })
  }, [students, studentDeptFilter, studentSemFilter, studentStatusFilter])

  async function handleToggleFaculty(f) {
    setBusyKey('fac-' + f.id)
    try {
      await toggleFacultyStatus(token, f.id, !f.active)
      onNotify('success', `Faculty ${f.displayName} marked ${f.active ? 'inactive' : 'active'}.`)
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusyKey('')
    }
  }

  function openFacultyReview(member, approved) {
    setFacultyReview(member)
    setFacultyApproved(approved)
    setFacultyRemarks(approved ? 'Faculty credentials verified by Admin' : '')
  }

  async function submitFacultyReview(event) {
    event.preventDefault()
    if (!facultyReview) return
    setBusyKey('fac-verify-' + facultyReview.id)
    try {
      await verifyFaculty(token, facultyReview.id, {
        approved: facultyApproved,
        remarks: facultyRemarks.trim() || null,
      })
      onNotify(
        'success',
        `${facultyReview.displayName || facultyReview.employeeCode} marked ${facultyApproved ? 'VERIFIED' : 'REJECTED'}.`,
      )
      setFacultyReview(null)
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusyKey('')
    }
  }

  function openReview(student, approved) {
    setReviewTarget(student)
    setReviewApproved(approved)
    setReviewRemarks(approved ? 'Verified by Admin Console' : '')
  }

  async function submitReview(event) {
    event.preventDefault()
    if (!reviewTarget) return
    setBusyKey('verify-' + reviewTarget.id)
    try {
      await verifyStudent(token, reviewTarget.id, {
        approved: reviewApproved,
        remarks: reviewRemarks.trim() || null,
        adminOverride: true,
      })
      onNotify(
        'success',
        `${reviewTarget.displayName || reviewTarget.rollNumber} marked ${
          reviewApproved ? 'VERIFIED (pending attendance promoted)' : 'REJECTED'
        }.`,
      )
      setReviewTarget(null)
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusyKey('')
    }
  }

  async function handleToggleCr(student) {
    setBusyKey('cr-' + student.id)
    try {
      await toggleStudentCr(token, student.id, !student.cr)
      onNotify(
        'success',
        `${student.cr ? 'Removed' : 'Granted'} CR permissions for ${student.rollNumber}.`,
      )
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusyKey('')
    }
  }

  async function openLogs(student) {
    setBusyKey('logs-' + student.id)
    setLogsModal({ student, loading: true, logs: [] })
    try {
      const logs = await getStudentVerificationLogs(token, student.id)
      setLogsModal({ student, loading: false, logs })
    } catch (err) {
      setLogsModal(null)
      onNotify('error', err.message)
    } finally {
      setBusyKey('')
    }
  }

  return (
    <>
      <div className="adm-card">
        {busyKey.startsWith('fac-') && (
          <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
        )}
        <div className="adm-card-header">
          <div className="adm-title-wrap">
            <span className="adm-head-icon tone-amber" aria-hidden="true"><Icon name="shieldCheck" /></span>
            <div>
              <h3 className="adm-title">Faculty Members & Requests ({filteredFaculty.length})</h3>
              <span className="adm-muted">Approve self-submitted faculty requests or assign faculty directly in Users & Roles.</span>
            </div>
          </div>
          <div className="adm-row">
            <select
              className="adm-select"
              style={{ width: 200 }}
              value={facultyDeptFilter}
              onChange={(e) => setFacultyDeptFilter(e.target.value)}
            >
              <option value="">All Departments</option>
              {departments.map((d) => (
                <option key={d.id} value={d.id}>{d.code} - {d.name}</option>
              ))}
            </select>
            <select
              className="adm-select"
              style={{ width: 150 }}
              value={facultyStatusFilter}
              onChange={(e) => setFacultyStatusFilter(e.target.value)}
            >
              <option value="ALL">All Verification</option>
              <option value="PENDING">PENDING</option>
              <option value="VERIFIED">VERIFIED</option>
              <option value="REJECTED">REJECTED</option>
            </select>
          </div>
        </div>

        <div className="adm-table-wrap">
          <table className="adm-table">
            <thead>
              <tr>
                <th>Faculty</th>
                <th>Employee Code</th>
                <th>Department</th>
                <th>Designation</th>
                <th>Verification</th>
                <th>Account</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {filteredFaculty.length === 0 ? (
                <tr>
                  <td colSpan={7} className="adm-muted">No faculty records match these filters.</td>
                </tr>
              ) : (
                filteredFaculty.map((f) => (
                  <tr key={f.id} className={busyKey === 'fac-' + f.id ? 'adm-row-updating' : ''}>
                    <td>
                      <div><strong>{f.displayName || f.username}</strong></div>
                      <div className="adm-muted">{f.email}</div>
                    </td>
                    <td className="adm-mono">{f.employeeCode}</td>
                    <td><span className="adm-badge adm-badge-blue">{f.departmentCode}</span></td>
                    <td>{f.designation}</td>
                    <td>
                      <span
                        className={`adm-badge ${
                          f.verificationStatus === 'VERIFIED'
                            ? 'adm-badge-green'
                            : f.verificationStatus === 'PENDING'
                              ? 'adm-badge-amber'
                              : f.verificationStatus === 'REJECTED'
                                ? 'adm-badge-red'
                                : 'adm-badge-gray'
                        }`}
                      >
                        {f.verificationStatus || 'UNKNOWN'}
                      </span>
                      {(f.verifiedByName || f.assignedByName) && (
                        <div className="adm-muted" style={{ fontSize: 11 }}>
                          by {f.verifiedByName || f.assignedByName}
                        </div>
                      )}
                    </td>
                    <td>
                      <span className={`adm-badge ${f.active ? 'adm-badge-green' : 'adm-badge-gray'}`}>
                        {f.active ? 'ACTIVE' : 'INACTIVE'}
                      </span>
                    </td>
                    <td>
                      <div className="adm-row" style={{ gap: 6 }}>
                        {f.verificationStatus !== 'VERIFIED' && (
                          <>
                            <button
                              type="button"
                              className="adm-btn adm-btn-sm adm-btn-success"
                              onClick={() => openFacultyReview(f, true)}
                            >
                              Approve
                            </button>
                            {f.verificationStatus === 'PENDING' && (
                              <button
                                type="button"
                                className="adm-btn adm-btn-sm adm-btn-danger"
                                onClick={() => openFacultyReview(f, false)}
                              >
                                Reject
                              </button>
                            )}
                          </>
                        )}
                        <button
                          type="button"
                          className={`adm-btn adm-btn-sm ${f.active ? 'adm-btn-danger' : 'adm-btn-success'}`}
                          disabled={busyKey === 'fac-' + f.id}
                          onClick={() => handleToggleFaculty(f)}
                        >
                          {busyKey === 'fac-' + f.id && <span className="adm-spinner is-sm" aria-hidden="true" />}
                          {busyKey === 'fac-' + f.id ? 'Updating...' : f.active ? 'Deactivate' : 'Activate'}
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

      <div className="adm-card">
        {(busyKey.startsWith('cr-') || busyKey.startsWith('verify-') || busyKey.startsWith('logs-')) && (
          <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
        )}
        <div className="adm-card-header">
          <div className="adm-title-wrap">
            <span className="adm-head-icon tone-green" aria-hidden="true"><Icon name="cap" /></span>
            <h3 className="adm-title">Students, Verification & CR Permissions ({filteredStudents.length})</h3>
          </div>
          <div className="adm-row">
            <select
              className="adm-select"
              style={{ width: 170 }}
              value={studentDeptFilter}
              onChange={(e) => setStudentDeptFilter(e.target.value)}
            >
              <option value="">All Departments</option>
              {departments.map((d) => (
                <option key={d.id} value={d.id}>{d.code}</option>
              ))}
            </select>
            <select
              className="adm-select"
              style={{ width: 170 }}
              value={studentSemFilter}
              onChange={(e) => setStudentSemFilter(e.target.value)}
            >
              <option value="">All Semesters</option>
              {semesters.map((s) => (
                <option key={s.id} value={s.id}>{s.academicYearLabel} · {s.name}</option>
              ))}
            </select>
            <select
              className="adm-select"
              style={{ width: 140 }}
              value={studentStatusFilter}
              onChange={(e) => setStudentStatusFilter(e.target.value)}
            >
              <option value="ALL">All Statuses</option>
              <option value="PENDING">PENDING</option>
              <option value="VERIFIED">VERIFIED</option>
              <option value="REJECTED">REJECTED</option>
            </select>
          </div>
        </div>

        <div className="adm-table-wrap">
          <table className="adm-table">
            <thead>
              <tr>
                <th>Roll / Reg No / Batch</th>
                <th>Student</th>
                <th>Department / Sem</th>
                <th>Verification</th>
                <th>Verified By</th>
                <th>Role</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {filteredStudents.length === 0 ? (
                <tr>
                  <td colSpan={7} className="adm-muted">No student profiles match these filters.</td>
                </tr>
              ) : (
                filteredStudents.map((s) => (
                  <tr key={s.id} className={busyKey === 'cr-' + s.id ? 'adm-row-updating' : ''}>
                    <td>
                      <div className="adm-mono"><strong>{s.rollNumber}</strong></div>
                      {s.registrationNumber && (
                        <div className="adm-muted adm-mono">Reg: {s.registrationNumber}</div>
                      )}
                      <div className="adm-muted">{s.batchLabel}</div>
                    </td>
                    <td>
                      <div><strong>{s.displayName || s.username}</strong></div>
                      <div className="adm-muted">{s.email}</div>
                    </td>
                    <td>
                      <span className="adm-badge adm-badge-blue">{s.departmentCode}</span>{' '}
                      <span className="adm-muted">{s.semesterName} ({s.academicYearLabel})</span>
                    </td>
                    <td>
                      <span
                        className={`adm-badge ${
                          s.verificationStatus === 'VERIFIED'
                            ? 'adm-badge-green'
                            : s.verificationStatus === 'PENDING'
                              ? 'adm-badge-amber'
                              : 'adm-badge-red'
                        }`}
                      >
                        {s.verificationStatus}
                      </span>
                    </td>
                    <td className="adm-muted">{s.verifiedByName || '-'}</td>
                    <td>
                      {s.cr ? (
                        <span className="adm-badge adm-badge-purple">CR</span>
                      ) : (
                        <span className="adm-muted">Student</span>
                      )}
                    </td>
                    <td>
                      <div className="adm-row" style={{ gap: 6 }}>
                        {s.verificationStatus !== 'VERIFIED' && (
                          <>
                            <button
                              type="button"
                              className="adm-btn adm-btn-sm adm-btn-success"
                              onClick={() => openReview(s, true)}
                            >
                              Verify
                            </button>
                            {s.verificationStatus === 'PENDING' && (
                              <button
                                type="button"
                                className="adm-btn adm-btn-sm adm-btn-danger"
                                onClick={() => openReview(s, false)}
                              >
                                Reject
                              </button>
                            )}
                          </>
                        )}
                        {s.verificationStatus === 'VERIFIED' && s.active && (
                          <button
                            type="button"
                            className={`adm-btn adm-btn-sm ${s.cr ? 'adm-btn-danger' : 'adm-btn-primary'}`}
                            disabled={busyKey === 'cr-' + s.id}
                            onClick={() => handleToggleCr(s)}
                          >
                            {busyKey === 'cr-' + s.id && <span className="adm-spinner is-sm" aria-hidden="true" />}
                            {busyKey === 'cr-' + s.id ? 'Updating...' : s.cr ? 'Remove CR' : 'Make CR'}
                          </button>
                        )}
                        <button
                          type="button"
                          className="adm-btn adm-btn-sm"
                          disabled={busyKey === 'logs-' + s.id}
                          onClick={() => openLogs(s)}
                        >
                          {busyKey === 'logs-' + s.id && <span className="adm-spinner is-sm" aria-hidden="true" />}
                          {busyKey === 'logs-' + s.id ? 'Loading...' : 'Logs'}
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

      {facultyReview && (
        <div className="adm-modal-backdrop" role="dialog" aria-modal="true">
          <div className="adm-modal">
            {busyKey === 'fac-verify-' + facultyReview.id && (
              <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
            )}
            <div className="adm-card-header">
              <h3 className="adm-title">
                {facultyApproved ? 'Approve Faculty Access' : 'Reject Faculty Request'}
              </h3>
              <button type="button" className="adm-btn adm-btn-sm" onClick={() => setFacultyReview(null)}>
                Close
              </button>
            </div>
            <p className="adm-muted">
              Applicant: <strong>{facultyReview.displayName}</strong> ({facultyReview.employeeCode} · {facultyReview.departmentCode} · {facultyReview.designation})
            </p>
            <form onSubmit={submitFacultyReview} className="adm-field" style={{ gap: 10 }}>
              <div className="adm-field">
                <label>Remarks {facultyApproved ? '(optional)' : '(recommended)'}</label>
                <input
                  className="adm-input"
                  value={facultyRemarks}
                  onChange={(e) => setFacultyRemarks(e.target.value)}
                  placeholder="Faculty ID verified / mismatch in employee code..."
                />
              </div>
              <div className="adm-row" style={{ justifyContent: 'flex-end', marginTop: 6 }}>
                <button type="button" className="adm-btn" onClick={() => setFacultyReview(null)}>
                  Cancel
                </button>
                <button
                  type="submit"
                  className={`adm-btn ${facultyApproved ? 'adm-btn-success' : 'adm-btn-danger'}`}
                  disabled={busyKey === 'fac-verify-' + facultyReview.id}
                >
                  {busyKey === 'fac-verify-' + facultyReview.id && (
                    <span className="adm-spinner is-sm" aria-hidden="true" />
                  )}
                  {busyKey === 'fac-verify-' + facultyReview.id
                    ? 'Saving...'
                    : facultyApproved
                      ? 'Confirm Approve'
                      : 'Confirm Reject'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {reviewTarget && (
        <div className="adm-modal-backdrop" role="dialog" aria-modal="true">
          <div className="adm-modal">
            {busyKey === 'verify-' + reviewTarget.id && (
              <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
            )}
            <div className="adm-card-header">
              <h3 className="adm-title">
                {reviewApproved ? 'Verify Student Enrollment' : 'Reject Student Enrollment'}
              </h3>
              <button type="button" className="adm-btn adm-btn-sm" onClick={() => setReviewTarget(null)}>
                Close
              </button>
            </div>
            <p className="adm-muted">
              Student: <strong>{reviewTarget.displayName}</strong> ({reviewTarget.rollNumber}
              {reviewTarget.registrationNumber ? ` · Reg: ${reviewTarget.registrationNumber}` : ''} · {reviewTarget.departmentCode})
            </p>
            <form onSubmit={submitReview} className="adm-field" style={{ gap: 10 }}>
              <div className="adm-field">
                <label>Remarks {reviewApproved ? '(optional)' : '(recommended)'}</label>
                <input
                  className="adm-input"
                  value={reviewRemarks}
                  onChange={(e) => setReviewRemarks(e.target.value)}
                  placeholder="ID card checked / mismatched roll number..."
                />
              </div>
              <div className="adm-row" style={{ justifyContent: 'flex-end', marginTop: 6 }}>
                <button type="button" className="adm-btn" onClick={() => setReviewTarget(null)}>
                  Cancel
                </button>
                <button
                  type="submit"
                  className={`adm-btn ${reviewApproved ? 'adm-btn-success' : 'adm-btn-danger'}`}
                  disabled={busyKey === 'verify-' + reviewTarget.id}
                >
                  {busyKey === 'verify-' + reviewTarget.id && (
                    <span className="adm-spinner is-sm" aria-hidden="true" />
                  )}
                  {busyKey === 'verify-' + reviewTarget.id
                    ? 'Saving...'
                    : reviewApproved
                      ? 'Confirm Verify'
                      : 'Confirm Reject'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {logsModal && (
        <div className="adm-modal-backdrop" role="dialog" aria-modal="true">
          <div className="adm-modal" style={{ maxWidth: 680 }}>
            {logsModal.loading && (
              <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
            )}
            <div className="adm-card-header">
              <h3 className="adm-title">Verification History · {logsModal.student.rollNumber}</h3>
              <button type="button" className="adm-btn adm-btn-sm" onClick={() => setLogsModal(null)}>
                Close
              </button>
            </div>
            {logsModal.loading ? (
              <div className="adm-skel-rows" role="status" aria-label="Loading verification history">
                <span className="adm-skel-row" />
                <span className="adm-skel-row" />
                <span className="adm-skel-row" />
              </div>
            ) : (
              <div className="adm-table-wrap">
                <table className="adm-table">
                  <thead>
                    <tr>
                      <th>Time</th>
                      <th>Action</th>
                      <th>Transition</th>
                      <th>Actor</th>
                      <th>Remarks</th>
                    </tr>
                  </thead>
                  <tbody>
                    {logsModal.logs.map((l) => (
                      <tr key={l.id}>
                        <td className="adm-muted">{new Date(l.createdAt).toLocaleString()}</td>
                        <td><strong>{l.action}</strong></td>
                        <td className="adm-muted">{l.fromStatus || 'NEW'} → {l.toStatus}</td>
                        <td>{l.actorName} ({l.actorRole})</td>
                        <td className="adm-muted">{l.remarks || '-'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}
    </>
  )
}
