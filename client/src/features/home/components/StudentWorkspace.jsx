import { useEffect, useMemo, useRef, useState } from 'react'
import { Icon } from '../../../components/Icon'
import { formatBranchShort } from '../../auth/data/campusOptions'
import {
  captureBrowserLocation,
  getStudentAttendanceCalendar,
  joinClassByCode,
  markAttendance,
} from '../services/campusApi'
import {
  attendanceStatusTone,
  formatAttendanceStatus,
  formatClassMode,
  formatSessionDateHeading,
  formatTimeRange,
  shortBatch,
} from '../utils/campusFormat'
import { AttendanceHeatmap } from './AttendanceHeatmap'
import { AsyncProgressBar, ButtonSpinner, CardAsyncRibbon, SectionSkeleton } from './CampusLoader'
import { RoleOnboardingCard } from './RoleOnboardingCard'
import { StudentEnrollmentCard } from './StudentEnrollmentCard'

const WEEKDAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY']
const SUBJECT_TONES = ['blue', 'purple', 'amber']
const LOCATION_RETRY_LIMIT = 3

function isLocationFailureError(err) {
  if (!err) return false
  if (err.locationCode === 'PERMISSION_DENIED') return false
  if (err.locationCode === 'GPS_UNAVAILABLE') return true
  return /location|outside campus attendance zone|gps/i.test(String(err.message || ''))
}

