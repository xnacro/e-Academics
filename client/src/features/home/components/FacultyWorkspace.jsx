import { useEffect, useMemo, useRef, useState } from 'react'
import { Icon } from '../../../components/Icon'
import { formatBranchShort, normalizeBatchSession } from '../../auth/data/campusOptions'
import {
  attendanceStatusTone,
  formatAttendanceStatus,
  formatClassMode,
  formatDepartmentLabel,
  formatDepartmentList,
  formatSessionDateHeading,
  formatSubjectType,
  formatTimeRange,
  shortBatch,
} from '../utils/campusFormat'
import { BatchSessionField } from './BatchSessionField'
import { AsyncProgressBar, SectionSkeleton } from './CampusLoader'
import { FacultyClassAnalyticsCard } from './FacultyClassAnalyticsCard'
import { SubjectPicker } from './SubjectPicker'
import {
  cancelAttendanceSession,
  captureBrowserLocation,
  closeAttendanceSession,
  createFacultyClass,
  createTimetableSlot,
  downloadFacultyCsv,
  getSessionReconciliation,
  getSessionRecords,
  getSessionSheet,
  getStudentVerificationLogs,
  overrideAttendanceRecord,
  recordSessionHeadcount,
  regenerateSessionOtp,
  startAttendanceSession,
  toggleFacultyClassStatus,
  toggleTimetableSlotStatus,
  updateFacultyClass,
  verifyOrRejectStudent,
} from '../services/campusApi'

const WEEKDAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY']

function defaultWindowTimes() {
  const now = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  const start = `${pad(now.getHours())}:00`
  const endHour = (now.getHours() + 1) % 24
  const end = endHour === 0 ? '23:59' : `${pad(endHour)}:00`
  return { start, end }
}

