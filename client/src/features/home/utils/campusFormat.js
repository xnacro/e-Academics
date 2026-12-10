export function formatTimeRange(start, end) {
  const short = (value) => (value ? String(value).slice(0, 5) : '--:--')
  return `${short(start)} - ${short(end)}`
}

export function shortBatch(batchLabel) {
  if (!batchLabel || batchLabel.length !== 9) return batchLabel || ''
  return `${batchLabel.slice(0, 4)}-${batchLabel.slice(7, 9)}`
}

const ATTENDANCE_STATUS_LABELS = {
  PRESENT: 'Present ✓',
  PENDING_VERIFICATION: 'Pending Verify',
  MANUAL_OVERRIDE: 'Approved',
  ABSENT: 'Absent',
}

export function formatAttendanceStatus(status) {
  return ATTENDANCE_STATUS_LABELS[status] || status || 'Pending'
}

export function attendanceStatusTone(status) {
  if (status === 'PRESENT' || status === 'MANUAL_OVERRIDE') return 'ok'
  if (status === 'PENDING_VERIFICATION') return 'warn'
  return 'danger'
}

export function formatClassMode(label) {
  if (!label) return 'Regular'
  const lower = String(label).toLowerCase()
  if (lower.includes('regular') || lower.includes('normal')) return 'Regular'
  if (lower.includes('extra')) return 'Extra Class'
  return label
}

export function formatSessionDateHeading(isoDate) {
  if (!isoDate) return 'Unknown Date'
  const parts = String(isoDate).split('-').map(Number)
  if (parts.length !== 3 || parts.some(Number.isNaN)) return String(isoDate)
  const [year, month, day] = parts
  const target = new Date(year, month - 1, day)
  const now = new Date()
  const today = new Date(now.getFullYear(), now.getMonth(), now.getDate())
  const diffDays = Math.round((today - target) / 86_400_000)
  const formatted = target.toLocaleDateString(undefined, {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  })
  if (diffDays === 0) return `Today · ${formatted}`
  if (diffDays === 1) return `Yesterday · ${formatted}`
  return formatted
}

