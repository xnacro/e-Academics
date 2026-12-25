import { useState } from 'react'
import { Icon } from '../../../components/Icon'
import { normalizeBatchSession } from '../../auth/data/campusOptions'
import { submitStudentEnrollment, updateStudentEnrollment } from '../services/campusApi'
import { BatchSessionField } from './BatchSessionField'
import { ButtonSpinner, CardAsyncRibbon } from './CampusLoader'

export function StudentEnrollmentCard({
  token,
  userId,
  student,
  departments,
  semesters,
  onSaved,
  onNotify,
}) {
  const [editing, setEditing] = useState(!student)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [form, setForm] = useState(() => ({
    departmentId: student?.departmentId ? String(student.departmentId) : (departments[0]?.id ? String(departments[0].id) : ''),
    semesterId: student?.semesterId ? String(student.semesterId) : (semesters[0]?.id ? String(semesters[0].id) : ''),
    rollNumber: student?.rollNumber || '',
    registrationNumber: student?.registrationNumber || '',
    batchLabel: student?.batchLabel || '2025-2029',
  }))

  const locked = student?.verificationStatus === 'VERIFIED'

  function openEdit() {
    setForm({
      departmentId: student?.departmentId ? String(student.departmentId) : (departments[0]?.id ? String(departments[0].id) : ''),
      semesterId: student?.semesterId ? String(student.semesterId) : (semesters[0]?.id ? String(semesters[0].id) : ''),
      rollNumber: student?.rollNumber || '',
      registrationNumber: student?.registrationNumber || '',
      batchLabel: student?.batchLabel || '2025-2029',
    })
    setError('')
    setNotice('')
    setEditing(true)
  }

  async function handleSubmit(event) {
    event.preventDefault()
    if (busy || locked) return
    setBusy(true)
    setError('')
    setNotice('')
    try {
      const payload = {
        departmentId: Number(form.departmentId),
        semesterId: Number(form.semesterId),
        rollNumber: form.rollNumber.trim().toUpperCase(),
        registrationNumber: form.registrationNumber.trim() ? form.registrationNumber.trim().toUpperCase() : null,
        batchLabel: normalizeBatchSession(form.batchLabel),
      }
      if (student?.id) {
        await updateStudentEnrollment(token, student.id, payload)
        setNotice('Academic enrollment details updated.')
        if (onNotify) onNotify('success', 'Academic details updated')
      } else {
        await submitStudentEnrollment(token, { ...payload, userId })
        setNotice('Academic profile submitted! Faculty verification is pending, and you can mark attendance right away.')
        if (onNotify) onNotify('success', 'Student profile submitted')
      }
      setEditing(false)
      await onSaved()
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  if (student && !editing) {
    return (
      <div className="bento-card">
        <div className="home-section-head">
          <div className="home-icon-heading" title="Verified student academic profile">
            <span className="home-heading-icon" aria-hidden="true">
              <Icon name="cap" />
            </span>
            <h3>Academic Record</h3>
          </div>
          <span
            className={`campus-pill ${
              student.verificationStatus === 'VERIFIED'
                ? 'ok'
                : student.verificationStatus === 'REJECTED'
                  ? 'danger'
                  : 'warn'
            }`}
          >
            <Icon name={student.verificationStatus === 'VERIFIED' ? 'shieldCheck' : 'clock'} />
            {student.verificationStatus}
          </span>
        </div>

        <div className="bento-kv-list">
          <div>
            <span><Icon name="building" /> Department</span>
            <strong>{student.departmentName} ({student.departmentCode})</strong>
          </div>
          <div>
            <span><Icon name="cap" /> Semester</span>
            <strong>{student.semesterName} · {student.academicYearLabel}</strong>
          </div>
          <div>
            <span><Icon name="hash" /> Roll No</span>
            <strong className="campus-mono">{student.rollNumber}</strong>
          </div>
          <div>
            <span><Icon name="shieldCheck" /> Reg No</span>
            <strong className="campus-mono">{student.registrationNumber || 'Pending'}</strong>
          </div>
          <div>
            <span><Icon name="calendar" /> Session</span>
            <strong>{student.batchLabel}</strong>
          </div>
          {student.verifiedByName && (
            <div>
              <span><Icon name="check" /> Reviewer</span>
              <strong>{student.verifiedByName}</strong>
            </div>
          )}
        </div>

        {notice && <p className="dash-banner success" style={{ marginTop: 12 }}>{notice}</p>}

        {locked ? (
          <p
            className="campus-inline-note ok"
            style={{ marginTop: 12 }}
            title="Verified student details are permanently locked"
          >
            <Icon name="lock" />
            <span>
              Verified{student.verifiedByName ? ` · ${student.verifiedByName}` : ''} · Locked
            </span>
          </p>
        ) : (
          <div className="profile-actions-row" style={{ marginTop: 14 }}>
            <button type="button" className="pill-btn secondary compact" onClick={openEdit}>
              <Icon name="edit" />
              Edit Details
            </button>
          </div>
        )}
      </div>
    )
  }

  return (
    <form className="bento-card campus-form" onSubmit={handleSubmit}>
      <CardAsyncRibbon
        active={busy}
        label={student ? 'Saving academic details...' : 'Submitting student profile...'}
      />
      <div className="home-section-head">
        <div>
          <h3>{student ? 'Edit Academic Details' : 'Student Setup'}</h3>
          <p className="campus-subtext">
            {student
              ? 'Update details for faculty verification'
              : 'Branch, batch & roll details for attendance'}
          </p>
        </div>
        {student && (
          <button type="button" className="pill-btn secondary" onClick={() => setEditing(false)}>
            Cancel
          </button>
        )}
      </div>

      {departments.length === 0 || semesters.length === 0 ? (
        <p className="campus-notice warn">
          Departments or semesters are not configured yet. Ask your campus admin to add them first.
        </p>
      ) : (
        <div className="campus-grid-2">
          <label className="form-label">
            <span>Department <em className="req">Required</em></span>
            <select
              className="select-box"
              required
              value={form.departmentId}
              onChange={(e) => setForm((f) => ({ ...f, departmentId: e.target.value }))}
            >
              <option value="">Select department</option>
              {departments.map((d) => (
                <option key={d.id} value={d.id}>{d.name} ({d.code})</option>
              ))}
            </select>
          </label>

          <label className="form-label">
            <span>Semester <em className="req">Required</em></span>
            <select
              className="select-box"
              required
              value={form.semesterId}
              onChange={(e) => setForm((f) => ({ ...f, semesterId: e.target.value }))}
            >
              <option value="">Select semester</option>
              {semesters.map((s) => (
                <option key={s.id} value={s.id}>{s.academicYearLabel} · {s.name}</option>
              ))}
            </select>
          </label>

          <label className="form-label">
            <span>College Roll Number <em className="req">Required</em></span>
            <input
              className="solo-input campus-mono"
              type="text"
              required
              maxLength={30}
              placeholder="e.g. 25CS01"
              value={form.rollNumber}
              onChange={(e) => setForm((f) => ({ ...f, rollNumber: e.target.value.toUpperCase() }))}
            />
          </label>

          <label className="form-label">
            <span>Registration Number <em className="opt">Optional</em></span>
            <input
              className="solo-input campus-mono"
              type="text"
              maxLength={40}
              placeholder="e.g. 25151109001"
              value={form.registrationNumber}
              onChange={(e) => setForm((f) => ({ ...f, registrationNumber: e.target.value.toUpperCase() }))}
            />
          </label>

          <BatchSessionField
            label="Batch / Session"
            required
            value={form.batchLabel}
            onChange={(batchLabel) => setForm((f) => ({ ...f, batchLabel }))}
          />
        </div>
      )}

      {error && <p className="campus-notice error" role="alert">{error}</p>}
      {notice && <p className="dash-banner success">{notice}</p>}

      {departments.length > 0 && semesters.length > 0 && (
        <div className="profile-actions-row">
          <button type="submit" className="pill-btn primary" disabled={busy}>
            {busy && <ButtonSpinner size="sm" />}
            {busy ? (student ? 'Saving details...' : 'Submitting profile...') : (student ? 'Save & Resubmit' : 'Submit Academic Profile')}
          </button>
        </div>
      )}
    </form>
  )
}
