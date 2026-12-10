export const BRANCH_OPTIONS = [
  'Civil Engineering',
  'Electrical Engineering',
  'Mechanical Engineering',
  'Electronics and Communication Engineering',
  'Computer Science and Engineering (Internet of Things)',
  'Computer Science and Engineering (Data Science)',
  'Computer Science and Engineering (Artificial Intelligence and Machine Learning)',
  'Computer Science and Engineering',
  'Information Technology',
  'Chemical Engineering',
  'Other',
]

export const COLLEGE_OPTIONS = [
  'Government Engineering College, Jamui',
  'Muzaffarpur Institute of Technology, Muzaffarpur',
]

export const BATCH_SESSION_OPTIONS = [
  '2022-2026',
  '2023-2027',
  '2024-2028',
  '2025-2029',
  '2026-2030',
  '2027-2031',
].map((value) => ({
  value,
  label: `${value} (${value.slice(0, 4)}-${value.slice(7, 9)} Session)`,
}))

export function normalizeBatchSession(raw) {
  const trimmed = (raw || '').trim()
  if (!trimmed) return ''
  const shortMatch = /^(\d{4})\s*-\s*(\d{2})$/.exec(trimmed)
  if (shortMatch) {
    const startYear = Number(shortMatch[1])
    let endYear = Number(`${shortMatch[1].slice(0, 2)}${shortMatch[2]}`)
    if (endYear <= startYear) {
      endYear += 100
    }
    return `${shortMatch[1]}-${endYear}`
  }
  return trimmed.replace(/\s+/g, '')
}

const BRANCH_SHORT_MAP = {
  'Computer Science and Engineering (Artificial Intelligence and Machine Learning)': 'CSE (AI & ML)',
  'Computer Science and Engineering (Internet of Things)': 'CSE (IoT)',
  'Computer Science and Engineering (Data Science)': 'CSE (Data Science)',
  'Computer Science and Engineering': 'CSE',
  'Electronics and Communication Engineering': 'ECE',
  'Electrical Engineering': 'Electrical',
  'Mechanical Engineering': 'Mechanical',
  'Civil Engineering': 'Civil',
  'Information Technology': 'IT',
  'Chemical Engineering': 'Chemical',
}

const COLLEGE_SHORT_MAP = {
  'Government Engineering College Jamui': 'GEC Jamui',
  'Government Engineering College, Jamui': 'GEC Jamui',
  'Muzaffarpur Institute of Technology, Muzaffarpur': 'MIT Muzaffarpur',
  'MIT Muzaffarpur': 'MIT Muzaffarpur',
}

export function formatBranchShort(branch) {
  if (!branch) return ''
  return BRANCH_SHORT_MAP[branch] || branch
}

export function formatCollegeShort(collegeName) {
  if (!collegeName) return 'Digital Campus'
  return COLLEGE_SHORT_MAP[collegeName] || collegeName
}
