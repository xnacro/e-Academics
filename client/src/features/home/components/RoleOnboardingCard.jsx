import { useState } from 'react'
import { Icon } from '../../../components/Icon'
import {
  cancelFacultySelfRequest,
  submitFacultySelfRequest,
  updateFacultySelfRequest,
} from '../services/campusApi'
import { ButtonSpinner, CardAsyncRibbon } from './CampusLoader'
import { StudentEnrollmentCard } from './StudentEnrollmentCard'

export function RoleOnboardingCard({
  token,
  userId,
  pendingFaculty,
  departments,
  semesters,
  onSaved,
  onNotify,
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
        if (onNotify) onNotify('success', 'Faculty request resubmitted')
      } else {
        await submitFacultySelfRequest(token, payload)
        setNotice('Faculty request sent to Campus Admin for approval.')
        if (onNotify) onNotify('success', 'Faculty request sent to Admin')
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
      if (onNotify) onNotify('info', 'Switched role selection')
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
        <CardAsyncRibbon active={busy} label="Switching role..." />
        <div className="home-section-head">
          <div>
            <h3>{rejected ? 'Faculty Request Rejected' : 'Pending Admin Approval'}</h3>
            <p className="campus-subtext">{pendingFaculty.departmentCode} · {pendingFaculty.employeeCode}</p>
          </div>
          <span className={`campus-pill ${rejected ? 'danger' : 'warn'}`}>
            <Icon name={rejected ? 'lock' : 'shieldCheck'} />
            {rejected ? 'Rejected' : 'Pending'}
          </span>
        </div>

        <p className={`campus-inline-note ${rejected ? 'error' : 'warn'}`}>
          <Icon name="lock" />
          <span>
            {rejected
              ? pendingFaculty.verificationRemarks || 'Update details or switch to Student.'
              : 'Faculty tools unlock once Campus Admin approves your request.'}
          </span>
        </p>

        <div className="campus-meta-pills">
          <span className="campus-meta-chip"><Icon name="building" /> {pendingFaculty.departmentName}</span>
          <span className="campus-meta-chip"><Icon name="user" /> {pendingFaculty.designation}</span>
          {pendingFaculty.verifiedByName && (
            <span className="campus-meta-chip"><Icon name="shieldCheck" /> {pendingFaculty.verifiedByName}</span>
          )}
        </div>

        {error && <p className="campus-notice error" role="alert">{error}</p>}
        {notice && <p className="dash-banner success">{notice}</p>}

        <div className="profile-actions-row">
          <button type="button" className="pill-btn secondary compact" disabled={busy} onClick={openFacultyEdit}>
            <Icon name="edit" />
            Edit
          </button>
          <button type="button" className="pill-btn danger-soft compact" disabled={busy} onClick={handleCancelFacultyRequest}>
            {busy ? <ButtonSpinner size="sm" /> : <Icon name="cap" />}
            {busy ? 'Switching role...' : 'Switch to Student'}
          </button>
        </div>
      </div>
    )
  }

  if (!pendingFaculty && !selectedRole) {
    return (
      <div className="bento-card campus-live-card">
        <CardAsyncRibbon active={busy} label="Switching role..." />
        <div className="home-section-head">
          <div>
            <h3>Choose Your Campus Role</h3>
            <p className="campus-subtext">Pick one to unlock attendance &amp; timetable</p>
          </div>
          <span className="campus-pill live">
            <Icon name="sparkles" />
            Setup
          </span>
        </div>

        <div className="campus-grid-2">
          <button
            type="button"
            className="campus-role-option"
            onClick={() => setSelectedRole('student')}
          >
            <span className="home-tile-icon tone-blue" aria-hidden="true">
              <Icon name="cap" />
            </span>
            <div>
              <strong>Student</strong>
              <p>Join classes &amp; mark OTP attendance</p>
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
              <strong>Faculty</strong>
              <p>Take OTP roll call · Admin verified</p>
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
          onNotify={onNotify}
        />
      </div>
    )
  }

  return (
    <form className="bento-card campus-form" onSubmit={handleFacultySubmit}>
      <CardAsyncRibbon
        active={busy}
        label={pendingFaculty ? 'Updating faculty request...' : 'Submitting faculty request...'}
      />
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
            {busy && <ButtonSpinner size="sm" />}
            {busy ? (pendingFaculty ? 'Resubmitting...' : 'Sending request...') : (pendingFaculty ? 'Update & Resubmit' : 'Submit Faculty Request')}
          </button>
        </div>
      )}
    </form>
  )
}
