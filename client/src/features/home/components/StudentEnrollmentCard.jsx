import { useState } from 'react'
import { submitStudentEnrollment, updateStudentEnrollment } from '../services/campusApi'

export function StudentEnrollmentCard({
  token,
  userId,
  student,
  departments,
  semesters,
  onSaved,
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
    if (busy) return
    setBusy(true)
    setError('')
    setNotice('')
    try {
      const payload = {
        departmentId: Number(form.departmentId),
        semesterId: Number(form.semesterId),
        rollNumber: form.rollNumber.trim().toUpperCase(),
        registrationNumber: form.registrationNumber.trim() ? form.registrationNumber.trim().toUpperCase() : null,
        batchLabel: form.batchLabel.trim(),
      }
      if (student?.id) {
        await updateStudentEnrollment(token, student.id, payload)
        setNotice('Academic enrollment details updated.')
      } else {
        await submitStudentEnrollment(token, { ...payload, userId })
        setNotice('Academic profile submitted! Faculty verification is pending — you can mark attendance right away.')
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
          <h3>Student Academic Record</h3>
          <span
            className={`campus-pill ${
              student.verificationStatus === 'VERIFIED'
                ? 'ok'
                : student.verificationStatus === 'REJECTED'
                  ? 'danger'
                  : 'warn'
            }`}
          >
            {student.verificationStatus}
          </span>
        </div>

        <div className="bento-kv-list">
          <div>
            <span>Department</span>
            <strong>{student.departmentName} ({student.departmentCode})</strong>
          </div>
          <div>
            <span>Semester</span>
            <strong>{student.semesterName} · {student.academicYearLabel}</strong>
          </div>
          <div>
            <span>Roll Number</span>
            <strong className="campus-mono">{student.rollNumber}</strong>
          </div>
          <div>
            <span>Registration No</span>
            <strong className="campus-mono">{student.registrationNumber || 'Not added yet'}</strong>
          </div>
          <div>
            <span>Batch</span>
            <strong>{student.batchLabel}</strong>
          </div>
          {student.verifiedByName && (
            <div>
              <span>Reviewed By</span>
              <strong>{student.verifiedByName}</strong>
            </div>
          )}
        </div>

        {notice && <p className="dash-banner success" style={{ marginTop: 12 }}>{notice}</p>}

        {!locked && (
          <div className="profile-actions-row" style={{ marginTop: 14 }}>
            <button type="button" className="pill-btn secondary" onClick={openEdit}>
              Edit Roll / Reg No / Details
            </button>
          </div>
        )}
      </div>
    )
  }

  return (
    <form className="bento-card campus-form" onSubmit={handleSubmit}>
      <div className="home-section-head">
        <div>
          <h3>{student ? 'Update Student Academic Details' : 'Complete Your Student Enrollment'}</h3>
          <p className="campus-subtext">
            {student
              ? 'Update your details and resubmit for faculty verification.'
              : 'Link your college branch, semester, roll number, and registration number to join classes and mark live attendance.'}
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

          <label className="form-label">
            <span>Batch <em className="req">Required</em></span>
            <input
              className="solo-input campus-mono"
              type="text"
              required
              maxLength={20}
              pattern="[0-9]{4}-[0-9]{4}"
              placeholder="2025-2029"
              value={form.batchLabel}
              onChange={(e) => setForm((f) => ({ ...f, batchLabel: e.target.value }))}
            />
          </label>
        </div>
      )}

      {error && <p className="campus-notice error" role="alert">{error}</p>}
      {notice && <p className="dash-banner success">{notice}</p>}

      {departments.length > 0 && semesters.length > 0 && (
        <div className="profile-actions-row">
          <button type="submit" className="pill-btn primary" disabled={busy}>
            {busy ? 'Saving…' : student ? 'Save & Resubmit' : 'Submit Academic Profile'}
          </button>
        </div>
      )}
    </form>
  )
}