export function StudentLiveSessionsCard({
  token,
  userId,
  student,
  openSessions,
  history,
  onAttendanceMarked,
  onSyncBackground,
  onPatchWorkspace,
  onNotify,
}) {
  const [selectedSessionId, setSelectedSessionId] = useState(null)
  const [otp, setOtp] = useState('')
  const [busyId, setBusyId] = useState(null)
  const [markPhase, setMarkPhase] = useState('')
  const [feedback, setFeedback] = useState(null)
  const [gpsFailBySession, setGpsFailBySession] = useState({})

  if (!student) {
    return null
  }

  const markedBySession = new Map((history || []).map((rec) => [rec.sessionId, rec]))
  const branchShort = formatBranchShort(student.departmentName || student.departmentCode)
  const sessionShort = shortBatch(student.batchLabel)

  function clearGpsFailure(sessionId) {
    setGpsFailBySession((prev) => {
      if (!prev[sessionId]) return prev
      const next = { ...prev }
      delete next[sessionId]
      return next
    })
  }

  function showMarkSuccess(record) {
    const distanceSuffix = record.distanceFromCampusMeters != null
      ? ` (${Math.round(record.distanceFromCampusMeters)}m from campus)`
      : ''
    const statusText = !record.gpsVerified
      ? `Submitted for faculty review (location not verified).${distanceSuffix}`
      : record.status === 'PENDING_VERIFICATION'
        ? `Marked! Will auto-confirm once faculty approves.${distanceSuffix}`
        : `Attendance marked ${record.status}!${distanceSuffix}`
    setFeedback({ type: 'success', message: statusText })
    if (onNotify) {
      onNotify('success', !record.gpsVerified ? 'Submitted for manual review' : 'Attendance marked')
    }
  }

  function applyMarkedRecord(record) {
    if (onPatchWorkspace && record) {
      onPatchWorkspace((prev) => {
        const rest = (prev.studentData?.history || []).filter((r) => r.sessionId !== record.sessionId)
        return {
          ...prev,
          studentData: {
            ...prev.studentData,
            history: [record, ...rest],
          },
        }
      })
    }
    if (onSyncBackground) {
      void onSyncBackground()
    } else if (onAttendanceMarked) {
      void onAttendanceMarked()
    }
  }

  async function submitMark(event, sessionId) {
    if (event) event.preventDefault()
    if (busyId) return
    const trimmedOtp = otp.trim()
    if (!/^\d{6}$/.test(trimmedOtp)) {
      setFeedback({ type: 'error', message: 'Enter the 6-digit attendance OTP first.' })
      return
    }
    setBusyId(sessionId)
    setMarkPhase('gps')
    setFeedback(null)
    let capturedGps = null
    try {
      capturedGps = await captureBrowserLocation()
      setMarkPhase('otp')
      const record = await markAttendance(token, sessionId, {
        studentUserId: userId,
        otp: trimmedOtp,
        ...capturedGps,
      })
      clearGpsFailure(sessionId)
      showMarkSuccess(record)
      setOtp('')
      setSelectedSessionId(null)
      applyMarkedRecord(record)
    } catch (err) {
      if (err.message && /auto-closed|not open|already been recorded/i.test(err.message)) {
        clearGpsFailure(sessionId)
        setFeedback({ type: 'error', message: err.message })
        try {
          await onAttendanceMarked()
        } catch {
          // keep error feedback visible
        }
      } else if (isLocationFailureError(err)) {
        const nextCount = (gpsFailBySession[sessionId]?.count || 0) + 1
        setGpsFailBySession((prev) => ({
          ...prev,
          [sessionId]: {
            count: nextCount,
            lastReason: err.message || 'Location verification failed',
            lastGps: capturedGps,
          },
        }))
        const retryMsg = nextCount >= LOCATION_RETRY_LIMIT
          ? 'We cannot verify your location after 3 attempts. Confirm below if you want to submit for manual faculty review.'
          : `${err.message} (Location attempt ${nextCount} of ${LOCATION_RETRY_LIMIT})`
        setFeedback({ type: 'error', message: retryMsg })
      } else {
        setFeedback({ type: 'error', message: err.message })
      }
    } finally {
      setBusyId(null)
      setMarkPhase('')
    }
  }

  async function submitUnverifiedMark(sessionId) {
    if (busyId) return
    const trimmedOtp = otp.trim()
    if (!/^\d{6}$/.test(trimmedOtp)) {
      setFeedback({ type: 'error', message: 'Enter the 6-digit OTP first before marking for review.' })
      return
    }
    const failInfo = gpsFailBySession[sessionId]
    setBusyId(sessionId)
    setMarkPhase('review')
    setFeedback(null)
    try {
      const record = await markAttendance(token, sessionId, {
        studentUserId: userId,
        otp: trimmedOtp,
        ...(failInfo?.lastGps || {}),
        allowUnverifiedLocation: true,
        locationFailureReason: String(
          failInfo?.lastReason || 'Location failed after 3 attempts',
        ).slice(0, 190),
      })
      clearGpsFailure(sessionId)
      showMarkSuccess(record)
      setOtp('')
      setSelectedSessionId(null)
      applyMarkedRecord(record)
    } catch (err) {
      setFeedback({ type: 'error', message: err.message })
      if (err.message && /auto-closed|not open|already been recorded/i.test(err.message)) {
        clearGpsFailure(sessionId)
        try {
          await onAttendanceMarked()
        } catch {
          // keep error feedback visible
        }
      }
    } finally {
      setBusyId(null)
      setMarkPhase('')
    }
  }

  if (openSessions.length === 0 && !feedback) {
    const isPending = student.verificationStatus === 'PENDING'
    return (
      <div className="bento-card campus-live-card campus-live-idle">
        <div className="campus-live-idle-wrap">
          <span
            className={`home-tile-icon ${isPending ? 'tone-amber' : 'tone-blue'} campus-live-icon-box`}
            aria-hidden="true"
          >
            <Icon name="calendarCheck" />
          </span>

          <div className="campus-live-idle-body">
            <div className="campus-live-head-row">
              <h3>No live roll call</h3>
              <span className={`campus-pill ${isPending ? 'warn' : 'live'}`}>
                <Icon name={isPending ? 'shieldCheck' : 'sparkles'} />
                {isPending ? 'Provisional' : 'Radar On'}
              </span>
            </div>
            <p className="campus-live-desc">
              {isPending
                ? `${branchShort} · Provisional check-ins auto-save until verified.`
                : `${branchShort} · Live OTP prompts appear here automatically.`}
            </p>
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className="bento-card campus-live-card">
      <div className="home-section-head student-live-head">
        <div className="student-live-title-group">
          <div className="home-icon-heading">
            <span className="home-heading-icon" aria-hidden="true">
              <Icon name="shieldCheck" />
            </span>
            <h3>Live Attendance</h3>
          </div>
          <div className="campus-meta-pills" style={{ marginTop: 6 }}>
            <span className="campus-tag">{branchShort}</span>
            <span className="campus-meta-chip">
              <Icon name="calendar" />
              {sessionShort}
            </span>
          </div>
        </div>
        <span className={`campus-pill ${openSessions.length > 0 ? 'live' : ''}`}>
          {openSessions.length > 0 && <span className="live-dot-pulse" aria-hidden="true" />}
          {openSessions.length > 0 ? `${openSessions.length} Live` : 'Standby'}
        </span>
      </div>

      {student.verificationStatus === 'PENDING' && openSessions.length > 0 && !feedback && (
        <p className="campus-inline-note warn">
          <Icon name="shieldCheck" />
          <span>Provisional check-in · Auto-confirms after approval</span>
        </p>
      )}

      {feedback && (
        <p className={`campus-notice ${feedback.type === 'error' ? 'error' : 'success'}`} role="alert">
          {feedback.message}
        </p>
      )}

      {openSessions.length > 0 && (
        <div className="campus-stack">
          {openSessions.map((session) => {
            const existing = markedBySession.get(session.id)
            const singleSession = !existing && openSessions.length === 1
            const isOpen = selectedSessionId === session.id || singleSession
            const gpsFailInfo = gpsFailBySession[session.id]
            const showUnverifiedConfirm = !existing && isOpen && (gpsFailInfo?.count || 0) >= LOCATION_RETRY_LIMIT
            return (
              <div key={session.id} className="campus-session-box">
                <CardAsyncRibbon
                  active={busyId === session.id}
                  label={
                    markPhase === 'gps'
                      ? 'Checking GPS location...'
                      : markPhase === 'review'
                        ? 'Submitting for faculty review...'
                        : 'Verifying attendance OTP...'
                  }
                />
                <div className="campus-session-top">
                  <div className="campus-session-title-wrap">
                    <strong>{session.subjectName}</strong>
                  </div>
                  {existing ? (
                    <span className={`campus-pill ${attendanceStatusTone(existing.status)}`}>
                      <Icon name={existing.status === 'PRESENT' ? 'check' : 'shieldCheck'} />
                      {formatAttendanceStatus(existing.status)}
                    </span>
                  ) : singleSession ? (
                    <span className="campus-pill live">
                      <Icon name="lock" />
                      OTP
                    </span>
                  ) : (
                    <button
                      type="button"
                      className="pill-btn secondary compact"
                      onClick={() => {
                        setSelectedSessionId(isOpen ? null : session.id)
                        setOtp('')
                        setFeedback(null)
                      }}
                    >
                      <Icon name="lock" />
                      {isOpen ? 'Hide' : 'Enter OTP'}
                    </button>
                  )}
                </div>

                <div className="campus-meta-pills" style={{ marginTop: 0 }}>
                  <span className="campus-meta-chip">
                    <Icon name="user" />
                    {session.facultyDisplayName}
                  </span>
                  <span className="campus-meta-chip">
                    <Icon name="clock" />
                    {formatTimeRange(session.scheduledStart, session.scheduledEnd)}
                  </span>
                  <span className="campus-meta-chip">
                    <Icon name="mapPin" />
                    {session.roomLabel || 'TBA'}
                  </span>
                  <span className="campus-tag">{formatClassMode(session.classModeLabel)}</span>
                </div>

                {!existing && isOpen && (
                  <>
                    <form className="campus-otp-row" onSubmit={(e) => submitMark(e, session.id)}>
                      <input
                        className="solo-input campus-mono campus-otp-input"
                        type="text"
                        inputMode="numeric"
                        autoComplete="one-time-code"
                        pattern="[0-9]{6}"
                        maxLength={6}
                        required
                        placeholder="6-digit OTP"
                        value={otp}
                        onChange={(e) => setOtp(e.target.value.replace(/\D+/g, '').slice(0, 6))}
                      />
                      <button type="submit" className="pill-btn primary" disabled={busyId === session.id}>
                        {busyId === session.id ? <ButtonSpinner size="sm" /> : <Icon name="shieldCheck" />}
                        {busyId === session.id
                          ? (markPhase === 'gps' ? 'Checking GPS...' : 'Verifying OTP...')
                          : gpsFailInfo?.count > 0 && gpsFailInfo.count < LOCATION_RETRY_LIMIT
                            ? `Retry Check In (${gpsFailInfo.count}/${LOCATION_RETRY_LIMIT})`
                            : 'Verify & Check In'}
                      </button>
                    </form>

                    {showUnverifiedConfirm && (
                      <div className="campus-location-confirm" role="region" aria-label="Unverified location confirmation">
                        <div className="campus-location-confirm-head">
                          <Icon name="mapPin" />
                          <div>
                            <strong>We cannot verify your location. Do you really want to mark your attendance?</strong>
                            <p>
                              Location checks failed {gpsFailInfo.count} times. You can still submit your OTP for manual
                              faculty review, and it will be highlighted as Location not verified.
                            </p>
                          </div>
                        </div>
                        <div className="campus-location-confirm-actions">
                          <button
                            type="button"
                            className="pill-btn primary compact"
                            disabled={busyId === session.id}
                            onClick={() => submitUnverifiedMark(session.id)}
                          >
                            {busyId === session.id && markPhase === 'review' ? (
                              <ButtonSpinner size="sm" />
                            ) : (
                              <Icon name="shieldCheck" />
                            )}
                            {busyId === session.id && markPhase === 'review'
                              ? 'Submitting...'
                              : 'Yes, Mark for Review'}
                          </button>
                          <button
                            type="button"
                            className="pill-btn secondary compact"
                            disabled={busyId === session.id}
                            onClick={() => submitMark(null, session.id)}
                          >
                            {busyId === session.id && markPhase !== 'review' ? (
                              <ButtonSpinner size="sm" />
                            ) : (
                              <Icon name="refresh" />
                            )}
                            {busyId === session.id && markPhase !== 'review' ? 'Retrying...' : 'Retry GPS'}
                          </button>
                        </div>
                      </div>
                    )}
                  </>
                )}
              </div>
            )
          })}
        </div>
      )}
    </div>
  )
}

export function StudentAcademicPanel({
  token,
  userId,
  student,
  pendingFaculty,
  departments,
  semesters,
  classes,
  summary,
  history,
  overallPercent,
  presentTotal,
  absentTotal,
  onReload,
  onSyncBackground,
  onNotify,
}) {
  const [joinCode, setJoinCode] = useState('')
  const [joinBusy, setJoinBusy] = useState(false)
  const [joinMsg, setJoinMsg] = useState(null)
  const [historyFilter, setHistoryFilter] = useState('ALL')
  const [calendarSubjectId, setCalendarSubjectId] = useState('')
  const calendarCardRef = useRef(null)
  const historyRevision = useMemo(
    () => (history || []).map((r) => `${r.sessionId}:${r.status}`).join('|'),
    [history],
  )
  const calendarRequestKey = `${userId || ''}|${calendarSubjectId}|${historyRevision}`
  const [calendarState, setCalendarState] = useState({ loadedKey: '', error: '', data: null })

  useEffect(() => {
    if (!student || !userId || !token) return undefined
    let active = true
    getStudentAttendanceCalendar(
      token,
      userId,
      calendarSubjectId ? { facultyClassId: calendarSubjectId } : {},
    )
      .then((data) => {
        if (active) setCalendarState({ loadedKey: calendarRequestKey, error: '', data })
      })
      .catch((err) => {
        if (active) {
          setCalendarState((prev) => ({
            ...prev,
            loadedKey: calendarRequestKey,
            error: err.message || 'Unable to load attendance calendar.',
          }))
        }
      })
    return () => {
      active = false
    }
  }, [token, userId, student, calendarSubjectId, calendarRequestKey])

  const calendarLoading = Boolean(
    student && userId && token && calendarState.loadedKey !== calendarRequestKey,
  )

  const filteredHistory = useMemo(
    () =>
      (history || []).filter((rec) => {
        if (historyFilter === 'PRESENT') {
          return rec.status === 'PRESENT' || rec.status === 'MANUAL_OVERRIDE' || rec.status === 'PENDING_VERIFICATION'
        }
        if (historyFilter === 'ABSENT') {
          return rec.status === 'ABSENT'
        }
        return true
      }),
    [history, historyFilter],
  )

  const groupedHistory = useMemo(() => {
    const groups = new Map()
    for (const rec of filteredHistory) {
      const key = rec.sessionDate || 'Unknown Date'
      if (!groups.has(key)) groups.set(key, [])
      groups.get(key).push(rec)
    }
    return [...groups.entries()].sort((a, b) => b[0].localeCompare(a[0]))
  }, [filteredHistory])

  async function handleJoinClass(event) {
    event.preventDefault()
    if (joinBusy || !joinCode.trim()) return
    setJoinBusy(true)
    setJoinMsg(null)
    try {
      const enrolled = await joinClassByCode(token, userId, joinCode.trim().toUpperCase())
      setJoinMsg({ type: 'success', text: `Joined ${enrolled.subjectName} (${enrolled.facultyDisplayName}).` })
      if (onNotify) onNotify('success', `Joined ${enrolled.subjectName}`)
      setJoinCode('')
      if (onSyncBackground) void onSyncBackground()
      else await onReload()
    } catch (err) {
      setJoinMsg({ type: 'error', text: err.message })
    } finally {
      setJoinBusy(false)
    }
  }

  return (
    <div className="campus-stack">
      <div className="home-panel-grid">
        <div className="bento-card dark-card">
          <span className="bento-eyebrow">ATTENDANCE SUMMARY</span>
          <div className="bento-stat-big">{overallPercent}%</div>
          <p className="bento-muted-light bento-icon-summary">
            <span title="Attended classes">
              <Icon name="check" /> {presentTotal} present
            </span>
            <span title="Absent classes">· {absentTotal} absent</span>
            <span title="Enrolled subjects">
              · <Icon name="book" /> {summary.length}
            </span>
          </p>
        </div>

        {student ? (
          <StudentEnrollmentCard
            token={token}
            userId={userId}
            student={student}
            departments={departments}
            semesters={semesters}
            onSaved={onReload}
            onNotify={onNotify}
          />
        ) : (
          <RoleOnboardingCard
            key={`role-${pendingFaculty?.verificationStatus || 'new'}-${departments.length}-${semesters.length}`}
            token={token}
            userId={userId}
            pendingFaculty={pendingFaculty}
            departments={departments}
            semesters={semesters}
            onSaved={onReload}
            onNotify={onNotify}
          />
        )}
      </div>

      {student && (
        <>
          <div className="bento-card">
            <div className="home-section-head">
              <div className="home-icon-heading" title="Recorded attendance across subjects">
                <span className="home-heading-icon" aria-hidden="true">
                  <Icon name="barChart" />
                </span>
                <h3>Subject Attendance</h3>
                <span className="home-count-pill">{summary.length}</span>
              </div>
            </div>

            {summary.length === 0 ? (
              <p className="campus-inline-empty">
                <Icon name="book" />
                <span>No attendance recorded yet</span>
              </p>
            ) : (
              <div className="course-progress-list">
                {summary.map((course, idx) => {
                  const idStr = String(course.facultyClassId)
                  const isActiveFilter = calendarSubjectId === idStr
                  const attendedCount = course.presentCount + course.manualOverrideCount
                  return (
                    <button
                      key={course.facultyClassId}
                      type="button"
                      className={`course-progress-row is-interactive ${isActiveFilter ? 'is-active' : ''}`}
                      onClick={() => {
                        setCalendarSubjectId((prev) => (prev === idStr ? '' : idStr))
                        calendarCardRef.current?.scrollIntoView({ behavior: 'smooth', block: 'nearest' })
                      }}
                    >
                      <div className="course-progress-meta">
                        <strong>{course.subjectName}</strong>
                        <span className="analytics-stat-pair">
                          {course.subjectCode ? (
                            <span className="subject-picker-kicker-code campus-mono">{course.subjectCode}</span>
                          ) : (
                            <span>{course.subjectType === 'LAB' ? 'Lab' : 'Theory'}</span>
                          )}
                          <Icon name="check" />
                          <span>
                            {attendedCount}/{course.totalSessionsRecorded}
                          </span>
                          {course.pendingVerificationCount > 0 && (
                            <span className="analytics-stat-muted">· {course.pendingVerificationCount} pend</span>
                          )}
                        </span>
                      </div>
                      <div className="course-bar-wrap">
                        <div className="course-bar">
                          <span
                            className={`course-fill tone-${SUBJECT_TONES[idx % SUBJECT_TONES.length]}`}
                            style={{ width: `${Math.min(100, Math.round(course.attendancePercentage))}%` }}
                          />
                        </div>
                        <strong>{Math.round(course.attendancePercentage)}%</strong>
                      </div>
                    </button>
                  )
                })}
              </div>
            )}
          </div>

          <div ref={calendarCardRef} className="bento-card campus-scroll-target">
            <div className="home-section-head">
              <div
                className="home-icon-heading"
                title="Green = Present · Amber = Partial / Pending · Red = Absent"
              >
                <span className="home-heading-icon" aria-hidden="true">
                  <Icon name="calendar" />
                </span>
                <h3>Attendance Calendar</h3>
              </div>
              {calendarState.data && (
                <span
                  className={`campus-pill ${
                    calendarState.data.totalClasses === 0
                      ? 'neutral'
                      : calendarState.data.attendancePercentage >= 75
                        ? 'ok'
                        : calendarState.data.attendancePercentage >= 60
                          ? 'warn'
                          : 'danger'
                  }`}
                >
                  {calendarState.data.attendedCount}/{calendarState.data.totalClasses} ·{' '}
                  {Math.round(calendarState.data.attendancePercentage)}%
                </span>
              )}
            </div>

            {(calendarState.data?.subjects?.length > 0 || summary.length > 0) && (
              <div className="campus-chip-row" style={{ marginBottom: 12 }}>
                <button
                  type="button"
                  className={`campus-filter-chip ${calendarSubjectId === '' ? 'active' : ''}`}
                  onClick={() => setCalendarSubjectId('')}
                >
                  All
                </button>
                {(calendarState.data?.subjects || summary).map((subj) => {
                  const idStr = String(subj.facultyClassId)
                  return (
                    <button
                      key={idStr}
                      type="button"
                      className={`campus-filter-chip ${calendarSubjectId === idStr ? 'active' : ''}`}
                      onClick={() => setCalendarSubjectId(idStr)}
                    >
                      {subj.subjectName}
                      {subj.subjectCode ? ` (${subj.subjectCode})` : ''}
                    </button>
                  )
                })}
              </div>
            )}

            {calendarState.error && (
              <p className="campus-notice error" role="alert">{calendarState.error}</p>
            )}

            {calendarLoading && !calendarState.data ? (
              <SectionSkeleton
                variant="calendar"
                label="Loading your date-wise attendance calendar…"
              />
            ) : (
              <div className={`analytics-body ${calendarLoading ? 'is-updating' : ''}`}>
                <AsyncProgressBar active={calendarLoading} label="Updating calendar…" />
                <AttendanceHeatmap
                  days={calendarState.data?.days || []}
                  showSubjectOnSession={!calendarSubjectId}
                  emptyMessage="No attendance sessions recorded for this selection yet."
                />
              </div>
            )}
          </div>

          <div className="home-panel-grid">
            <div id="academic-subjects" className="bento-card campus-scroll-target">
              <CardAsyncRibbon active={joinBusy} label="Enrolling in subject..." />
              <div className="home-section-head">
                <div className="home-icon-heading" title="Join a subject using its class invite code">
                  <span className="home-heading-icon" aria-hidden="true">
                    <Icon name="link" />
                  </span>
                  <h3>Join Subject</h3>
                  <span className="home-count-pill">{classes.length}</span>
                </div>
              </div>
              <form className="campus-otp-row" onSubmit={handleJoinClass}>
                <input
                  className="solo-input campus-mono"
                  type="text"
                  maxLength={20}
                  required
                  placeholder="Code (e.g. CL-AB12)"
                  value={joinCode}
                  onChange={(e) => setJoinCode(e.target.value.toUpperCase())}
                />
                <button type="submit" className="pill-btn primary" disabled={joinBusy}>
                  {joinBusy ? <ButtonSpinner size="sm" /> : <Icon name="check" />}
                  {joinBusy ? 'Joining...' : 'Join'}
                </button>
              </form>
              {joinMsg && (
                <p className={`campus-notice ${joinMsg.type === 'error' ? 'error' : 'success'}`} style={{ marginTop: 10 }}>
                  {joinMsg.text}
                </p>
              )}
              <div className="campus-chip-list" style={{ marginTop: 12 }}>
                {classes.length === 0 ? (
                  <span className="campus-inline-empty">
                    <Icon name="book" />
                    <span>No subjects available</span>
                  </span>
                ) : (
                  classes.map((c) => {
                    const isLab = c.subjectType === 'LAB'
                    return (
                      <div key={c.id} className="campus-mini-card">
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
                                <span className="subject-picker-kicker-code campus-mono">{c.subjectCode}</span>
                              )}
                              {c.subjectCode && <span className="subject-picker-kicker-sep" aria-hidden="true">·</span>}
                              <span className={`subject-picker-kicker-type ${isLab ? 'is-lab' : ''}`}>
                                {isLab ? 'Lab' : 'Theory'}
                              </span>
                            </div>
                            <strong className="campus-mini-title">{c.subjectName}</strong>
                          </div>
                        </div>
                        <div className="campus-meta-pills">
                          {c.facultyDisplayName && (
                            <span className="campus-meta-chip" title="Faculty">
                              <Icon name="users" />
                              {c.facultyDisplayName}
                            </span>
                          )}
                          {c.joinCode && (
                            <span className="campus-meta-chip campus-mono" title="Join Code">
                              <Icon name="link" />
                              {c.joinCode}
                            </span>
                          )}
                        </div>
                      </div>
                    )
                  })
                )}
              </div>
            </div>

            <div id="academic-reports" className="bento-card campus-live-card campus-scroll-target">
              <div className="home-section-head">
                <div className="home-icon-heading" title="Date-wise attendance records">
                  <span className="home-heading-icon" aria-hidden="true">
                    <Icon name="fileText" />
                  </span>
                  <h3>History</h3>
                  <span className="home-count-pill">{filteredHistory.length}</span>
                </div>
                <div className="campus-chip-row">
                  {[
                    { id: 'ALL', label: 'All' },
                    { id: 'PRESENT', label: 'Present' },
                    { id: 'ABSENT', label: 'Absent' },
                  ].map((opt) => (
                    <button
                      key={opt.id}
                      type="button"
                      className={`campus-filter-chip ${historyFilter === opt.id ? 'active' : ''}`}
                      onClick={() => setHistoryFilter(opt.id)}
                    >
                      {opt.label}
                    </button>
                  ))}
                </div>
              </div>
              {groupedHistory.length === 0 ? (
                <p className="campus-inline-empty">
                  <Icon name="fileText" />
                  <span>
                    {history.length === 0 ? 'No attendance records yet' : `No ${historyFilter.toLowerCase()} records`}
                  </span>
                </p>
              ) : (
                <div className="report-date-groups">
                  {groupedHistory.map(([dateKey, dayRecords]) => {
                    const dayPresent = dayRecords.filter((r) => r.status !== 'ABSENT').length
                    return (
                      <div key={dateKey} className="report-date-group">
                        <div className="report-date-head">
                          <span className="report-date-label">
                            <Icon name="calendar" />
                            <strong>{formatSessionDateHeading(dateKey)}</strong>
                          </span>
                          <span className={`campus-pill ${dayPresent === dayRecords.length ? 'ok' : ''}`}>
                            {dayPresent}/{dayRecords.length} present
                          </span>
                        </div>
                        <div className="campus-history-list">
                          {dayRecords.map((rec) => (
                            <div key={rec.id} className="campus-history-row">
                              <div>
                                <strong>{rec.subjectName}</strong>
                                <div className="campus-meta-pills">
                                  <span className="campus-meta-chip">
                                    <Icon name="clock" />
                                    {formatTimeRange(rec.scheduledStart, rec.scheduledEnd)}
                                  </span>
                                  <span className="campus-tag">{formatClassMode(rec.classModeLabel)}</span>
                                </div>
                              </div>
                              <span className={`campus-pill ${attendanceStatusTone(rec.status)}`}>
                                {formatAttendanceStatus(rec.status)}
                              </span>
                            </div>
                          ))}
                        </div>
                      </div>
                    )
                  })}
                </div>
              )}
            </div>
          </div>
        </>
      )}
    </div>
  )
}

