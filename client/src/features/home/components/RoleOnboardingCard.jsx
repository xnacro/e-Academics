import { useState } from 'react'
import { Icon } from '../../../components/Icon'
import {
  cancelFacultySelfRequest,
  submitFacultySelfRequest,
  updateFacultySelfRequest,
} from '../services/campusApi'
import { StudentEnrollmentCard } from './StudentEnrollmentCard'

export function RoleOnboardingCard({
  token,
  userId,
  pendingFaculty,
  departments,
  semesters,
  onSaved,
}) {
  const [selectedRole, setSelectedRole] = useState(pendingFaculty ? 'faculty' : '')
  const [editingFaculty, setEditingFaculty] = useState(!pendingFaculty)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [facultyForm, setFacultyForm] = useState(() => ({
    departmentId: pendingFaculty?.departmentId
      ? String(pendingFaculty.departmentId)
      : (departments[0]?.id ? String(departments[0].id) : ''),
    employeeCode: pendingFaculty?.employeeCode || '',
    designation: pendingFaculty?.designation || 'Assistant Professor',
  }))

  function openFacultyEdit() {
    setFacultyForm({
      departmentId: pendingFaculty?.departmentId
        ? String(pendingFaculty.departmentId)
        : (departments[0]?.id ? String(departments[0].id) : ''),
      employeeCode: pendingFaculty?.employeeCode || '',
      designation: pendingFaculty?.designation || 'Assistant Professor',
    })
    setError('')
    setNotice('')
    setEditingFaculty(true)
  }

  async function handleFacultySubmit(event) {
    event.preventDefault()
    if (busy) return
    setBusy(true)
    setError('')
    setNotice('')
    try {
      const payload = {
        departmentId: Number(facultyForm.departmentId),
        employeeCode: facultyForm.employeeCode.trim().toUpperCase(),
        designation: facultyForm.designation.trim(),
      }
      if (pendingFaculty) {
        await updateFacultySelfRequest(token, payload)
        setNotice('Faculty verification request updated and resubmitted.')
      } else {
        await submitFacultySelfRequest(token, payload)
        setNotice('Faculty request sent to Campus Admin for approval.')
      }
      setEditingFaculty(false)
      await onSaved()
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  async function handleCancelFacultyRequest() {
    if (busy) return
    setBusy(true)
    setError('')
    setNotice('')
    try {
      await cancelFacultySelfRequest(token)
      setSelectedRole('')
      setEditingFaculty(true)
      await onSaved()
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  if (pendingFaculty && !editingFaculty) {
    const rejected = pendingFaculty.verificationStatus === 'REJECTED'
    return (
      <div className="bento-card campus-live-card">
        <div className="home-section-head">
          <div>
            <span className="bento-eyebrow">FACULTY ACCESS REQUEST</span>
            <h3>{rejected ? 'Faculty Request Rejected' : 'Pending Admin Verification'}</h3>
          </div>
          <span className={`campus-pill ${rejected ? 'danger' : 'warn'}`}>
            {pendingFaculty.verificationStatus}
          </span>
        </div>

        <p className={`campus-notice ${rejected ? 'error' : 'warn'}`} style={{ marginBottom: 12 }}>
          {rejected
            ? `Your faculty request was rejected${pendingFaculty.verificationRemarks ? `: ${pendingFaculty.verificationRemarks}` : '.'} Update your details and resubmit, or withdraw to enroll as a student.`
            : 'Faculty tools (creating classes, taking OTP attendance, and verifying students) stay locked until a Campus Admin approves your request.'}
        </p>

        <div className="bento-kv-list">
          <div>
            <span>Department</span>
            <strong>{pendingFaculty.departmentName} ({pendingFaculty.departmentCode})</strong>
          </div>
          <div>
            <span>Employee Code</span>
            <strong className="campus-mono">{pendingFaculty.employeeCode}</strong>
          </div>
          <div>
            <span>Designation</span>
            <strong>{pendingFaculty.designation}</strong>
          </div>
          {pendingFaculty.verifiedByName && (
            <div>
              <span>Reviewed By</span>
              <strong>{pendingFaculty.verifiedByName}</strong>
            </div>
          )}
        </div>

        {error && <p className="campus-notice error" role="alert" style={{ marginTop: 10 }}>{error}</p>}
        {notice && <p className="dash-banner success" style={{ marginTop: 10 }}>{notice}</p>}

        <div className="profile-actions-row" style={{ marginTop: 14 }}>
          <button type="button" className="pill-btn secondary" disabled={busy} onClick={openFacultyEdit}>
            Edit Request
          </button>
          <button type="button" className="pill-btn danger-soft" disabled={busy} onClick={handleCancelFacultyRequest}>
            {busy ? 'Cancelling…' : 'Cancel & Switch to Student'}
          </button>
        </div>
      </div>
    )
  }

  if (!pendingFaculty && !selectedRole) {
    return (
      <div className="bento-card campus-live-card">
        <div className="home-section-head">
          <div>
            <span className="bento-eyebrow">STEP 1 · SELECT YOUR CAMPUS ROLE</span>
            <h3>Are you a Student or a Faculty Member?</h3>
            <p className="campus-subtext">
              Choose your role to set up your academic profile. Faculty requests require Campus Admin verification before access unlocks.
            </p>
          </div>
        </div>

        <div className="campus-grid-2" style={{ marginTop: 14 }}>
          <button
            type="button"
            className="campus-role-option"
            onClick={() => setSelectedRole('student')}
          >
            <span className="home-tile-icon tone-blue" aria-hidden="true">
              <Icon name="cap" />
            </span>
            <div>
              <strong>I am a Student</strong>
              <p>Submit Roll Number, Registration Number, Branch &amp; Semester to mark attendance.</p>
            </div>
          </button>

          <button
            type="button"
            className="campus-role-option"
            onClick={() => {
              setSelectedRole('faculty')
              setEditingFaculty(true)
            }}
          >
            <span className="home-tile-icon tone-purple" aria-hidden="true">
              <Icon name="clipboard" />
            </span>
            <div>
              <strong>I am a Faculty Member</strong>
              <p>Request professor verification with Employee Code &amp; Department for Admin approval.</p>
            </div>
          </button>
        </div>
      </div>
    )
  }

  if (selectedRole === 'student') {
    return (
      <div className="campus-stack">
        <div style={{ display: 'flex', justifyContent: 'flex-end' }}>
          <button type="button" className="pill-btn secondary" onClick={() => setSelectedRole('')}>
            Switch Role (Student / Faculty)
          </button>
        </div>
        <StudentEnrollmentCard
          key={`enroll-${departments.length}-${semesters.length}`}
          token={token}
          userId={userId}
          student={null}
          departments={departments}
          semesters={semesters}
          onSaved={onSaved}
        />
      </div>
    )
  }

  return (
    <form className="bento-card campus-form" onSubmit={handleFacultySubmit}>
      <div className="home-section-head">
        <div>
          <h3>{pendingFaculty ? 'Update Faculty Access Request' : 'Request Faculty Access'}</h3>
          <p className="campus-subtext">
            Your request goes directly to Campus Admin for approval. Faculty actions remain locked until approved.
          </p>
        </div>
        <button
          type="button"
          className="pill-btn secondary"
          onClick={() => (pendingFaculty ? setEditingFaculty(false) : setSelectedRole(''))}
        >
          {pendingFaculty ? 'Cancel' : 'Switch Role'}
        </button>
      </div>

      {departments.length === 0 ? (
        <p className="campus-notice warn">
          No departments configured yet. Ask your Campus Admin to add departments first.
        </p>
      ) : (
        <div className="campus-grid-2">
          <label className="form-label">
            <span>Department <em className="req">Required</em></span>
            <select
              className="select-box"
              required
              value={facultyForm.departmentId}
              onChange={(e) => setFacultyForm((f) => ({ ...f, departmentId: e.target.value }))}
            >
              <option value="">Select department</option>
              {departments.map((d) => (
                <option key={d.id} value={d.id}>{d.name} ({d.code})</option>
              ))}
            </select>
          </label>

          <label className="form-label">
            <span>Employee / Faculty Code <em className="req">Required</em></span>
            <input
              className="solo-input campus-mono"
              type="text"
              required
              maxLength={30}
              placeholder="e.g. FAC-CSE-01"
              value={facultyForm.employeeCode}
              onChange={(e) => setFacultyForm((f) => ({ ...f, employeeCode: e.target.value.toUpperCase() }))}
            />
          </label>

          <label className="form-label">
            <span>Designation <em className="req">Required</em></span>
            <input
              className="solo-input"
              type="text"
              required
              maxLength={100}
              placeholder="e.g. Assistant Professor"
              value={facultyForm.designation}
              onChange={(e) => setFacultyForm((f) => ({ ...f, designation: e.target.value }))}
            />
          </label>
        </div>
      )}

      {error && <p className="campus-notice error" role="alert">{error}</p>}
      {notice && <p className="dash-banner success">{notice}</p>}

      {departments.length > 0 && (
        <div className="profile-actions-row">
          <button type="submit" className="pill-btn primary" disabled={busy}>
            {busy ? 'Submitting…' : pendingFaculty ? 'Update & Resubmit' : 'Submit Faculty Request'}
          </button>
        </div>
      )}
    </form>
  )
}
