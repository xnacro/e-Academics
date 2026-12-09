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
