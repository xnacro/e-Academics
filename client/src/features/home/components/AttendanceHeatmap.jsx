import { useEffect, useMemo, useRef, useState } from 'react'
import { Icon } from '../../../components/Icon'
import {
  formatClassMode,
  formatSessionDateHeading,
  formatTimeRange,
} from '../utils/campusFormat'

const WEEKDAY_LABELS = [
  { row: 1, label: 'Mon' },
  { row: 3, label: 'Wed' },
  { row: 5, label: 'Fri' },
]

function parseIsoDate(iso) {
  if (!iso) return null
  const parts = String(iso).split('-').map(Number)
  if (parts.length !== 3 || parts.some(Number.isNaN)) return null
  return new Date(parts[0], parts[1] - 1, parts[2])
}

function toIsoDate(date) {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

function addDays(date, delta) {
  const next = new Date(date.getFullYear(), date.getMonth(), date.getDate() + delta)
  return next
}

function formatShortDate(date) {
  return date.toLocaleDateString(undefined, {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  })
}

function resolveCellTone(day) {
  if (!day) return 'none'
  if (day.dayState === 'PRESENT') {
    return (day.presentCount || 0) >= 2 ? 'present-strong' : 'present'
  }
  if (day.dayState === 'ABSENT') return 'absent'
  if (day.dayState === 'PARTIAL') return 'partial'
  if (day.dayState === 'LIVE') return 'live'
  return 'none'
}

function resolveStatusChip(state) {
  if (state === 'PRESENT') return { label: 'Present ✓', tone: 'ok' }
  if (state === 'MANUAL_OVERRIDE') return { label: 'Approved ✓', tone: 'ok' }
  if (state === 'PENDING_VERIFICATION') return { label: 'Pending Verify', tone: 'warn' }
  if (state === 'LIVE') return { label: 'Live Now', tone: 'live' }
  return { label: 'Absent', tone: 'danger' }
}

function buildDayTooltip(date, day) {
  const label = formatShortDate(date)
  if (!day || (day.totalClasses === 0 && day.liveCount === 0)) {
    return `${label} · No classes`
  }
  if (day.dayState === 'LIVE') {
    return `${label} · Live session open`
  }
  if (day.dayState === 'PRESENT') {
    return `${label} · Present (${day.presentCount}/${day.totalClasses})`
  }
  if (day.dayState === 'ABSENT') {
    return `${label} · Absent (0/${day.totalClasses})`
  }
  return `${label} · ${day.presentCount} present, ${day.absentCount} absent${
    day.pendingCount > 0 ? `, ${day.pendingCount} pending` : ''
  }`
}

export function AttendanceHeatmap({
  days = [],
  fromDate = '',
  toDate = '',
  showSubjectOnSession = true,
  emptyMessage = 'No conducted sessions in this range yet.',
}) {
  const scrollRef = useRef(null)

  const dayMap = useMemo(() => {
    const map = new Map()
    for (const day of days || []) {
      if (day?.date) {
        map.set(day.date, day)
      }
    }
    return map
  }, [days])

  const latestActiveDate = useMemo(() => {
    if (!Array.isArray(days) || days.length === 0) return null
    return days[days.length - 1].date
  }, [days])

  const [today] = useState(() => {
    const now = new Date()
    return new Date(now.getFullYear(), now.getMonth(), now.getDate())
  })
  const [selection, setSelection] = useState(null)
  const selectionScope = latestActiveDate || ''
  const selectedDate =
    selection && selection.scope === selectionScope ? selection.date : latestActiveDate

  const { weeks, monthLabels } = useMemo(() => {
    const parsedFrom = parseIsoDate(fromDate)
    const parsedTo = parseIsoDate(toDate)
    const earliestSession = days.length > 0 ? parseIsoDate(days[0].date) : null
    const latestSession = days.length > 0 ? parseIsoDate(days[days.length - 1].date) : null

    const rangeEnd = parsedTo || (latestSession && latestSession > today ? latestSession : today)
    let rangeStart = parsedFrom
    if (!rangeStart) {
      const minWindowStart = addDays(rangeEnd, -(14 * 7 - 1))
      if (earliestSession && earliestSession < minWindowStart) {
        const capStart = addDays(rangeEnd, -(30 * 7 - 1))
        rangeStart = earliestSession > capStart ? earliestSession : capStart
      } else {
        rangeStart = minWindowStart
      }
    }
    if (rangeStart > rangeEnd) {
      rangeStart = rangeEnd
    }

    const gridStart = addDays(rangeStart, -rangeStart.getDay())
    const gridEnd = addDays(rangeEnd, 6 - rangeEnd.getDay())

    const builtWeeks = []
    const builtMonths = []
    let cursor = new Date(gridStart)
    let lastMonthKey = ''
    let weekIdx = 0

    while (cursor <= gridEnd) {
      const weekCells = []
      let monthShownForWeek = null
      for (let dow = 0; dow < 7; dow++) {
        const cellDate = new Date(cursor)
        const iso = toIsoDate(cellDate)
        const inRange = cellDate >= rangeStart && cellDate <= rangeEnd
        const dayData = inRange ? dayMap.get(iso) || null : null
        const monthKey = `${cellDate.getFullYear()}-${cellDate.getMonth()}`
        if (inRange && (cellDate.getDate() === 1 || weekIdx === 0) && monthKey !== lastMonthKey) {
          monthShownForWeek = cellDate.toLocaleDateString(undefined, { month: 'short' })
          lastMonthKey = monthKey
        }
        weekCells.push({
          iso,
          date: cellDate,
          inRange,
          day: dayData,
          tone: inRange ? resolveCellTone(dayData) : 'out',
          tooltip: inRange ? buildDayTooltip(cellDate, dayData) : '',
        })
        cursor = addDays(cursor, 1)
      }
      if (monthShownForWeek) {
        builtMonths.push({ weekIdx, label: monthShownForWeek })
      }
      builtWeeks.push(weekCells)
      weekIdx++
    }

    return { weeks: builtWeeks, monthLabels: builtMonths }
  }, [days, dayMap, fromDate, toDate, today])

  useEffect(() => {
    const el = scrollRef.current
    if (el) {
      el.scrollLeft = el.scrollWidth
    }
  }, [weeks.length])

  const selectedDay = selectedDate ? dayMap.get(selectedDate) || null : null

  return (
    <div className="att-heatmap-wrap">
      {(!days || days.length === 0) && (
        <p className="campus-subtext att-heatmap-empty">{emptyMessage}</p>
      )}

      <div ref={scrollRef} className="att-heatmap-scroller">
        <div className="att-heatmap-matrix">
          <div className="att-heatmap-months" aria-hidden="true">
            <span className="att-heatmap-day-spacer" />
            <div
              className="att-heatmap-month-track"
              style={{ gridTemplateColumns: `repeat(${weeks.length}, 13px)` }}
            >
              {weeks.map((_, idx) => {
                const match = monthLabels.find((m) => m.weekIdx === idx)
                return (
                  <span key={idx} className="att-heatmap-month-label">
                    {match ? match.label : ''}
                  </span>
                )
              })}
            </div>
          </div>

          <div className="att-heatmap-body">
            <div className="att-heatmap-weekdays" aria-hidden="true">
              {Array.from({ length: 7 }).map((_, rowIdx) => {
                const item = WEEKDAY_LABELS.find((w) => w.row === rowIdx)
                return (
                  <span key={rowIdx} className="att-heatmap-weekday">
                    {item ? item.label : ''}
                  </span>
                )
              })}
            </div>

            <div className="att-heatmap-columns" role="grid" aria-label="Date-wise attendance grid">
              {weeks.map((week, wIdx) => (
                <div key={wIdx} className="att-heatmap-week" role="row">
                  {week.map((cell) => {
                    if (!cell.inRange) {
                      return <span key={cell.iso} className="att-dot is-out" aria-hidden="true" />
                    }
                    const isSelected = selectedDate === cell.iso
                    return (
                      <button
                        key={cell.iso}
                        type="button"
                        role="gridcell"
                        aria-label={cell.tooltip}
                        aria-pressed={isSelected}
                        title={cell.tooltip}
                        className={`att-dot is-${cell.tone} ${isSelected ? 'is-selected' : ''}`}
                        onClick={() => setSelection({ date: cell.iso, scope: selectionScope })}
                      />
                    )
                  })}
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>

      <div className="att-heatmap-legend">
        <span className="att-legend-item">
          <span className="att-dot-sample is-none" />
          No Class
        </span>
        <span className="att-legend-item">
          <span className="att-dot-sample is-present" />
          Present
        </span>
        <span className="att-legend-item">
          <span className="att-dot-sample is-present-strong" />
          2+ Classes
        </span>
        <span className="att-legend-item">
          <span className="att-dot-sample is-partial" />
          Partial / Pending
        </span>
        <span className="att-legend-item">
          <span className="att-dot-sample is-absent" />
          Absent
        </span>
      </div>

      {selectedDate && (
        <div key={selectedDate} className="att-day-inspector">
          <div className="att-day-inspector-head">
            <span className="att-day-inspector-date">
              <Icon name="calendar" />
              <strong>{formatSessionDateHeading(selectedDate)}</strong>
            </span>
            {selectedDay ? (
              <span
                className={`campus-pill ${
                  selectedDay.dayState === 'PRESENT'
                    ? 'ok'
                    : selectedDay.dayState === 'ABSENT'
                      ? 'danger'
                      : selectedDay.dayState === 'LIVE'
                        ? 'live'
                        : 'warn'
                }`}
              >
                {selectedDay.totalClasses > 0
                  ? `${selectedDay.presentCount}/${selectedDay.totalClasses} Present`
                  : 'Live Session'}
              </span>
            ) : (
              <span className="campus-pill neutral">No Class Conducted</span>
            )}
          </div>

          {selectedDay?.sessions?.length > 0 && (
            <div className="att-day-session-list">
              {selectedDay.sessions.map((s) => {
                const badge = resolveStatusChip(s.state)
                return (
                  <div key={s.sessionId} className="att-day-session-row">
                    <div className="att-day-session-meta">
                      <strong>
                        {showSubjectOnSession
                          ? `${s.subjectName}${s.subjectCode ? ` (${s.subjectCode})` : ''}`
                          : `${formatTimeRange(s.scheduledStart, s.scheduledEnd)} · ${formatClassMode(
                              s.sessionType === 'REGULAR' ? 'Regular Class' : 'Extra Class',
                            )}`}
                      </strong>
                      <span>
                        {showSubjectOnSession
                          ? `${formatTimeRange(s.scheduledStart, s.scheduledEnd)} · ${
                              s.sessionType === 'REGULAR' ? 'Regular' : 'Extra'
                            }`
                          : s.roomLabel || 'Room TBA'}
                        {s.topicCovered ? ` · ${s.topicCovered}` : ''}
                      </span>
                    </div>
                    <span className={`campus-pill ${badge.tone}`}>{badge.label}</span>
                  </div>
                )
              })}
            </div>
          )}
        </div>
      )}
    </div>
  )
}
