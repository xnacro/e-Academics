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

export const PROFILE_COVER_PRESETS = [
  {
    id: 'preset:blueprint',
    name: 'Blueprint',
    background:
      'linear-gradient(128deg, #dbeafe 0%, #fff7d6 52%, #e8f1ff 100%)',
  },
  {
    id: 'preset:cobalt',
    name: 'Cobalt',
    background:
      'linear-gradient(130deg, #0b3c7d 0%, #1870e0 55%, #5aa9ff 100%)',
  },
  {
    id: 'preset:gold',
    name: 'Sunlit Ink',
    background:
      'linear-gradient(125deg, #131823 0%, #2b354b 58%, #f3c637 140%)',
  },
  {
    id: 'preset:mint',
    name: 'Campus Quad',
    background:
      'linear-gradient(128deg, #d7f5e4 0%, #c6e6ff 55%, #f5f2dc 100%)',
  },
  {
    id: 'preset:midnight',
    name: 'Midnight',
    background:
      'linear-gradient(132deg, #0f172a 0%, #1e293b 50%, #3b4f73 100%)',
  },
]

export function resolveProfileCoverStyle(coverImageUrl) {
  if (!coverImageUrl) {
    return { backgroundImage: PROFILE_COVER_PRESETS[0].background }
  }
  const preset = PROFILE_COVER_PRESETS.find((item) => item.id === coverImageUrl)
  if (preset) {
    return { backgroundImage: preset.background }
  }
  if (coverImageUrl.startsWith('https://')) {
    return {
      backgroundImage: `linear-gradient(180deg, rgba(19, 24, 35, 0.14), rgba(19, 24, 35, 0.45)), url("${coverImageUrl.replace(/"/g, '%22')}")`,
      backgroundSize: 'cover',
      backgroundPosition: 'center',
    }
  }
  return { backgroundImage: PROFILE_COVER_PRESETS[0].background }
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
