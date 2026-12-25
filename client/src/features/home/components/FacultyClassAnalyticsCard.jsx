import { useEffect, useMemo, useState } from 'react'
import { Icon } from '../../../components/Icon'
import { formatBranchShort } from '../../auth/data/campusOptions'
import {
  downloadClassAttendanceReportCsv,
  getClassAttendanceReport,
} from '../services/campusApi'
import {
  formatSessionDateHeading,
  formatTimeRange,
} from '../utils/campusFormat'
import { AttendanceHeatmap } from './AttendanceHeatmap'
import { AsyncProgressBar, ButtonSpinner, CardAsyncRibbon, SectionSkeleton } from './CampusLoader'
import { SubjectPicker } from './SubjectPicker'

function percentTone(pct) {
  if (pct >= 75) return 'ok'
  if (pct >= 60) return 'warn'
  return 'danger'
}

function buildReportCsvFilename(fc) {
  if (!fc) return 'class-attendance-report.csv'
  const slug = [fc.subjectCode, fc.subjectName]
    .filter(Boolean)
    .join('-')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-|-$/g, '')
    .slice(0, 48)
  return `${slug || `class-${fc.id}`}-attendance-report.csv`
}

function buildStudentHeatmapDays(marks) {
  const byDate = new Map()
  for (const m of marks || []) {
    if (!m?.sessionDate) continue
    if (!byDate.has(m.sessionDate)) {
      byDate.set(m.sessionDate, [])
    }
    byDate.get(m.sessionDate).push(m)
  }

  return [...byDate.entries()]
    .sort((a, b) => a[0].localeCompare(b[0]))
    .map(([date, dayMarks]) => {
      let presentCount = 0
      let pendingCount = 0
      let absentCount = 0
      let liveCount = 0
      for (const m of dayMarks) {
        if (m.state === 'PRESENT' || m.state === 'MANUAL_OVERRIDE') {
          presentCount++
        } else if (m.state === 'PENDING_VERIFICATION') {
          pendingCount++
        } else if (m.state === 'ABSENT') {
          absentCount++
        } else if (m.state === 'LIVE') {
          liveCount++
        }
      }
      const finalized = presentCount + pendingCount + absentCount
      let dayState = 'NONE'
      if (finalized === 0) {
        dayState = liveCount > 0 ? 'LIVE' : 'NONE'
      } else if (presentCount === finalized) {
        dayState = 'PRESENT'
      } else if (absentCount === finalized) {
        dayState = 'ABSENT'
      } else {
        dayState = 'PARTIAL'
      }
      return {
        date,
        dayState,
        totalClasses: finalized,
        presentCount,
        pendingCount,
        absentCount,
        liveCount,
        sessions: dayMarks,
      }
    })
}

function isCompleteValidDate(iso) {
  if (!iso) return true
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(String(iso))
  if (!match) return false
  const year = Number(match[1])
  return year >= 1970 && year <= 2100
}

function compareByRegistrationNumber(a, b) {
  const regA = (a.registrationNumber || '').trim()
  const regB = (b.registrationNumber || '').trim()
  if (!regA && regB) return 1
  if (regA && !regB) return -1
  if (regA && regB) {
    const cmp = regA.localeCompare(regB, undefined, { numeric: true, sensitivity: 'base' })
    if (cmp !== 0) return cmp
  }
  return (a.displayName || '').localeCompare(b.displayName || '', undefined, { sensitivity: 'base' })
}

function recentMicroDots(marks, limit = 10) {
  const finalized = (marks || []).filter((m) => m.state !== 'LIVE')
  return finalized.slice(-limit)
}