function FacultySubjectForm({
  token,
  faculty,
  departments,
  semesters,
  existingClasses = [],
  mode = 'create',
  initialClass = null,
  onSaved,
  onCancel,
}) {
  const isEdit = mode === 'edit' && Boolean(initialClass)
  const isClone = mode === 'clone' && Boolean(initialClass)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [form, setForm] = useState(() => ({
    subjectName: initialClass?.subjectName || '',
    subjectCode: initialClass?.subjectCode || '',
    subjectType: initialClass?.subjectType || 'THEORY',
    semesterId: initialClass?.semesterId
      ? String(initialClass.semesterId)
      : semesters[0]?.id ? String(semesters[0].id) : '',
    batchLabel: initialClass ? (initialClass.batchLabel || '') : '2025-2029',
    departmentIds: isEdit
      ? (initialClass.allowedDepartments || []).map((d) => d.id)
      : isClone
        ? []
        : (faculty?.departmentId ? [faculty.departmentId] : []),
    joinCode: '',
    openToDepartments: initialClass ? Boolean(initialClass.openToDepartments) : true,
  }))

  const duplicateOverlap = useMemo(() => {
    if (isEdit) return null
    const nameKey = form.subjectName.trim().toLowerCase()
    if (!nameKey || form.departmentIds.length === 0) return null
    const normalizedBatch = normalizeBatchSession(form.batchLabel) || null
    const selectedSet = new Set(form.departmentIds)
    return (existingClasses || []).find((c) => {
      if (c.active === false) return false
      if ((c.subjectName || '').trim().toLowerCase() !== nameKey) return false
      if (String(c.semesterId) !== String(form.semesterId)) return false
      if ((c.batchLabel || null) !== normalizedBatch) return false
      if ((c.subjectType || 'THEORY') !== form.subjectType) return false
      return (c.allowedDepartments || []).some((d) => selectedSet.has(d.id))
    }) || null
  }, [existingClasses, form.batchLabel, form.departmentIds, form.semesterId, form.subjectName, form.subjectType, isEdit])

  function toggleDept(deptId) {
    setForm((prev) => {
      const exists = prev.departmentIds.includes(deptId)
      return {
        ...prev,
        departmentIds: exists
          ? prev.departmentIds.filter((id) => id !== deptId)
          : [...prev.departmentIds, deptId],
      }
    })
  }

  async function submitSubject(event) {
    event.preventDefault()
    if (busy) return
    if (form.departmentIds.length === 0) {
      setError('Select at least one target department.')
      return
    }
    setBusy(true)
    setError('')
    try {
      const basePayload = {
        semesterId: Number(form.semesterId),
        departmentIds: form.departmentIds,
        batchLabel: normalizeBatchSession(form.batchLabel) || null,
        subjectName: form.subjectName.trim(),
        subjectCode: form.subjectCode.trim() || null,
        subjectType: form.subjectType,
        openToDepartments: form.openToDepartments,
      }
      const saved = isEdit
        ? await updateFacultyClass(token, initialClass.id, basePayload)
        : await createFacultyClass(token, {
            ...basePayload,
            facultyId: faculty.id,
            joinCode: form.joinCode.trim() || null,
          })
      await onSaved(saved)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  const formTitle = isEdit
    ? `Edit Subject · ${initialClass.subjectName}`
    : isClone
      ? 'Copy Subject to Another Branch'
      : 'Create Subject / Class'

  return (
    <form className="bento-card campus-form" onSubmit={submitSubject}>
      <div className="home-section-head">
        <h3>{formTitle}</h3>
        {onCancel && (
          <button type="button" className="pill-btn secondary" onClick={onCancel}>
            Cancel
          </button>
        )}
      </div>

      <div className="campus-grid-2">
        <label className="form-label">
          <span>Subject Name <em className="req">Required</em></span>
          <input
            className="solo-input"
            type="text"
            required
            maxLength={150}
            placeholder="e.g. Machine Learning"
            value={form.subjectName}
            onChange={(e) => setForm((f) => ({ ...f, subjectName: e.target.value }))}
          />
        </label>

        <label className="form-label">
          <span>Subject Code <em className="opt">Optional</em></span>
          <input
            className="solo-input campus-mono"
            type="text"
            maxLength={30}
            placeholder="e.g. CS-501"
            value={form.subjectCode}
            onChange={(e) => setForm((f) => ({ ...f, subjectCode: e.target.value.toUpperCase() }))}
          />
        </label>

        <label className="form-label">
          <span>Semester <em className="req">Required</em></span>
          <select
            className="select-box"
            required
            value={form.semesterId}
            onChange={(e) => setForm((f) => ({ ...f, semesterId: e.target.value }))}
          >
            {semesters.map((s) => (
              <option key={s.id} value={s.id}>{s.academicYearLabel} · {s.name}</option>
            ))}
          </select>
        </label>

        <BatchSessionField
          label="Batch / Session"
          allowAll
          value={form.batchLabel}
          onChange={(batchLabel) => setForm((f) => ({ ...f, batchLabel }))}
        />

        <label className="form-label">
          <span>Type</span>
          <select
            className="select-box"
            value={form.subjectType}
            onChange={(e) => setForm((f) => ({ ...f, subjectType: e.target.value }))}
          >
            <option value="THEORY">Theory</option>
            <option value="LAB">Lab</option>
          </select>
        </label>

        {isEdit ? (
          <label className="form-label">
            <span>Join Code <em className="opt">Fixed</em></span>
            <input
              className="solo-input campus-mono"
              type="text"
              disabled
              value={initialClass.joinCode || ''}
            />
          </label>
        ) : (
          <label className="form-label">
            <span>Join Code <em className="opt">Auto if blank</em></span>
            <input
              className="solo-input campus-mono"
              type="text"
              maxLength={20}
              placeholder="e.g. ML-2026"
              value={form.joinCode}
              onChange={(e) => setForm((f) => ({ ...f, joinCode: e.target.value.toUpperCase() }))}
            />
          </label>
        )}
      </div>

      <div className="form-label" style={{ marginTop: 10 }}>
        <span>Target Departments <em className="req">Required</em></span>
        <div className="campus-chip-row">
          {departments.map((d) => {
            const checked = form.departmentIds.includes(d.id)
            return (
              <button
                key={d.id}
                type="button"
                title={`${d.code} · ${d.name}`}
                className={`campus-filter-chip ${checked ? 'active' : ''}`}
                onClick={() => toggleDept(d.id)}
              >
                {formatDepartmentLabel(d)}
              </button>
            )
          })}
        </div>
        <span className="campus-subtext">
          Select multiple branches only for combined classes; create separate subjects if you take attendance separately per branch.
        </span>
      </div>

      <label className="campus-check-row">
        <input
          type="checkbox"
          checked={form.openToDepartments}
          onChange={(e) => setForm((f) => ({ ...f, openToDepartments: e.target.checked }))}
        />
        <span>Visible automatically to all students in selected department(s) &amp; batch</span>
      </label>

      {duplicateOverlap && (
        <p className="campus-inline-note warn">
          <Icon name="shieldCheck" />
          <span>
            You already have an active &ldquo;{duplicateOverlap.subjectName}&rdquo; class for{' '}
            {formatDepartmentList(duplicateOverlap.allowedDepartments)} in this semester &amp; batch.
          </span>
        </p>
      )}

      {error && <p className="campus-notice error" role="alert">{error}</p>}

      <div className="profile-actions-row">
        <button type="submit" className="pill-btn primary" disabled={busy}>
          {busy ? (isEdit ? 'Saving…' : 'Creating…') : (isEdit ? 'Save Changes' : 'Create Subject')}
        </button>
      </div>
    </form>
  )
}

export function FacultyLivePanel({
  token,
  userId,
  faculty,
  classes,
  sessions,
  departments,
  semesters,
  onReload,
}) {
  const times = defaultWindowTimes()
  const [showNewSubject, setShowNewSubject] = useState(false)
  const [otpBySession, setOtpBySession] = useState({})
  const [selectedOpenId, setSelectedOpenId] = useState(null)
  const [records, setRecords] = useState([])
  const [reconciliation, setReconciliation] = useState(null)
  const [headcountInput, setHeadcountInput] = useState('')
  const [markAbsentOnClose, setMarkAbsentOnClose] = useState(true)
  const [busyKey, setBusyKey] = useState('')
  const [feedback, setFeedback] = useState(null)
  const liveSectionRef = useRef(null)
  const pendingScrollSessionRef = useRef(null)

  const [sessionForm, setSessionForm] = useState(() => ({
    facultyClassId: classes[0]?.id ? String(classes[0].id) : '',
    sessionType: 'REGULAR',
    addToRoutine: true,
    scheduledStart: times.start,
    scheduledEnd: times.end,
    roomLabel: '',
    topicCovered: '',
    otpValidityMinutes: '5',
    useCurrentGps: false,
  }))

  const activeClasses = useMemo(
    () => (classes || []).filter((c) => c.active !== false),
    [classes],
  )
  const openSessions = (sessions || []).filter((s) => s.status === 'OPEN')
  const activeSession = openSessions.find((s) => s.id === selectedOpenId) || openSessions[0] || null
  const effectiveClassId = activeClasses.some((c) => String(c.id) === sessionForm.facultyClassId)
    ? sessionForm.facultyClassId
    : (activeClasses[0]?.id ? String(activeClasses[0].id) : '')

  useEffect(() => {
    if (!activeSession) return undefined
    const controller = new AbortController()
    let mounted = true
    Promise.all([
      getSessionRecords(token, activeSession.id, { signal: controller.signal }),
      getSessionReconciliation(token, activeSession.id, { signal: controller.signal }),
    ])
      .then(([recs, recSummary]) => {
        if (!mounted) return
        setRecords(recs)
        setReconciliation(recSummary)
      })
      .catch((err) => {
        if (!mounted || err?.name === 'AbortError') return
        setFeedback({ type: 'error', message: err.message })
      })
    return () => {
      mounted = false
      controller.abort()
    }
  }, [token, activeSession])

  useEffect(() => {
    if (!pendingScrollSessionRef.current || activeSession?.id !== pendingScrollSessionRef.current) {
      return
    }
    pendingScrollSessionRef.current = null
    const target = liveSectionRef.current
    if (!target) return
    requestAnimationFrame(() => {
      target.scrollIntoView({ behavior: 'smooth', block: 'start' })
    })
  }, [activeSession])

  async function refreshActiveSession(sessionId) {
    const [recs, recSummary] = await Promise.all([
      getSessionRecords(token, sessionId),
      getSessionReconciliation(token, sessionId),
    ])
    setRecords(recs)
    setReconciliation(recSummary)
  }

  async function handleSessionActionError(err) {
    setFeedback({ type: 'error', message: err.message })
    if (err.message && /auto-closed|not open|only an open/i.test(err.message)) {
      try {
        await onReload()
      } catch {
        // keep error feedback visible
      }
    }
  }

  async function handleStartSession(event) {
    event.preventDefault()
    if (busyKey || !effectiveClassId) return
    setBusyKey('start')
    setFeedback(null)
    try {
      let geofence = {}
      if (sessionForm.useCurrentGps) {
        const gps = await captureBrowserLocation()
        geofence = { geofenceLat: gps.latitude, geofenceLng: gps.longitude }
      }
      const created = await startAttendanceSession(token, {
        facultyClassId: Number(effectiveClassId),
        scheduledStart: sessionForm.scheduledStart,
        scheduledEnd: sessionForm.scheduledEnd,
        sessionType: sessionForm.sessionType,
        addToRoutine: sessionForm.sessionType === 'REGULAR' && sessionForm.addToRoutine,
        roomLabel: sessionForm.roomLabel.trim() || null,
        topicCovered: sessionForm.topicCovered.trim() || null,
        otpValidityMinutes: Number(sessionForm.otpValidityMinutes),
        ...geofence,
      })
      if (created.generatedOtp) {
        setOtpBySession((prev) => ({ ...prev, [created.id]: created.generatedOtp }))
      }
      pendingScrollSessionRef.current = created.id
      setSelectedOpenId(created.id)
      setFeedback({
        type: 'success',
        message: `Started ${created.subjectName} (${formatClassMode(created.classModeLabel)}). Share OTP ${created.generatedOtp} with your class.`,
      })
      await onReload()
    } catch (err) {
      setFeedback({ type: 'error', message: err.message })
    } finally {
      setBusyKey('')
    }
  }

  async function handleRegenerateOtp(sessionId) {
    setBusyKey('otp')
    setFeedback(null)
    try {
      const updated = await regenerateSessionOtp(token, sessionId, Number(sessionForm.otpValidityMinutes) || 5)
      if (updated.generatedOtp) {
        setOtpBySession((prev) => ({ ...prev, [sessionId]: updated.generatedOtp }))
      }
      setFeedback({ type: 'success', message: `New OTP generated: ${updated.generatedOtp}` })
      await onReload()
    } catch (err) {
      await handleSessionActionError(err)
    } finally {
      setBusyKey('')
    }
  }

  async function handleSaveHeadcount(sessionId) {
    if (headcountInput === '') return
    setBusyKey('headcount')
    setFeedback(null)
    try {
      await recordSessionHeadcount(token, sessionId, userId, Number(headcountInput))
      await refreshActiveSession(sessionId)
      await onReload()
      setFeedback({ type: 'success', message: `Headcount saved (${headcountInput}).` })
    } catch (err) {
      await handleSessionActionError(err)
    } finally {
      setBusyKey('')
    }
  }

  async function handleCloseSession(sessionId) {
    setBusyKey('close')
    setFeedback(null)
    try {
      const res = await closeAttendanceSession(token, sessionId, {
        physicalHeadcount: headcountInput === '' ? null : Number(headcountInput),
        markEnrolledAbsent: markAbsentOnClose,
        closedByUserId: userId,
      })
      setFeedback({
        type: 'success',
        message: `Session closed. Present: ${res.presentCount}, Pending Verification: ${res.pendingVerificationCount}, Absent: ${res.absentCount}.`,
      })
      setHeadcountInput('')
      await onReload()
    } catch (err) {
      await handleSessionActionError(err)
    } finally {
      setBusyKey('')
    }
  }

  async function handleCancelSession(sessionId) {
    setBusyKey('cancel')
    setFeedback(null)
    try {
      await cancelAttendanceSession(token, sessionId)
      setFeedback({ type: 'success', message: 'Attendance session cancelled.' })
      await onReload()
    } catch (err) {
      await handleSessionActionError(err)
    } finally {
      setBusyKey('')
    }
  }

  async function handleVerifyFromLive(studentId) {
    setBusyKey(`verify-${studentId}`)
    setFeedback(null)
    try {
      await verifyOrRejectStudent(token, studentId, {
        verifierUserId: userId,
        approved: true,
        remarks: `Verified during live session by ${faculty.displayName}`,
      })
      if (activeSession) await refreshActiveSession(activeSession.id)
      await onReload()
      setFeedback({ type: 'success', message: 'Student permanently verified and pending attendance promoted to PRESENT.' })
    } catch (err) {
      setFeedback({ type: 'error', message: err.message })
    } finally {
      setBusyKey('')
    }
  }

  async function handleQuickOverride(sessionId, studentId, status) {
    setBusyKey(`ov-${studentId}-${status}`)
    setFeedback(null)
    try {
      await overrideAttendanceRecord(token, sessionId, {
        actorUserId: userId,
        studentId,
        status,
        reason: `Faculty live roster ${status.toLowerCase()} update`,
      })
      await refreshActiveSession(sessionId)
      await onReload()
    } catch (err) {
      await handleSessionActionError(err)
    } finally {
      setBusyKey('')
    }
  }

  return (
    <div ref={liveSectionRef} className="campus-stack campus-scroll-target">
      {feedback && (
        <p className={`campus-notice ${feedback.type === 'error' ? 'error' : 'success'}`} role="alert">
          {feedback.message}
        </p>
      )}

      {activeSession && (
        <div className="bento-card campus-live-card">
          <div className="home-section-head faculty-live-head">
            <div className="faculty-live-meta">
              <div className="campus-meta-pills" style={{ marginBottom: 6 }}>
                <span className="campus-pill live">
                  <span className="live-dot-pulse" aria-hidden="true" />
                  Live · {formatClassMode(activeSession.classModeLabel)}
                </span>
              </div>
              <h3>{activeSession.subjectName}</h3>
              <div className="campus-meta-pills">
                {activeSession.allowedDepartments?.length > 0 && (
                  <span className="campus-tag">
                    {formatDepartmentList(activeSession.allowedDepartments)}
                  </span>
                )}
                <span className="campus-meta-chip" title={activeSession.semesterName}>
                  <Icon name="cap" />
                  {String(activeSession.semesterName || '').replace(/\bSemester\b/i, 'Sem').trim()}
                  {activeSession.batchLabel ? ` · ${shortBatch(activeSession.batchLabel)}` : ''}
                </span>
                <span className="campus-meta-chip">
                  <Icon name="clock" />
                  {formatTimeRange(activeSession.scheduledStart, activeSession.scheduledEnd)}
                </span>
                <span className="campus-meta-chip">
                  <Icon name="mapPin" />
                  {activeSession.roomLabel || 'TBA'}
                </span>
                {activeSession.topicCovered && (
                  <span className="campus-meta-chip">
                    <Icon name="book" />
                    {activeSession.topicCovered}
                  </span>
                )}
                {activeSession.autoCloseAt && (
                  <span
                    className="campus-meta-chip"
                    title="Unclosed sessions automatically close after the 5-hour upper limit"
                  >
                    <Icon name="clock" />
                    Auto{' '}
                    {new Date(activeSession.autoCloseAt).toLocaleTimeString([], {
                      hour: '2-digit',
                      minute: '2-digit',
                    })}
                  </span>
                )}
              </div>
            </div>
            <div className="campus-otp-display">
              <span>LIVE OTP</span>
              <strong>{otpBySession[activeSession.id] || activeSession.generatedOtp || '••••••'}</strong>
              <small>
                {activeSession.otpExpiresAt
                  ? `Expires ${new Date(activeSession.otpExpiresAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}`
                  : ''}
              </small>
            </div>
          </div>

          {openSessions.length > 1 && (
            <div className="campus-chip-row">
              {openSessions.map((s) => (
                <button
                  key={s.id}
                  type="button"
                  className={`campus-filter-chip ${s.id === activeSession.id ? 'active' : ''}`}
                  onClick={() => setSelectedOpenId(s.id)}
                >
                  {s.subjectName} · {formatDepartmentList(s.allowedDepartments) || s.sessionDate}
                </button>
              ))}
            </div>
          )}

          <div className="campus-actions-strip">
            <button
              type="button"
              className="pill-btn secondary"
              disabled={busyKey === 'otp'}
              onClick={() => handleRegenerateOtp(activeSession.id)}
            >
              <Icon name="refresh" />
              {busyKey === 'otp' ? 'Refreshing…' : 'Fresh OTP'}
            </button>

            <div className="campus-inline-group faculty-headcount-group">
              <input
                className="solo-input campus-mono faculty-headcount-input"
                type="number"
                min={0}
                placeholder="Count"
                value={headcountInput}
                onChange={(e) => setHeadcountInput(e.target.value)}
              />
              <button
                type="button"
                className="pill-btn secondary"
                disabled={busyKey === 'headcount' || headcountInput === ''}
                onClick={() => handleSaveHeadcount(activeSession.id)}
              >
                <Icon name="users" />
                Save
              </button>
            </div>

            <button
              type="button"
              className="pill-btn primary"
              disabled={busyKey === 'close'}
              onClick={() => handleCloseSession(activeSession.id)}
            >
              <Icon name="check" />
              {busyKey === 'close' ? 'Closing…' : 'Close Session'}
            </button>

            <button
              type="button"
              className="pill-btn danger-soft"
              disabled={busyKey === 'cancel'}
              onClick={() => handleCancelSession(activeSession.id)}
            >
              Cancel
            </button>
          </div>

          <label className="campus-check-row">
            <input
              type="checkbox"
              checked={markAbsentOnClose}
              onChange={(e) => setMarkAbsentOnClose(e.target.checked)}
            />
            <span>Mark absentees on close</span>
          </label>

          {reconciliation && (() => {
            const markedTotal =
              (reconciliation.presentCount || 0) +
              (reconciliation.pendingVerificationCount || 0) +
              (reconciliation.manualOverrideCount || 0)
            const hasCount =
              reconciliation.physicalHeadcount !== null &&
              reconciliation.physicalHeadcount !== undefined
            const diff = hasCount ? markedTotal - reconciliation.physicalHeadcount : null
            const toneClass = diff === null
              ? ''
              : diff > 0
                ? 'is-over'
                : diff < 0
                  ? 'is-under'
                  : 'is-match'
            return (
              <div className={`reconcile-box ${toneClass}`}>
                <div className="reconcile-top">
                  <div className="reconcile-kpis">
                    <span className="reconcile-kpi">
                      <Icon name="check" />
                      Marked <strong>{markedTotal}</strong>
                    </span>
                    <span className="reconcile-kpi-sep" aria-hidden="true">vs</span>
                    <span className="reconcile-kpi">
                      <Icon name="users" />
                      Count <strong>{hasCount ? reconciliation.physicalHeadcount : '-'}</strong>
                    </span>
                  </div>

                  {diff === null ? (
                    <span className="campus-pill">No count</span>
                  ) : diff > 0 ? (
                    <span
                      className="campus-pill danger"
                      title={`${markedTotal} marked vs ${reconciliation.physicalHeadcount} counted`}
                    >
                      +{diff} over count
                    </span>
                  ) : diff < 0 ? (
                    <span
                      className="campus-pill warn"
                      title={`${Math.abs(diff)} counted student(s) not marked yet`}
                    >
                      {diff} unmarked
                    </span>
                  ) : (
                    <span className="campus-pill ok">
                      <Icon name="check" />
                      Matched
                    </span>
                  )}
                </div>

                <div className="reconcile-breakdown">
                  <span className="reconcile-chip" title="Verified OTP check-ins">
                    <Icon name="check" />
                    OTP <strong>{reconciliation.presentCount}</strong>
                  </span>
                  <span
                    className={`reconcile-chip ${reconciliation.pendingVerificationCount > 0 ? 'is-warn' : ''}`}
                    title="Unverified check-ins awaiting approval"
                  >
                    <Icon name="shieldCheck" />
                    Pending <strong>{reconciliation.pendingVerificationCount}</strong>
                  </span>
                  <span
                    className={`reconcile-chip ${reconciliation.manualOverrideCount > 0 ? 'is-accent' : ''}`}
                    title="Manual overrides marked by faculty"
                  >
                    <Icon name="edit" />
                    Override <strong>{reconciliation.manualOverrideCount}</strong>
                  </span>
                </div>

                {diff !== null && diff > 0 && (
                  <p className="reconcile-alert">
                    <Icon name="shieldCheck" />
                    <span>
                      <strong>+{diff} extra</strong> above physical count
                      {reconciliation.manualOverrideCount > 0
                        ? ` (${reconciliation.manualOverrideCount} override${reconciliation.manualOverrideCount === 1 ? '' : 's'})`
                        : ''}
                      , verify student
                    </span>
                  </p>
                )}
              </div>
            )
          })()}

          {(() => {
            const isUnverifiedPending = (rec) =>
              rec.status === 'PENDING_VERIFICATION' && rec.gpsVerified === false
            const unverifiedLocationCount = records.filter(isUnverifiedPending).length
            const sortedRecords = unverifiedLocationCount > 0
              ? [...records].sort((a, b) => Number(isUnverifiedPending(b)) - Number(isUnverifiedPending(a)))
              : records
            return (
              <>
                {unverifiedLocationCount > 0 && (
                  <p className="reconcile-alert location-review-banner" role="alert">
                    <Icon name="mapPin" />
                    <span>
                      <strong>Location not verified</strong> for {unverifiedLocationCount}{' '}
                      {unverifiedLocationCount === 1 ? 'student' : 'students'}. Review and mark Present or Absent manually.
                    </span>
                  </p>
                )}

                <div className="campus-history-list">
                  {sortedRecords.length === 0 ? (
                    <p className="campus-inline-empty">
                      <Icon name="clock" />
                      <span>Waiting for OTP check-ins...</span>
                    </p>
                  ) : (
                    sortedRecords.map((rec) => {
                      const locationAlert = isUnverifiedPending(rec)
                      const gpsLabel = rec.distanceFromCampusMeters != null
                        ? `${Math.round(rec.distanceFromCampusMeters)}m`
                        : rec.otpVerified && !rec.gpsVerified
                          ? 'No GPS fix'
                          : 'Manual'
                      const overrideBusy = busyKey.startsWith(`ov-${rec.studentId}-`)
                      return (
                        <div key={rec.id} className={`campus-history-row ${locationAlert ? 'is-location-alert' : ''}`}>
                          <div>
                            <div className="campus-inline-group">
                              <strong>{rec.studentDisplayName}</strong>
                              {rec.registrationNumber ? (
                                <span className="analytics-reg-badge campus-mono">{rec.registrationNumber}</span>
                              ) : (
                                <span className="campus-tag campus-mono">{rec.rollNumber}</span>
                              )}
                            </div>
                            <div className="campus-meta-pills" style={{ marginTop: 4 }}>
                              <span className="campus-tag">{rec.departmentCode}</span>
                              <span className="campus-meta-chip">
                                <Icon name="calendar" />
                                {shortBatch(rec.batchLabel)}
                              </span>
                              <span className="campus-meta-chip">
                                <Icon name="mapPin" />
                                {gpsLabel}
                              </span>
                            </div>
                            {locationAlert && rec.overrideReason && (
                              <p className="campus-location-review-note">{rec.overrideReason}</p>
                            )}
                          </div>

                          <div className="campus-inline-group">
                            {locationAlert && (
                              <span className="campus-pill warn" title={rec.overrideReason || 'Location not verified'}>
                                <Icon name="mapPin" />
                                Location not verified
                              </span>
                            )}
                            <span className={`campus-pill ${attendanceStatusTone(rec.status)}`}>
                              {formatAttendanceStatus(rec.status)}
                            </span>

                            {rec.studentVerificationStatus !== 'VERIFIED' && (
                              <button
                                type="button"
                                className="pill-btn primary compact"
                                disabled={busyKey === `verify-${rec.studentId}`}
                                onClick={() => handleVerifyFromLive(rec.studentId)}
                              >
                                <Icon name="shieldCheck" />
                                Verify
                              </button>
                            )}

                            {rec.status !== 'PRESENT' && (
                              <button
                                type="button"
                                className="pill-btn secondary compact"
                                disabled={overrideBusy}
                                onClick={() => handleQuickOverride(activeSession.id, rec.studentId, 'PRESENT')}
                              >
                                <Icon name="check" />
                                Present
                              </button>
                            )}

                            {rec.status === 'PENDING_VERIFICATION' && (
                              <button
                                type="button"
                                className="pill-btn danger-soft compact"
                                disabled={overrideBusy}
                                onClick={() => handleQuickOverride(activeSession.id, rec.studentId, 'ABSENT')}
                              >
                                Mark Absent
                              </button>
                            )}
                          </div>
                        </div>
                      )
                    })
                  )}
                </div>
              </>
            )
          })()}
        </div>
      )}

      {showNewSubject ? (
        <FacultySubjectForm
          token={token}
          faculty={faculty}
          departments={departments}
          semesters={semesters}
          existingClasses={classes}
          onCancel={() => setShowNewSubject(false)}
          onSaved={async (created) => {
            setSessionForm((f) => ({ ...f, facultyClassId: String(created.id) }))
            setShowNewSubject(false)
            await onReload()
          }}
        />
      ) : (
        <form className="bento-card campus-form" onSubmit={handleStartSession}>
          <div className="home-section-head">
            <div className="home-icon-heading" title="Start a live attendance session">
              <span className="home-heading-icon" aria-hidden="true">
                <Icon name="sparkles" />
              </span>
              <h3>Take Attendance</h3>
            </div>
            <button type="button" className="pill-btn secondary compact" onClick={() => setShowNewSubject(true)}>
              + Subject
            </button>
          </div>

          {activeClasses.length === 0 ? (
            <p className="campus-notice warn">
              Create an active subject above to start taking live OTP + GPS attendance.
            </p>
          ) : (
            <>
              <div className="campus-grid-2">
                <div className="form-label">
                  <span>Subject <em className="req">Required</em></span>
                  <SubjectPicker
                    classes={activeClasses}
                    value={effectiveClassId}
                    ariaLabel="Subject"
                    onChange={(nextId) => setSessionForm((f) => ({ ...f, facultyClassId: nextId }))}
                  />
                </div>

                <label className="form-label">
                  <span>Class Mode <em className="req">Required</em></span>
                  <select
                    className="select-box"
                    value={sessionForm.sessionType}
                    onChange={(e) => setSessionForm((f) => ({ ...f, sessionType: e.target.value }))}
                  >
                    <option value="REGULAR">Regular Class (Normal)</option>
                    <option value="EXTRA">Extra Class</option>
                  </select>
                </label>

                <label className="form-label">
                  <span>Start Time</span>
                  <input
                    className="solo-input campus-mono"
                    type="time"
                    required
                    value={sessionForm.scheduledStart}
                    onChange={(e) => setSessionForm((f) => ({ ...f, scheduledStart: e.target.value }))}
                  />
                </label>

                <label className="form-label">
                  <span>End Time</span>
                  <input
                    className="solo-input campus-mono"
                    type="time"
                    required
                    value={sessionForm.scheduledEnd}
                    onChange={(e) => setSessionForm((f) => ({ ...f, scheduledEnd: e.target.value }))}
                  />
                </label>

                <label className="form-label">
                  <span>Room <em className="opt">Optional</em></span>
                  <input
                    className="solo-input"
                    type="text"
                    maxLength={50}
                    placeholder="e.g. Room B-204"
                    value={sessionForm.roomLabel}
                    onChange={(e) => setSessionForm((f) => ({ ...f, roomLabel: e.target.value }))}
                  />
                </label>

                <label className="form-label">
                  <span>Topic Covered <em className="opt">Optional</em></span>
                  <input
                    className="solo-input"
                    type="text"
                    maxLength={250}
                    placeholder="e.g. Trees & Graph Traversal"
                    value={sessionForm.topicCovered}
                    onChange={(e) => setSessionForm((f) => ({ ...f, topicCovered: e.target.value }))}
                  />
                </label>
              </div>

              {sessionForm.sessionType === 'REGULAR' && (
                <label className="campus-check-row">
                  <input
                    type="checkbox"
                    checked={sessionForm.addToRoutine}
                    onChange={(e) => setSessionForm((f) => ({ ...f, addToRoutine: e.target.checked }))}
                  />
                  <span>Add regular slot to routine</span>
                </label>
              )}

              <label className="campus-check-row">
                <input
                  type="checkbox"
                  checked={sessionForm.useCurrentGps}
                  onChange={(e) => setSessionForm((f) => ({ ...f, useCurrentGps: e.target.checked }))}
                />
                <span>Use my current GPS as geofence</span>
              </label>

              <div className="profile-actions-row">
                <button type="submit" className="pill-btn primary" disabled={busyKey === 'start'}>
                  <Icon name="sparkles" />
                  {busyKey === 'start' ? 'Starting…' : 'Start OTP Session'}
                </button>
              </div>
            </>
          )}
        </form>
      )}
    </div>
  )
}

export function FacultyAcademicPanel({
  token,
  userId,
  faculty,
  classes,
  sessions,
  departmentStudents,
  departments,
  semesters,
  onReload,
}) {
  const [subjectFormState, setSubjectFormState] = useState(null)
  const [showArchivedClasses, setShowArchivedClasses] = useState(false)
  const [statusFilter, setStatusFilter] = useState('PENDING')
  const [logsModal, setLogsModal] = useState(null)
  const [busyKey, setBusyKey] = useState('')
  const [feedback, setFeedback] = useState(null)

  const activeClassCount = useMemo(
    () => (classes || []).filter((c) => c.active !== false).length,
    [classes],
  )
  const archivedClassCount = (classes || []).length - activeClassCount
  const visibleClasses = useMemo(
    () => (classes || []).filter((c) => showArchivedClasses || c.active !== false),
    [classes, showArchivedClasses],
  )

  const filteredStudents = (departmentStudents || []).filter(
    (s) => statusFilter === 'ALL' || s.verificationStatus === statusFilter,
  )

  async function handleToggleClassStatus(cls) {
    setBusyKey(`cls-${cls.id}`)
    setFeedback(null)
    try {
      await toggleFacultyClassStatus(token, cls.id, cls.active === false)
      setFeedback({
        type: 'success',
        message: `${cls.subjectName} (${formatDepartmentList(cls.allowedDepartments)}) ${
          cls.active === false ? 'restored' : 'archived'
        }.`,
      })
      await onReload()
    } catch (err) {
      setFeedback({ type: 'error', message: err.message })
    } finally {
      setBusyKey('')
    }
  }

  async function handleVerify(student, approved) {
    setBusyKey(`st-${student.id}`)
    setFeedback(null)
    try {
      await verifyOrRejectStudent(token, student.id, {
        verifierUserId: userId,
        approved,
        remarks: approved
          ? `Verified by ${faculty.displayName} (Faculty)`
          : `Rejected by ${faculty.displayName} (Faculty)`,
      })
      setFeedback({
        type: 'success',
        message: `${student.displayName || student.rollNumber} marked ${approved ? 'VERIFIED' : 'REJECTED'}.`,
      })
      await onReload()
    } catch (err) {
      setFeedback({ type: 'error', message: err.message })
    } finally {
      setBusyKey('')
    }
  }

  async function openLogs(student) {
    setBusyKey(`logs-${student.id}`)
    try {
      const logs = await getStudentVerificationLogs(token, student.id)
      setLogsModal({ student, logs })
    } catch (err) {
      setFeedback({ type: 'error', message: err.message })
    } finally {
      setBusyKey('')
    }
  }

  async function handleDownloadCsv() {
    setBusyKey('csv')
    setFeedback(null)
    try {
      await downloadFacultyCsv(token, { facultyId: faculty.id })
      setFeedback({ type: 'success', message: 'Downloaded attendance CSV report.' })
    } catch (err) {
      setFeedback({ type: 'error', message: err.message })
    } finally {
      setBusyKey('')
    }
  }

  return (
    <div className="campus-stack">
      {feedback && (
        <p className={`campus-notice ${feedback.type === 'error' ? 'error' : 'success'}`} role="alert">
          {feedback.message}
        </p>
      )}

      {subjectFormState ? (
        <FacultySubjectForm
          key={`${subjectFormState.mode}-${subjectFormState.target?.id || 'new'}`}
          token={token}
          faculty={faculty}
          departments={departments}
          semesters={semesters}
          existingClasses={classes}
          mode={subjectFormState.mode}
          initialClass={subjectFormState.target}
          onCancel={() => setSubjectFormState(null)}
          onSaved={async (saved) => {
            const actionLabel = subjectFormState.mode === 'edit' ? 'updated' : 'created'
            setSubjectFormState(null)
            setFeedback({
              type: 'success',
              message: `${saved.subjectName} (${formatDepartmentList(saved.allowedDepartments)}) ${actionLabel}.`,
            })
            await onReload()
          }}
        />
      ) : (
        <div id="academic-subjects" className="bento-card campus-scroll-target">
          <div className="home-section-head">
            <div className="home-icon-heading" title="Subjects and target branches">
              <span className="home-heading-icon" aria-hidden="true">
                <Icon name="book" />
              </span>
              <h3>Subjects</h3>
              <span className="home-count-pill">{activeClassCount}</span>
            </div>
            <div className="campus-inline-group">
              {archivedClassCount > 0 && (
                <button
                  type="button"
                  className={`campus-filter-chip ${showArchivedClasses ? 'active' : ''}`}
                  title={showArchivedClasses ? 'Hide archived subjects' : 'Show archived subjects'}
                  onClick={() => setShowArchivedClasses((prev) => !prev)}
                >
                  <Icon name="archive" />
                  {showArchivedClasses ? 'Hide' : `Archived (${archivedClassCount})`}
                </button>
              )}
              <button
                type="button"
                className="pill-btn primary"
                title="Create a new subject"
                onClick={() => setSubjectFormState({ mode: 'create', target: null })}
              >
                + Subject
              </button>
            </div>
          </div>

          <div className="campus-chip-list">
            {visibleClasses.length === 0 ? (
              <p className="campus-inline-empty">
                <Icon name="book" />
                <span>No active subjects</span>
              </p>
            ) : (
              visibleClasses.map((c) => {
                const isArchived = c.active === false
                const isLab = c.subjectType === 'LAB'
                const shortSem = String(c.semesterName || '').replace(/\bSemester\b/i, 'Sem').trim()
                return (
                  <div key={c.id} className={`campus-mini-card ${isArchived ? 'is-archived' : ''}`}>
                    <div className="campus-mini-card-head">
                      <span
                        className={`campus-mini-icon ${isLab ? 'tone-purple' : 'tone-blue'}`}
                        aria-hidden="true"
                      >
                        <Icon name={isLab ? 'code' : 'book'} />
                      </span>
                      <div className="campus-mini-title-wrap">
                        <div className="campus-mini-kicker">
                          {c.subjectCode && (
                            <span className="subject-picker-kicker-code campus-mono" title="Subject Code">
                              {c.subjectCode}
                            </span>
                          )}
                          {c.subjectCode && <span className="subject-picker-kicker-sep" aria-hidden="true">·</span>}
                          <span className={`subject-picker-kicker-type ${isLab ? 'is-lab' : ''}`}>
                            {formatSubjectType(c.subjectType)}
                          </span>
                          {isArchived && <span className="campus-pill warn">Archived</span>}
                        </div>
                        <strong className="campus-mini-title">{c.subjectName}</strong>
                      </div>
                    </div>
                    {(c.allowedDepartments || []).length > 0 && (
                      <div className="campus-chip-row">
                        {c.allowedDepartments.map((d) => (
                          <span key={d.id} className="campus-tag" title={d.name}>
                            {formatDepartmentLabel(d)}
                          </span>
                        ))}
                      </div>
                    )}
                    <div className="campus-meta-pills">
                      {shortSem && (
                        <span className="campus-meta-chip" title={c.semesterName}>
                          <Icon name="cap" />
                          {shortSem}
                        </span>
                      )}
                      <span
                        className="campus-meta-chip"
                        title={c.batchLabel ? `Session ${c.batchLabel}` : 'All Batches'}
                      >
                        <Icon name="calendar" />
                        {c.batchLabel ? shortBatch(c.batchLabel) : 'All'}
                      </span>
                      <span className="campus-meta-chip campus-mono" title="Class Join Code">
                        <Icon name="link" />
                        {c.joinCode}
                      </span>
                      <span
                        className="campus-meta-chip"
                        title={c.openToDepartments ? 'Open to target branch students' : 'Join by code only'}
                      >
                        <Icon name={c.openToDepartments ? 'users' : 'lock'} />
                        {c.openToDepartments ? 'Branch' : 'Code'}
                      </span>
                    </div>
                    <div className="campus-mini-card-actions">
                      <button
                        type="button"
                        className="pill-btn secondary compact"
                        title="Copy subject to another branch"
                        onClick={() => setSubjectFormState({ mode: 'clone', target: c })}
                      >
                        <Icon name="copy" />
                        Branch
                      </button>
                      <button
                        type="button"
                        className="pill-btn secondary compact"
                        title="Edit subject"
                        onClick={() => setSubjectFormState({ mode: 'edit', target: c })}
                      >
                        <Icon name="edit" />
                        Edit
                      </button>
                      <button
                        type="button"
                        className="pill-btn secondary compact"
                        title={isArchived ? 'Restore subject' : 'Archive subject'}
                        disabled={busyKey === `cls-${c.id}`}
                        onClick={() => handleToggleClassStatus(c)}
                      >
                        <Icon name={isArchived ? 'refresh' : 'archive'} />
                        {busyKey === `cls-${c.id}`
                          ? 'Saving…'
                          : isArchived
                            ? 'Restore'
                            : 'Archive'}
                      </button>
                    </div>
                  </div>
                )
              })
            )}
          </div>
        </div>
      )}

      <div className="bento-card">
        <div className="home-section-head">
          <div
            className="home-icon-heading"
            title="Verified student identities lock permanently with an audit log"
          >
            <span className="home-heading-icon" aria-hidden="true">
              <Icon name="shieldCheck" />
            </span>
            <h3>Verification</h3>
            <span className="campus-tag">{formatBranchShort(faculty.departmentName || faculty.departmentCode)}</span>
          </div>
          <div className="campus-chip-row" role="group" aria-label="Filter students by verification status">
            {[
              { key: 'PENDING', label: 'Pending' },
              { key: 'VERIFIED', label: 'Verified' },
              { key: 'REJECTED', label: 'Rejected' },
              { key: 'ALL', label: 'All' },
            ].map((item) => (
              <button
                key={item.key}
                type="button"
                className={`campus-filter-chip ${statusFilter === item.key ? 'active' : ''}`}
                onClick={() => setStatusFilter(item.key)}
              >
                {item.label}
              </button>
            ))}
          </div>
        </div>

        <div className="campus-history-list">
          {filteredStudents.length === 0 ? (
            <p className="campus-inline-empty">
              <Icon name="users" />
              <span>No {statusFilter === 'ALL' ? '' : `${statusFilter.toLowerCase()} `}students</span>
            </p>
          ) : (
            filteredStudents.map((s) => (
              <div key={s.id} className="campus-history-row">
                <div>
                  <div className="campus-inline-group">
                    <strong>{s.displayName || s.username}</strong>
                    {s.registrationNumber && (
                      <span className="campus-reg-badge campus-mono" title="Registration Number">
                        {s.registrationNumber}
                      </span>
                    )}
                    {s.rollNumber && (
                      <span className="campus-tag campus-mono" title="Roll Number">
                        {s.rollNumber}
                      </span>
                    )}
                  </div>
                  <div className="campus-meta-pills" style={{ marginTop: 4 }}>
                    {s.semesterName && (
                      <span className="campus-meta-chip">
                        <Icon name="cap" />
                        {String(s.semesterName).replace(/\bSemester\b/i, 'Sem').trim()}
                      </span>
                    )}
                    {s.batchLabel && (
                      <span className="campus-meta-chip">
                        <Icon name="calendar" />
                        {shortBatch(s.batchLabel)}
                      </span>
                    )}
                    {s.email && <span className="campus-subtext">{s.email}</span>}
                  </div>
                </div>
                <div className="campus-inline-group">
                  <span
                    className={`campus-pill ${
                      s.verificationStatus === 'VERIFIED'
                        ? 'ok'
                        : s.verificationStatus === 'REJECTED'
                          ? 'danger'
                          : 'warn'
                    }`}
                  >
                    {s.verificationStatus}
                  </span>
                  {s.verificationStatus !== 'VERIFIED' && (
                    <>
                      <button
                        type="button"
                        className="pill-btn primary compact"
                        disabled={busyKey === `st-${s.id}`}
                        onClick={() => handleVerify(s, true)}
                      >
                        <Icon name="check" />
                        Verify
                      </button>
                      {s.verificationStatus === 'PENDING' && (
                        <button
                          type="button"
                          className="pill-btn danger-soft compact"
                          disabled={busyKey === `st-${s.id}`}
                          onClick={() => handleVerify(s, false)}
                        >
                          Reject
                        </button>
                      )}
                    </>
                  )}
                  <button
                    type="button"
                    className="pill-btn secondary compact"
                    disabled={busyKey === `logs-${s.id}`}
                    onClick={() => openLogs(s)}
                  >
                    <Icon name="fileText" />
                    Logs
                  </button>
                </div>
              </div>
            ))
          )}
        </div>
      </div>

      <FacultyClassAnalyticsCard
        token={token}
        classes={classes}
        sessions={sessions}
      />

      <FacultySessionReportsCard
        token={token}
        userId={userId}
        sessions={sessions}
        semesters={semesters}
        exportingCsv={busyKey === 'csv'}
        onExportCsv={handleDownloadCsv}
        onReload={onReload}
      />

      {logsModal && (
        <div className="bento-card">
          <div className="home-section-head">
            <h3>Verification Audit · {logsModal.student.rollNumber}</h3>
            <button type="button" className="pill-btn secondary" onClick={() => setLogsModal(null)}>
              Close
            </button>
          </div>
          <div className="campus-history-list">
            {logsModal.logs.map((l) => (
              <div key={l.id} className="campus-history-row">
                <div>
                  <strong>{l.action}</strong> ({l.fromStatus || '-'} → {l.toStatus})
                  <div className="campus-subtext">
                    {l.actorName} ({l.actorRole}) · {l.remarks || '-'}
                  </div>
                </div>
                <span className="campus-subtext">{new Date(l.createdAt).toLocaleString()}</span>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  )
}

function FacultySessionReportsCard({
  token,
  userId,
  sessions,
  semesters,
  exportingCsv,
  onExportCsv,
  onReload,
}) {
  const [semesterFilter, setSemesterFilter] = useState('ALL')
  const [selectedSessionId, setSelectedSessionId] = useState(null)
  const [sheetState, setSheetState] = useState({ loading: false, error: '', data: null })
  const [sheetTab, setSheetTab] = useState('ALL')
  const [actionBusyKey, setActionBusyKey] = useState('')
  const sheetCardRef = useRef(null)

  const semesterOptions = useMemo(() => {
    const byId = new Map()
    for (const sem of semesters || []) {
      byId.set(String(sem.id), {
        id: String(sem.id),
        label: `${sem.name}${sem.academicYearLabel ? ` · ${sem.academicYearLabel}` : ''}`,
        order: Number(sem.semesterNumber || 0),
      })
    }
    for (const s of sessions || []) {
      if (s.semesterId != null && !byId.has(String(s.semesterId))) {
        byId.set(String(s.semesterId), {
          id: String(s.semesterId),
          label: `${s.semesterName}${s.academicYearLabel ? ` · ${s.academicYearLabel}` : ''}`,
          order: Number(s.semesterNumber || 0),
        })
      }
    }
    return [...byId.values()].sort((a, b) => a.order - b.order || a.label.localeCompare(b.label))
  }, [semesters, sessions])

  const filteredSessions = useMemo(
    () =>
      (sessions || []).filter(
        (s) => semesterFilter === 'ALL' || String(s.semesterId) === semesterFilter,
      ),
    [sessions, semesterFilter],
  )

  const groupedByDate = useMemo(() => {
    const groups = new Map()
    for (const s of filteredSessions) {
      const key = s.sessionDate || 'Unknown Date'
      if (!groups.has(key)) groups.set(key, [])
      groups.get(key).push(s)
    }
    return [...groups.entries()].sort((a, b) => b[0].localeCompare(a[0]))
  }, [filteredSessions])

  async function openSessionSheet(sessionId, resetFilter = true) {
    setSelectedSessionId(sessionId)
    if (resetFilter) setSheetTab('ALL')
    setSheetState({ loading: true, error: '', data: null })
    requestAnimationFrame(() => {
      sheetCardRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' })
    })
    try {
      const data = await getSessionSheet(token, sessionId)
      setSheetState({ loading: false, error: '', data })
    } catch (err) {
      setSheetState({ loading: false, error: err.message || 'Unable to load class roster.', data: null })
    }
  }

  async function handleSheetOverride(studentId, nextStatus) {
    if (!sheetState.data?.session?.id || actionBusyKey) return
    const key = `${studentId}-${nextStatus}`
    setActionBusyKey(key)
    try {
      await overrideAttendanceRecord(token, sheetState.data.session.id, {
        studentId,
        actorUserId: userId,
        status: nextStatus,
        reason: `Updated from session report (${nextStatus})`,
      })
      const updated = await getSessionSheet(token, sheetState.data.session.id)
      setSheetState({ loading: false, error: '', data: updated })
      await onReload()
    } catch (err) {
      setSheetState((prev) => ({ ...prev, error: err.message || 'Unable to update attendance.' }))
    } finally {
      setActionBusyKey('')
    }
  }

  function renderStudentEntryRow(entry, isPresent, sessionId, sessionCancelled) {
    const rowStatus = entry.marked ? formatAttendanceStatus(entry.status) : 'Not Marked'
    const rowTone = entry.marked
      ? attendanceStatusTone(entry.status)
      : 'neutral'
    const locationAlert = Boolean(entry.marked && entry.status === 'PENDING_VERIFICATION' && !entry.gpsVerified)
    const gpsNote = entry.marked && entry.distanceFromCampusMeters != null
      ? ` · ${Math.round(entry.distanceFromCampusMeters)}m`
      : entry.marked && entry.otpVerified && !entry.gpsVerified
        ? ' · No GPS fix'
        : ''

    return (
      <div
        key={`${sessionId}-${entry.studentId}`}
        className={`campus-history-row ${locationAlert ? 'is-location-alert' : ''}`}
      >
        <div>
          <strong>{entry.displayName}</strong>{' '}
          <span className="campus-mono campus-subtext">({entry.rollNumber})</span>
          <div className="campus-subtext">
            {entry.departmentCode} · {entry.batchLabel}
            {gpsNote}
          </div>
          {locationAlert && entry.overrideReason && (
            <p className="campus-location-review-note">{entry.overrideReason}</p>
          )}
        </div>

        <div className="campus-inline-group">
          {locationAlert && (
            <span className="campus-pill warn" title={entry.overrideReason || 'Location not verified'}>
              <Icon name="mapPin" />
              Location not verified
            </span>
          )}
          <span className={`campus-pill ${rowTone}`}>{rowStatus}</span>
          {!sessionCancelled && (
            entry.status === 'PENDING_VERIFICATION' ? (
              <>
                <button
                  type="button"
                  className="pill-btn primary compact"
                  disabled={Boolean(actionBusyKey)}
                  onClick={() => handleSheetOverride(entry.studentId, 'PRESENT')}
                >
                  <Icon name="check" />
                  {actionBusyKey === `${entry.studentId}-PRESENT` ? 'Saving...' : 'Mark Present'}
                </button>
                <button
                  type="button"
                  className="pill-btn danger-soft compact"
                  disabled={Boolean(actionBusyKey)}
                  onClick={() => handleSheetOverride(entry.studentId, 'ABSENT')}
                >
                  {actionBusyKey === `${entry.studentId}-ABSENT` ? 'Saving...' : 'Mark Absent'}
                </button>
              </>
            ) : isPresent ? (
              <button
                type="button"
                className="pill-btn danger-soft compact"
                disabled={Boolean(actionBusyKey)}
                onClick={() => handleSheetOverride(entry.studentId, 'ABSENT')}
              >
                {actionBusyKey === `${entry.studentId}-ABSENT` ? 'Saving...' : 'Mark Absent'}
              </button>
            ) : (
              <button
                type="button"
                className="pill-btn primary compact"
                disabled={Boolean(actionBusyKey)}
                onClick={() => handleSheetOverride(entry.studentId, 'PRESENT')}
              >
                <Icon name="check" />
                {actionBusyKey === `${entry.studentId}-PRESENT` ? 'Saving...' : 'Mark Present'}
              </button>
            )
          )}
        </div>
      </div>
    )
  }

  if (selectedSessionId) {
    const sheet = sheetState.data
    const sheetSession = sheet?.session || (sessions || []).find((s) => s.id === selectedSessionId)
    const presentList = sheet?.presentStudents || []
    const absentList = sheet?.absentStudents || []
    const presentTotal = Number(sheet?.presentCount || 0) + Number(sheet?.pendingVerificationCount || 0)
    const absentTotal = Number(sheet?.absentCount || 0) + Number(sheet?.notMarkedCount || 0)
    const isCancelled = sheetSession?.status === 'CANCELLED'

    return (
      <div ref={sheetCardRef} className="bento-card report-sheet-card campus-scroll-target">
        <div className="home-section-head">
          <button
            type="button"
            className="home-back-chip"
            onClick={() => {
              setSelectedSessionId(null)
              setSheetState({ loading: false, error: '', data: null })
            }}
          >
            <Icon name="chevronLeft" />
            <span>All Sessions</span>
          </button>

          <button
            type="button"
            className="pill-btn secondary compact"
            disabled={sheetState.loading}
            onClick={() => openSessionSheet(selectedSessionId, false)}
          >
            <span className={sheetState.loading ? 'campus-spin' : ''} aria-hidden="true">
              <Icon name="refresh" />
            </span>
            {sheetState.loading ? 'Refreshing…' : 'Refresh'}
          </button>
        </div>

        {sheetSession && (
          <div className="report-sheet-hero">
            <div className="campus-session-top">
              <div className="campus-session-title-wrap">
                <h3>{sheetSession.subjectName}</h3>
                <div className="campus-meta-pills">
                  {sheetSession.allowedDepartments?.length > 0 && (
                    <span className="campus-tag">
                      {formatDepartmentList(sheetSession.allowedDepartments)}
                    </span>
                  )}
                  <span className="campus-meta-chip">
                    <Icon name="calendar" />
                    {formatSessionDateHeading(sheetSession.sessionDate)} ·{' '}
                    {formatTimeRange(sheetSession.scheduledStart, sheetSession.scheduledEnd)}
                  </span>
                  <span className="campus-meta-chip">
                    <Icon name="cap" />
                    {sheetSession.semesterName} · Batch {sheetSession.batchLabel || 'All'}
                  </span>
                  <span className="campus-meta-chip">
                    <Icon name="mapPin" />
                    {sheetSession.roomLabel || 'Room TBA'}
                  </span>
                  <span className="campus-tag">{formatClassMode(sheetSession.classModeLabel)}</span>
                </div>
              </div>
              <span
                className={`campus-pill ${
                  sheetSession.status === 'OPEN' ? 'live' : sheetSession.status === 'CLOSED' ? 'ok' : 'danger'
                }`}
              >
                {sheetSession.status}
              </span>
            </div>
          </div>
        )}

        {sheetState.error && (
          <p className="campus-notice error" role="alert">
            {sheetState.error}
          </p>
        )}

        {sheetState.loading && !sheet ? (
          <SectionSkeleton variant="sheet" label="Loading present and absent student list…" />
        ) : sheet ? (
          <div className={`analytics-body ${sheetState.loading ? 'is-updating' : ''}`}>
            <AsyncProgressBar active={sheetState.loading} label="Refreshing attendance sheet…" />
            <div className="sheet-summary-grid">
              <div className="sheet-metric tone-ok">
                <strong>{presentTotal}</strong>
                <span>
                  Present{sheet.pendingVerificationCount > 0 ? ` (${sheet.pendingVerificationCount} pending)` : ''}
                </span>
              </div>
              <div className="sheet-metric tone-warn">
                <strong>{absentTotal}</strong>
                <span>Not Present</span>
              </div>
              <div className="sheet-metric">
                <strong>{sheet.totalRosterCount}</strong>
                <span>Total Class</span>
              </div>
            </div>

            <div className="campus-chip-row">
              <button
                type="button"
                className={`campus-filter-chip ${sheetTab === 'ALL' ? 'active' : ''}`}
                onClick={() => setSheetTab('ALL')}
              >
                All ({sheet.totalRosterCount})
              </button>
              <button
                type="button"
                className={`campus-filter-chip ${sheetTab === 'PRESENT' ? 'active' : ''}`}
                onClick={() => setSheetTab('PRESENT')}
              >
                Present ({presentTotal})
              </button>
              <button
                type="button"
                className={`campus-filter-chip ${sheetTab === 'ABSENT' ? 'active' : ''}`}
                onClick={() => setSheetTab('ABSENT')}
              >
                Not Present ({absentTotal})
              </button>
            </div>

            {(sheetTab === 'ALL' || sheetTab === 'PRESENT') && (() => {
              const isSheetUnverifiedPending = (entry) =>
                Boolean(entry.marked && entry.status === 'PENDING_VERIFICATION' && !entry.gpsVerified)
              const unverifiedSheetCount = presentList.filter(isSheetUnverifiedPending).length
              const sortedPresentList = unverifiedSheetCount > 0
                ? [...presentList].sort((a, b) => Number(isSheetUnverifiedPending(b)) - Number(isSheetUnverifiedPending(a)))
                : presentList
              return (
                <div className="report-roster-group">
                  <div className="report-roster-title ok">
                    <Icon name="check" />
                    <span>Present on this day ({presentList.length})</span>
                  </div>
                  {unverifiedSheetCount > 0 && (
                    <p className="reconcile-alert location-review-banner" role="alert">
                      <Icon name="mapPin" />
                      <span>
                        <strong>Location not verified</strong> for {unverifiedSheetCount}{' '}
                        {unverifiedSheetCount === 1 ? 'student' : 'students'}. Review and mark Present or Absent manually.
                      </span>
                    </p>
                  )}
                  {sortedPresentList.length === 0 ? (
                    <p className="campus-subtext">No student marked present for this class.</p>
                  ) : (
                    <div className="campus-history-list">
                      {sortedPresentList.map((entry) =>
                        renderStudentEntryRow(entry, true, sheetSession.id, isCancelled),
                      )}
                    </div>
                  )}
                </div>
              )
            })()}

            {(sheetTab === 'ALL' || sheetTab === 'ABSENT') && (
              <div className="report-roster-group">
                <div className="report-roster-title warn">
                  <Icon name="users" />
                  <span>Not Present ({absentList.length})</span>
                </div>
                {absentList.length === 0 ? (
                  <p className="campus-subtext">Every eligible student was present on this day.</p>
                ) : (
                  <div className="campus-history-list">
                    {absentList.map((entry) =>
                      renderStudentEntryRow(entry, false, sheetSession.id, isCancelled),
                    )}
                  </div>
                )}
              </div>
            )}
          </div>
        ) : null}
      </div>
    )
  }

  return (
    <div id="academic-reports" className="bento-card campus-live-card campus-scroll-target">
      <div className="home-section-head">
        <div className="home-icon-heading" title="Tap any session to inspect present and absent students">
          <span className="home-heading-icon" aria-hidden="true">
            <Icon name="fileText" />
          </span>
          <h3>Sessions</h3>
          <span className="home-count-pill">{filteredSessions.length}</span>
        </div>
        <div className="campus-inline-group">
          {semesterOptions.length > 0 && (
            <select
              className="select-box report-semester-select"
              aria-label="Filter by semester"
              value={semesterFilter}
              onChange={(e) => setSemesterFilter(e.target.value)}
            >
              <option value="ALL">All Semesters</option>
              {semesterOptions.map((sem) => (
                <option key={sem.id} value={sem.id}>
                  {sem.label}
                </option>
              ))}
            </select>
          )}
          <button
            type="button"
            className="pill-btn primary compact"
            title="Export session reports as CSV"
            disabled={exportingCsv}
            onClick={onExportCsv}
          >
            <Icon name="download" />
            {exportingCsv ? 'Exporting…' : 'CSV'}
          </button>
        </div>
      </div>

      {groupedByDate.length === 0 ? (
        <p className="campus-inline-empty">
          <Icon name="calendar" />
          <span>No sessions recorded</span>
        </p>
      ) : (
        <div className="report-date-groups">
          {groupedByDate.map(([dateKey, daySessions]) => (
            <div key={dateKey} className="report-date-group">
              <div className="report-date-head">
                <span className="report-date-label">
                  <Icon name="calendar" />
                  <strong>{formatSessionDateHeading(dateKey)}</strong>
                </span>
                <span className="campus-pill">
                  {daySessions.length} {daySessions.length === 1 ? 'class' : 'classes'}
                </span>
              </div>

              <div className="campus-history-list">
                {daySessions.map((s) => (
                  <button
                    key={s.id}
                    type="button"
                    className="report-session-item"
                    onClick={() => openSessionSheet(s.id)}
                  >
                    <div className="report-session-main">
                      <div className="report-session-title-row">
                        <strong>{s.subjectName}</strong>
                        {s.allowedDepartments?.length > 0 && (
                          <span className="campus-tag">
                            {formatDepartmentList(s.allowedDepartments)}
                          </span>
                        )}
                        <span className="campus-tag">{formatClassMode(s.classModeLabel)}</span>
                      </div>
                      <div className="campus-meta-pills">
                        <span className="campus-meta-chip" title={s.semesterName}>
                          <Icon name="cap" />
                          {String(s.semesterName || '').replace(/\bSemester\b/i, 'Sem').trim()}
                          {s.batchLabel ? ` · ${shortBatch(s.batchLabel)}` : ` · ${s.academicYearLabel}`}
                        </span>
                        <span className="campus-meta-chip">
                          <Icon name="clock" />
                          {formatTimeRange(s.scheduledStart, s.scheduledEnd)}
                        </span>
                        <span className="campus-meta-chip">
                          <Icon name="mapPin" />
                          {s.roomLabel || 'TBA'}
                        </span>
                      </div>
                    </div>

                    <div className="report-session-right">
                      <span
                        className={`campus-pill ${
                          s.status === 'OPEN' ? 'live' : s.status === 'CLOSED' ? 'ok' : 'danger'
                        }`}
                      >
                        {s.status}
                      </span>
                      <span className="report-session-chevron" aria-hidden="true">
                        <Icon name="chevronRight" />
                      </span>
                    </div>
                  </button>
                ))}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  )
}

export function FacultyCalendarPanel({ token, classes, timetable, onReload }) {
  const activeClasses = useMemo(
    () => (classes || []).filter((c) => c.active !== false),
    [classes],
  )
  const [form, setForm] = useState(() => ({
    facultyClassId: activeClasses[0]?.id ? String(activeClasses[0].id) : '',
    dayOfWeek: WEEKDAYS[Math.min(5, (new Date().getDay() + 6) % 7)],
    startTime: '10:00',
    endTime: '11:00',
    roomLabel: '',
  }))
  const [busy, setBusy] = useState(false)
  const [feedback, setFeedback] = useState(null)
  const effectiveClassId = activeClasses.some((c) => String(c.id) === form.facultyClassId)
    ? form.facultyClassId
    : (activeClasses[0]?.id ? String(activeClasses[0].id) : '')

  async function handleAddSlot(event) {
    event.preventDefault()
    if (busy || !effectiveClassId) return
    setBusy(true)
    setFeedback(null)
    try {
      await createTimetableSlot(token, {
        facultyClassId: Number(effectiveClassId),
        dayOfWeek: form.dayOfWeek,
        startTime: form.startTime,
        endTime: form.endTime,
        roomLabel: form.roomLabel.trim() || null,
      })
      setFeedback({ type: 'success', message: 'Routine slot added.' })
      await onReload()
    } catch (err) {
      setFeedback({ type: 'error', message: err.message })
    } finally {
      setBusy(false)
    }
  }

  async function handleToggleSlot(slot) {
    setBusy(true)
    try {
      await toggleTimetableSlotStatus(token, slot.id, !slot.active)
      await onReload()
    } catch (err) {
      setFeedback({ type: 'error', message: err.message })
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="campus-stack">
      {activeClasses.length > 0 && (
        <form className="bento-card campus-form" onSubmit={handleAddSlot}>
          <div className="home-section-head">
            <div className="home-icon-heading" title="Add weekly routine slot">
              <span className="home-heading-icon" aria-hidden="true">
                <Icon name="calendar" />
              </span>
              <h3>Add Routine Slot</h3>
            </div>
          </div>
          <div className="campus-grid-2">
            <div className="form-label">
              <span>Subject</span>
              <SubjectPicker
                classes={activeClasses}
                value={effectiveClassId}
                ariaLabel="Routine subject"
                onChange={(nextId) => setForm((f) => ({ ...f, facultyClassId: nextId }))}
              />
            </div>
            <label className="form-label">
              <span>Day</span>
              <select
                className="select-box"
                value={form.dayOfWeek}
                onChange={(e) => setForm((f) => ({ ...f, dayOfWeek: e.target.value }))}
              >
                {WEEKDAYS.map((d) => <option key={d} value={d}>{d}</option>)}
              </select>
            </label>
            <label className="form-label">
              <span>Start Time</span>
              <input
                className="solo-input campus-mono"
                type="time"
                required
                value={form.startTime}
                onChange={(e) => setForm((f) => ({ ...f, startTime: e.target.value }))}
              />
            </label>
            <label className="form-label">
              <span>End Time</span>
              <input
                className="solo-input campus-mono"
                type="time"
                required
                value={form.endTime}
                onChange={(e) => setForm((f) => ({ ...f, endTime: e.target.value }))}
              />
            </label>
            <label className="form-label">
              <span>Room</span>
              <input
                className="solo-input"
                type="text"
                placeholder="Room B-204"
                value={form.roomLabel}
                onChange={(e) => setForm((f) => ({ ...f, roomLabel: e.target.value }))}
              />
            </label>
          </div>
          {feedback && (
            <p className={`campus-notice ${feedback.type === 'error' ? 'error' : 'success'}`}>
              {feedback.message}
            </p>
          )}
          <div className="profile-actions-row">
            <button type="submit" className="pill-btn primary" disabled={busy}>
              Save Routine Slot
            </button>
          </div>
        </form>
      )}

      {timetable.length === 0 ? (
        <div className="bento-card">
          <div className="home-icon-heading">
            <span className="home-heading-icon" aria-hidden="true">
              <Icon name="calendar" />
            </span>
            <h3>Weekly Routine</h3>
          </div>
          <p className="campus-inline-empty" style={{ marginTop: 10 }}>
            <Icon name="clock" />
            <span>No routine slots added yet</span>
          </p>
        </div>
      ) : (
        WEEKDAYS.filter((day) => timetable.some((slot) => slot.dayOfWeek === day)).map((day) => (
          <div key={day} className="home-classes-card">
            <div className="home-section-head">
              <div className="home-icon-heading">
                <span className="home-heading-icon" aria-hidden="true">
                  <Icon name="calendar" />
                </span>
                <h3>{day}</h3>
              </div>
            </div>
            <div className="home-classes-list">
              {timetable
                .filter((slot) => slot.dayOfWeek === day)
                .map((slot) => (
                  <div key={slot.id} className="home-class-row">
                    <span className={`class-track-dot ${slot.active ? 'ongoing' : 'next'}`} aria-hidden="true" />
                    <span className="class-icon-box tone-purple" aria-hidden="true">
                      <Icon name="calendar" />
                    </span>
                    <div className="class-meta">
                      <strong>{slot.subjectName}</strong>
                      <span>
                        {formatTimeRange(slot.startTime, slot.endTime)} · {slot.roomLabel || 'TBA'}
                        {slot.allowedDepartments?.length > 0
                          ? ` · ${formatDepartmentList(slot.allowedDepartments)}`
                          : ''}
                        {' · '}{slot.batchLabel ? shortBatch(slot.batchLabel) : 'All'}
                      </span>
                    </div>
                    <button
                      type="button"
                      className="pill-btn secondary"
                      disabled={busy}
                      onClick={() => handleToggleSlot(slot)}
                    >
                      {slot.active ? 'Active' : 'Paused'}
                    </button>
                  </div>
                ))}
            </div>
          </div>
        ))
      )}
    </div>
  )
}