export function StudentCalendarPanel({ student, pendingFaculty, timetable }) {
  const [todayName] = useState(() => WEEKDAYS[(new Date().getDay() + 6) % 7])

  if (!student) {
    const rejected = pendingFaculty?.verificationStatus === 'REJECTED'
    return (
      <div className="bento-card">
        <h3>Weekly Timetable</h3>
        <p className="campus-subtext">
          {pendingFaculty
            ? rejected
              ? 'Your faculty request was rejected. Update your request or switch to Student in Home or Academic.'
              : 'Your faculty verification request is pending Campus Admin approval. Faculty timetable unlocks once approved.'
            : 'Complete your role setup under Home or Academic first to view your branch timetable.'}
        </p>
      </div>
    )
  }

  return (
    <div className="campus-stack">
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
              {day === todayName && <span className="campus-pill live">Today</span>}
            </div>
            <div className="home-classes-list">
              {timetable
                .filter((slot) => slot.dayOfWeek === day)
                .map((slot) => (
                  <div key={slot.id} className="home-class-row">
                    <span className={`class-track-dot ${day === todayName ? 'ongoing' : 'next'}`} aria-hidden="true" />
                    <span className="class-icon-box tone-blue" aria-hidden="true">
                      <Icon name="book" />
                    </span>
                    <div className="class-meta">
                      <strong>{slot.subjectName}</strong>
                      <span>
                        {formatTimeRange(slot.startTime, slot.endTime)} · {slot.roomLabel || 'TBA'} · {slot.facultyDisplayName}
                      </span>
                    </div>
                    <span className="class-badge next">{slot.subjectCode || slot.batchLabel || 'Class'}</span>
                  </div>
                ))}
            </div>
          </div>
        ))
      )}
    </div>
  )
}