export function FacultyClassAnalyticsCard({ token, classes, sessions, onNotify }) {
  const orderedClasses = useMemo(
    () =>
      [...(classes || [])].sort(
        (a, b) => Number(b.active !== false) - Number(a.active !== false),
      ),
    [classes],
  )

  const [selectedClassId, setSelectedClassId] = useState('')
  const effectiveClassId =
    orderedClasses.some((c) => String(c.id) === String(selectedClassId))
      ? String(selectedClassId)
      : orderedClasses[0]
        ? String(orderedClasses[0].id)
        : ''

  const [fromDate, setFromDate] = useState('')
  const [toDate, setToDate] = useState('')
  const [debouncedRange, setDebouncedRange] = useState({ fromDate: '', toDate: '' })
  const [viewMode, setViewMode] = useState('students')
  const [query, setQuery] = useState('')
  const [thresholdFilter, setThresholdFilter] = useState('ALL')
  const [sortMode, setSortMode] = useState('REG')
  const [expandedStudentId, setExpandedStudentId] = useState(null)
  const [exporting, setExporting] = useState(false)
  const [actionError, setActionError] = useState('')

  useEffect(() => {
    if (!isCompleteValidDate(fromDate) || !isCompleteValidDate(toDate)) {
      return undefined
    }
    if (!fromDate && !toDate) {
      const timerId = setTimeout(() => {
        setDebouncedRange((prev) =>
          prev.fromDate === '' && prev.toDate === '' ? prev : { fromDate: '', toDate: '' },
        )
      }, 0)
      return () => clearTimeout(timerId)
    }
    const timerId = setTimeout(() => {
      setDebouncedRange({ fromDate, toDate })
    }, 280)
    return () => clearTimeout(timerId)
  }, [fromDate, toDate])

  const activeFromDate = debouncedRange.fromDate
  const activeToDate = debouncedRange.toDate
  const dateInvalid = Boolean(
    isCompleteValidDate(fromDate) &&
      isCompleteValidDate(toDate) &&
      fromDate &&
      toDate &&
      fromDate > toDate,
  )
  const syncKey = useMemo(
    () =>
      (sessions || [])
        .map((s) => `${s.id}:${s.status}:${s.presentCount || 0}:${s.absentCount || 0}`)
        .join('|'),
    [sessions],
  )
  const requestKey = `${effectiveClassId}|${activeFromDate}|${activeToDate}|${syncKey}`

  const [reportState, setReportState] = useState({
    loadedKey: '',
    errorKey: '',
    error: '',
    data: null,
  })

  useEffect(() => {
    if (!token || !effectiveClassId || dateInvalid) return undefined
    if (activeFromDate && activeToDate && activeFromDate > activeToDate) return undefined
    const controller = new AbortController()
    const params = {}
    if (activeFromDate) params.fromDate = activeFromDate
    if (activeToDate) params.toDate = activeToDate

    getClassAttendanceReport(token, effectiveClassId, params, { signal: controller.signal })
      .then((data) => {
        setReportState({ loadedKey: requestKey, errorKey: '', error: '', data })
      })
      .catch((err) => {
        if (err?.name === 'AbortError') return
        setReportState((prev) => ({
          ...prev,
          loadedKey: requestKey,
          errorKey: requestKey,
          error: err.message || 'Unable to load class attendance analytics.',
        }))
      })

    return () => {
      controller.abort()
    }
  }, [token, effectiveClassId, activeFromDate, activeToDate, dateInvalid, requestKey])

  const loading = Boolean(effectiveClassId && !dateInvalid && reportState.loadedKey !== requestKey)
  const activeReportError = reportState.errorKey === requestKey ? reportState.error : ''
  const report = reportState.data

  const filteredStudents = useMemo(() => {
    const list = report?.students || []
    const needle = query.trim().toLowerCase()
    const matching = list.filter((s) => {
      if (thresholdFilter === 'BELOW_75' && !s.belowThreshold) return false
      if (thresholdFilter === 'ABOVE_75' && s.belowThreshold) return false
      if (!needle) return true
      return (
        (s.displayName || '').toLowerCase().includes(needle) ||
        (s.registrationNumber || '').toLowerCase().includes(needle) ||
        (s.departmentName || '').toLowerCase().includes(needle) ||
        (s.departmentCode || '').toLowerCase().includes(needle)
      )
    })

    if (sortMode === 'LOW_PCT') {
      return [...matching].sort(
        (a, b) =>
          a.attendancePercentage - b.attendancePercentage || compareByRegistrationNumber(a, b),
      )
    }
    if (sortMode === 'HIGH_PCT') {
      return [...matching].sort(
        (a, b) =>
          b.attendancePercentage - a.attendancePercentage || compareByRegistrationNumber(a, b),
      )
    }
    return [...matching].sort(compareByRegistrationNumber)
  }, [report?.students, query, thresholdFilter, sortMode])

  const reversedDailySummaries = useMemo(
    () => [...(report?.dailySummaries || [])].reverse(),
    [report?.dailySummaries],
  )

  async function handleExportClassCsv() {
    if (!effectiveClassId || exporting || dateInvalid) return
    setExporting(true)
    setActionError('')
    try {
      const params = {}
      if (fromDate && isCompleteValidDate(fromDate)) params.fromDate = fromDate
      if (toDate && isCompleteValidDate(toDate)) params.toDate = toDate
      const filename = buildReportCsvFilename(report?.facultyClass)
      await downloadClassAttendanceReportCsv(token, effectiveClassId, params, filename)
      if (onNotify) onNotify('success', 'Class CSV report downloaded')
    } catch (err) {
      setActionError(err.message || 'Failed to export class attendance report.')
    } finally {
      setExporting(false)
    }
  }

  if (orderedClasses.length === 0) {
    return null
  }

  return (
    <div id="academic-analytics" className="bento-card campus-scroll-target">
      <CardAsyncRibbon active={exporting} label="Preparing CSV download..." />
      <div className="home-section-head">
        <div
          className="home-icon-heading"
          title="Class attendance percentage, date-wise dots & CSV export"
        >
          <span className="home-heading-icon" aria-hidden="true">
            <Icon name="barChart" />
          </span>
          <h3>Attendance Tracker</h3>
        </div>

        <button
          type="button"
          className="pill-btn primary compact"
          title="Export class attendance report CSV"
          disabled={!effectiveClassId || exporting || dateInvalid}
          onClick={handleExportClassCsv}
        >
          {exporting ? <ButtonSpinner size="sm" /> : <Icon name="download" />}
          {exporting ? 'Exporting...' : 'CSV'}
        </button>
      </div>

      <div className="analytics-controls-bar">
        <div className="analytics-subject-field">
          <span className="analytics-control-label">Subject</span>
          <SubjectPicker
            classes={orderedClasses}
            value={effectiveClassId}
            ariaLabel="Class attendance analytics subject"
            onChange={(nextId) => {
              setSelectedClassId(nextId)
              setExpandedStudentId(null)
              setActionError('')
            }}
          />
        </div>

        <div className="analytics-date-range">
          <label className="analytics-date-field">
            <span className="analytics-control-label">From</span>
            <input
              type="date"
              className="solo-input analytics-date-input"
              aria-label="Report from date"
              value={fromDate}
              onChange={(e) => setFromDate(e.target.value)}
            />
          </label>
          <label className="analytics-date-field">
            <span className="analytics-control-label">To</span>
            <input
              type="date"
              className="solo-input analytics-date-input"
              aria-label="Report to date"
              value={toDate}
              onChange={(e) => setToDate(e.target.value)}
            />
          </label>
          {(fromDate || toDate) && (
            <button
              type="button"
              className="pill-btn secondary compact"
              onClick={() => {
                setFromDate('')
                setToDate('')
              }}
            >
              Clear Dates
            </button>
          )}
        </div>
      </div>

      {dateInvalid && (
        <p className="campus-notice error" role="alert">
          From date cannot be after To date.
        </p>
      )}
      {(actionError || activeReportError) && !dateInvalid && (
        <p className="campus-notice error" role="alert">
          {actionError || activeReportError}
        </p>
      )}

      {loading && !report ? (
        <SectionSkeleton
          variant="analytics"
          label="Loading class attendance & registration register…"
        />
      ) : report ? (
        <div className={`analytics-body ${loading ? 'is-updating' : ''}`}>
          <AsyncProgressBar active={loading} label="Refreshing class report…" />
          <div className="analytics-kpi-grid">
            <div className="sheet-metric" title="Total closed classes (plus live sessions)">
              <strong>{report.totalClasses}</strong>
              <span>
                <Icon name="layers" />
                Classes{report.liveOpenClasses > 0 ? ` (+${report.liveOpenClasses})` : ''}
              </span>
            </div>
            <div className="sheet-metric" title="Eligible enrolled students">
              <strong>{report.eligibleStudentsCount}</strong>
              <span>
                <Icon name="users" />
                Students
              </span>
            </div>
            <div
              className={`sheet-metric tone-${report.totalClasses > 0 ? percentTone(report.averageAttendancePercentage) : ''}`}
              title="Overall attendance percentage"
            >
              <strong>{report.averageAttendancePercentage.toFixed(1)}%</strong>
              <span>
                <Icon name="check" />
                Present %
              </span>
            </div>
            <div
              className={`sheet-metric ${report.belowThresholdCount > 0 ? 'tone-warn' : 'tone-ok'}`}
              title="Students below 75% attendance"
            >
              <strong>{report.belowThresholdCount}</strong>
              <span>
                <Icon name="barChart" />
                &lt; 75%
              </span>
            </div>
          </div>

          <div className="analytics-toolbar-row">
            <div className="campus-chip-row" role="tablist" aria-label="Analytics view mode">
              <button
                type="button"
                role="tab"
                aria-selected={viewMode === 'students'}
                className={`campus-filter-chip ${viewMode === 'students' ? 'active' : ''}`}
                onClick={() => setViewMode('students')}
              >
                <Icon name="users" />
                Students ({report.students.length})
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={viewMode === 'daily'}
                className={`campus-filter-chip ${viewMode === 'daily' ? 'active' : ''}`}
                onClick={() => setViewMode('daily')}
              >
                <Icon name="calendar" />
                Daily ({report.dailySummaries.length})
              </button>
            </div>

            {viewMode === 'students' && (
              <div className="analytics-student-filters">
                <div className="analytics-search-box">
                  <Icon name="search" />
                  <input
                    type="text"
                    placeholder="Name, reg no, branch…"
                    value={query}
                    onChange={(e) => setQuery(e.target.value)}
                  />
                </div>

                <div className="campus-chip-row">
                  {[
                    { id: 'ALL', label: 'All' },
                    { id: 'BELOW_75', label: '< 75%' },
                    { id: 'ABOVE_75', label: '75%+' },
                  ].map((opt) => (
                    <button
                      key={opt.id}
                      type="button"
                      className={`campus-filter-chip ${thresholdFilter === opt.id ? 'active' : ''}`}
                      onClick={() => setThresholdFilter(opt.id)}
                    >
                      {opt.label}
                    </button>
                  ))}
                </div>

                <select
                  className="select-box analytics-sort-select"
                  aria-label="Sort students"
                  value={sortMode}
                  onChange={(e) => setSortMode(e.target.value)}
                >
                  <option value="REG">Reg No</option>
                  <option value="LOW_PCT">Lowest %</option>
                  <option value="HIGH_PCT">Highest %</option>
                </select>
              </div>
            )}
          </div>

          <div key={viewMode} className="analytics-tab-pane">
          {viewMode === 'students' ? (
            filteredStudents.length === 0 ? (
              <p className="campus-inline-empty" style={{ marginTop: 12 }}>
                <Icon name="users" />
                <span>
                  {report.students.length === 0
                    ? 'No eligible students yet'
                    : 'No matching students'}
                </span>
              </p>
            ) : (
              <div className="analytics-student-list">
                {filteredStudents.map((s) => {
                  const isExpanded = expandedStudentId === s.studentId
                  const tone = s.totalClasses > 0 ? percentTone(s.attendancePercentage) : 'neutral'
                  const recentDots = recentMicroDots(s.marks)
                  const branchLabel = formatBranchShort(s.departmentName || s.departmentCode)
                  return (
                    <div
                      key={s.studentId}
                      className={`analytics-student-card ${isExpanded ? 'is-expanded' : ''}`}
                    >
                      <button
                        type="button"
                        className="analytics-student-trigger"
                        aria-expanded={isExpanded}
                        onClick={() =>
                          setExpandedStudentId((prev) =>
                            prev === s.studentId ? null : s.studentId,
                          )
                        }
                      >
                        <div className="analytics-student-main">
                          <div className="analytics-student-head">
                            <strong>{s.displayName}</strong>
                            <span
                              className={`campus-mono analytics-reg-badge ${
                                !s.registrationNumber ? 'is-missing' : ''
                              }`}
                            >
                              {s.registrationNumber || 'Reg No Pending'}
                            </span>
                            {branchLabel && <span className="campus-tag">{branchLabel}</span>}
                            {s.belowThreshold && (
                              <span className="campus-pill danger" title="Below 75% attendance">
                                &lt; 75%
                              </span>
                            )}
                          </div>
                          <div className="analytics-student-sub">
                            <span
                              className="analytics-stat-pair"
                              title={`${s.attendedCount} present out of ${s.totalClasses} classes, ${s.absentCount} absent`}
                            >
                              <Icon name="check" />
                              <strong>{s.attendedCount}/{s.totalClasses}</strong>
                              <span className="analytics-stat-muted">· {s.absentCount} abs</span>
                              {s.pendingVerificationCount > 0 && (
                                <span className="analytics-stat-muted">· {s.pendingVerificationCount} pend</span>
                              )}
                            </span>
                            {recentDots.length > 0 && (
                              <span className="analytics-micro-strip" title="Recent class attendance">
                                {recentDots.map((m) => (
                                  <span
                                    key={m.sessionId}
                                    title={`${m.sessionDate}: ${m.state}`}
                                    className={`analytics-micro-dot is-${
                                      m.state === 'PRESENT' || m.state === 'MANUAL_OVERRIDE'
                                        ? 'ok'
                                        : m.state === 'PENDING_VERIFICATION'
                                          ? 'warn'
                                          : 'danger'
                                    }`}
                                  />
                                ))}
                              </span>
                            )}
                          </div>
                        </div>

                        <div className="analytics-student-right">
                          <span className={`campus-pill ${tone}`}>
                            {s.totalClasses > 0 ? `${Math.round(s.attendancePercentage)}%` : '0%'}
                          </span>
                          <span className={`analytics-chevron ${isExpanded ? 'is-open' : ''}`} aria-hidden="true">
                            <Icon name="chevron" />
                          </span>
                        </div>
                      </button>

                      <div className="analytics-progress-track" aria-hidden="true">
                        <span
                          className={`analytics-progress-fill tone-${tone}`}
                          style={{ width: `${Math.min(100, Math.round(s.attendancePercentage))}%` }}
                        />
                      </div>

                      {isExpanded && (
                        <div className="analytics-student-detail">
                          <AttendanceHeatmap
                            days={buildStudentHeatmapDays(s.marks)}
                            fromDate={activeFromDate}
                            toDate={activeToDate}
                            showSubjectOnSession={false}
                            emptyMessage="No conducted sessions for this student in the selected range."
                          />
                        </div>
                      )}
                    </div>
                  )
                })}
              </div>
            )
          ) : reversedDailySummaries.length === 0 ? (
            <p className="campus-inline-empty" style={{ marginTop: 12 }}>
              <Icon name="calendar" />
              <span>No closed sessions in range</span>
            </p>
          ) : (
            <div className="analytics-daily-list">
              {reversedDailySummaries.map((day) => {
                const tone = percentTone(day.presentPercentage)
                return (
                  <div key={day.date} className="analytics-daily-card">
                    <div className="analytics-daily-head">
                      <div className="analytics-daily-title">
                        <Icon name="calendar" />
                        <strong>{formatSessionDateHeading(day.date)}</strong>
                        <span className="campus-tag" title={`${day.totalClasses} class(es) on this day`}>
                          <Icon name="layers" />
                          {day.totalClasses}
                        </span>
                      </div>
                      <span className={`campus-pill ${tone}`} title="Day present percentage">
                        {day.presentPercentage.toFixed(1)}%
                      </span>
                    </div>

                    <div className="analytics-daily-stats">
                      <span className="analytics-stat-pair" title="Present / Eligible">
                        <Icon name="users" />
                        <strong>{day.totalStudentAttended}/{day.totalRosterSlots}</strong>
                      </span>
                      <span title="Total absent slots">
                        <strong>{day.totalAbsent}</strong> abs
                      </span>
                      {day.pendingVerificationCount > 0 && (
                        <span title="Pending faculty verification">
                          <strong>{day.pendingVerificationCount}</strong> pend
                        </span>
                      )}
                    </div>

                    <div className="analytics-progress-track" aria-hidden="true">
                      <span
                        className={`analytics-progress-fill tone-${tone}`}
                        style={{ width: `${Math.min(100, Math.round(day.presentPercentage))}%` }}
                      />
                    </div>

                    <div className="analytics-daily-sessions">
                      {day.sessions.map((sess) => (
                        <span key={sess.sessionId} className="analytics-daily-session-chip">
                          <Icon name="clock" />
                          {formatTimeRange(sess.scheduledStart, sess.scheduledEnd)} ·{' '}
                          {sess.sessionType === 'REGULAR' ? 'Reg' : 'Extra'} ·{' '}
                          <strong>
                            {sess.attendedCount}/{sess.totalStudents}
                          </strong>
                          {sess.topicCovered ? ` · ${sess.topicCovered}` : ''}
                        </span>
                      ))}
                    </div>
                  </div>
                )
              })}
            </div>
          )}
          </div>
        </div>
      ) : null}
    </div>
  )
}
