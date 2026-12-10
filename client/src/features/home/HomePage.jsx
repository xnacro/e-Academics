import { useCallback, useEffect, useMemo, useState } from 'react'
import campusArt from '../../assets/campus.png'
import { Icon } from '../../components/Icon'
import { AvatarPreview } from '../auth/components/AvatarPreview'
import { formatBranchShort, formatCollegeShort } from '../auth/data/campusOptions'
import {
  FacultyAcademicPanel,
  FacultyCalendarPanel,
  FacultyLivePanel,
} from './components/FacultyWorkspace'
import { RoleOnboardingCard } from './components/RoleOnboardingCard'
import {
  StudentAcademicPanel,
  StudentCalendarPanel,
  StudentLiveSessionsCard,
} from './components/StudentWorkspace'
import { ProfileTab } from './ProfileTab'
import {
  getCampusContext,
  getStudentHistory,
  getStudentOpenSessions,
  getStudentSummary,
  getStudentTimetable,
  getStudentVisibleClasses,
  listDepartments,
  listDepartmentStudents,
  listFacultyClasses,
  listFacultySessions,
  listFacultyTimetable,
  listSemesters,
} from './services/campusApi'
import './home.css'

const FEATURE_TILES = [
  { id: 'attendance', label: 'Attendance', icon: 'calendarCheck', tab: 'academic', tone: 'blue' },
  { id: 'courses', label: 'Subjects', icon: 'book', tab: 'academic', tone: 'amber' },
  { id: 'academic', label: 'Academic', icon: 'barChart', tab: 'academic', tone: 'mint' },
  { id: 'timetable', label: 'Timetable', icon: 'clipboard', tab: 'calendar', tone: 'purple' },
  { id: 'more', label: 'Profile', icon: 'grid', tab: 'profile', tone: 'pink' },
]

const QUICK_ACTIONS = [
  { id: 'subjects', label: 'Subjects & Join', icon: 'book', tone: 'blue', tab: 'academic' },
  { id: 'timetable', label: 'Timetable', icon: 'calendar', tone: 'green', tab: 'calendar' },
  { id: 'history', label: 'Attendance Log', icon: 'layers', tone: 'amber', tab: 'academic' },
  { id: 'community', label: 'Campus Card', icon: 'bell', tone: 'purple', tab: 'community' },
]

const NAV_ITEMS = [
  { id: 'home', label: 'Home', icon: 'home', dot: 'blue' },
  { id: 'academic', label: 'Academic', icon: 'cap', dot: 'amber' },
  { id: 'calendar', label: 'Calendar', icon: 'calendar', dot: 'mint' },
  { id: 'community', label: 'Community', icon: 'users', dot: 'purple' },
  { id: 'profile', label: 'Profile', icon: 'user', dot: 'pink' },
]

const WEEKDAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY']
const RING_RADIUS = 30
const RING_CIRCUMFERENCE = 2 * Math.PI * RING_RADIUS

function getGreetingByHour() {
  const hour = new Date().getHours()
  if (hour < 12) return 'Good Morning,'
  if (hour < 17) return 'Good Afternoon,'
  return 'Good Evening,'
}

function getFirstName(profile) {
  const raw = (profile?.displayName || profile?.username || 'Student').trim()
  return raw.split(/\s+/)[0] || 'Student'
}

function shortTimeRange(start, end) {
  const fmt = (v) => (v ? String(v).slice(0, 5) : '--:--')
  return `${fmt(start)} - ${fmt(end)}`
}

async function fetchCampusWorkspace(token) {
  const ctx = await getCampusContext(token)
  const userId = ctx.profile?.userId

  if (ctx.faculty && ctx.faculty.verificationStatus === 'VERIFIED') {
    const [departments, semesters, classes, sessions, timetable, departmentStudents] = await Promise.all([
      listDepartments(token, true),
      listSemesters(token, true),
      listFacultyClasses(token, ctx.faculty.id, true),
      listFacultySessions(token, ctx.faculty.id),
      listFacultyTimetable(token, ctx.faculty.id, false),
      listDepartmentStudents(token, { departmentId: ctx.faculty.departmentId, activeOnly: true }),
    ])
    return {
      context: ctx,
      departments,
      semesters,
      studentData: { openSessions: [], classes: [], timetable: [], history: [], summary: [] },
      facultyData: { classes, sessions, timetable, departmentStudents },
    }
  }

  if (ctx.student && userId) {
    const needsCatalog = ctx.student.verificationStatus !== 'VERIFIED'
    const [openSessions, classes, timetable, history, summary, departments, semesters] = await Promise.all([
      getStudentOpenSessions(token, userId),
      getStudentVisibleClasses(token, userId),
      getStudentTimetable(token, userId),
      getStudentHistory(token, userId),
      getStudentSummary(token, userId),
      needsCatalog ? listDepartments(token, true) : Promise.resolve([]),
      needsCatalog ? listSemesters(token, true) : Promise.resolve([]),
    ])
    return {
      context: ctx,
      departments,
      semesters,
      studentData: { openSessions, classes, timetable, history, summary },
      facultyData: { classes: [], sessions: [], timetable: [], departmentStudents: [] },
    }
  }

  const [departments, semesters] = await Promise.all([
    listDepartments(token, true),
    listSemesters(token, true),
  ])
  return {
    context: ctx,
    departments,
    semesters,
    studentData: { openSessions: [], classes: [], timetable: [], history: [], summary: [] },
    facultyData: { classes: [], sessions: [], timetable: [], departmentStudents: [] },
  }
}

export function HomePage({ token, profile: initialProfile, onProfileUpdated, onSignOut }) {
  const [navState, setNavState] = useState({ history: ['home'], index: 0 })
  const [alertsOpen, setAlertsOpen] = useState(false)
  const [replayKey, setReplayKey] = useState(0)
  const [workspace, setWorkspace] = useState({
    loading: true,
    error: '',
    context: { profile: initialProfile, faculty: null, student: null },
    departments: [],
    semesters: [],
    studentData: { openSessions: [], classes: [], timetable: [], history: [], summary: [] },
    facultyData: { classes: [], sessions: [], timetable: [], departmentStudents: [] },
  })

  const reloadWorkspace = useCallback(async () => {
    try {
      const data = await fetchCampusWorkspace(token)
      setWorkspace({ loading: false, error: '', ...data })
      if (data.context?.profile && onProfileUpdated) {
        onProfileUpdated({ ...data.context.profile, avatarTone: initialProfile?.avatarTone ?? 0 })
      }
    } catch (err) {
      setWorkspace((prev) => ({
        ...prev,
        loading: false,
        error: err.message || 'Unable to sync campus data.',
      }))
    }
  }, [token, onProfileUpdated, initialProfile?.avatarTone])

  useEffect(() => {
    let active = true
    fetchCampusWorkspace(token)
      .then((data) => {
        if (!active) return
        setWorkspace({ loading: false, error: '', ...data })
      })
      .catch((err) => {
        if (!active) return
        setWorkspace((prev) => ({
          ...prev,
          loading: false,
          error: err.message || 'Unable to load campus data.',
        }))
      })
    return () => {
      active = false
    }
  }, [token, replayKey])

  const profile = workspace.context?.profile || initialProfile
  const rawFaculty = workspace.context?.faculty || null
  const faculty = rawFaculty && rawFaculty.verificationStatus === 'VERIFIED' ? rawFaculty : null
  const pendingFaculty = rawFaculty && rawFaculty.verificationStatus !== 'VERIFIED' ? rawFaculty : null
  const student = workspace.context?.student || null

  const tab = navState.history[navState.index]
  const canGoBack = navState.index > 0
  const canGoForward = navState.index < navState.history.length - 1

  const greeting = useMemo(() => getGreetingByHour(), [])
  const firstName = useMemo(() => getFirstName(profile), [profile])
  const collegeShort = useMemo(
    () => formatCollegeShort(profile?.collegeName) || 'Campus',
    [profile?.collegeName],
  )
  const branchShort = useMemo(
    () =>
      faculty?.departmentName ||
      student?.departmentName ||
      formatBranchShort(profile?.branch) ||
      'B.Tech Campus',
    [faculty?.departmentName, student?.departmentName, profile?.branch],
  )

  const summaryStats = useMemo(() => {
    const items = workspace.studentData.summary || []
    let present = 0
    let absent = 0
    let recorded = 0
    for (const item of items) {
      present += Number(item.presentCount || 0) + Number(item.manualOverrideCount || 0)
      absent += Number(item.absentCount || 0)
      recorded += Number(item.totalSessionsRecorded || 0)
    }
    const percent = recorded > 0 ? Math.round((present * 100) / recorded) : 0
    return { present, absent, recorded, percent }
  }, [workspace.studentData.summary])

  const facultyStats = useMemo(() => {
    const sessions = workspace.facultyData.sessions || []
    const openCount = sessions.filter((s) => s.status === 'OPEN').length
    const pendingStudents = (workspace.facultyData.departmentStudents || []).filter(
      (s) => s.verificationStatus === 'PENDING',
    ).length
    const subjectCount = (workspace.facultyData.classes || []).length
    return {
      sessionCount: sessions.length,
      openCount,
      pendingStudents,
      subjectCount,
    }
  }, [workspace.facultyData])

  const todayClasses = useMemo(() => {
    const todayName = WEEKDAYS[(new Date().getDay() + 6) % 7]
    if (faculty) {
      const liveRows = (workspace.facultyData.sessions || [])
        .filter((s) => s.status === 'OPEN')
        .map((s) => ({
          id: `open-${s.id}`,
          title: s.subjectName,
          time: shortTimeRange(s.scheduledStart, s.scheduledEnd),
          room: s.roomLabel || 'Room TBA',
          status: 'Live OTP',
          statusType: 'ongoing',
          tone: 'blue',
          icon: 'calendarCheck',
        }))
      const slotRows = (workspace.facultyData.timetable || [])
        .filter((slot) => slot.active && slot.dayOfWeek === todayName)
        .map((slot) => ({
          id: `slot-${slot.id}`,
          title: slot.subjectName,
          time: shortTimeRange(slot.startTime, slot.endTime),
          room: slot.roomLabel || 'Room TBA',
          status: 'Scheduled',
          statusType: 'next',
          tone: 'purple',
          icon: 'book',
        }))
      return [...liveRows, ...slotRows].slice(0, 5)
    }

    const liveRows = (workspace.studentData.openSessions || []).map((s) => ({
      id: `open-${s.id}`,
      title: s.subjectName,
      time: shortTimeRange(s.scheduledStart, s.scheduledEnd),
      room: s.roomLabel || 'Classroom',
      status: 'Ongoing',
      statusType: 'ongoing',
      tone: 'blue',
      icon: 'calendarCheck',
    }))
    const slotRows = (workspace.studentData.timetable || [])
      .filter((slot) => slot.dayOfWeek === todayName)
      .map((slot) => ({
        id: `slot-${slot.id}`,
        title: slot.subjectName,
        time: shortTimeRange(slot.startTime, slot.endTime),
        room: slot.roomLabel || 'Room TBA',
        status: 'Routine',
        statusType: 'next',
        tone: 'purple',
        icon: 'book',
      }))
    return [...liveRows, ...slotRows].slice(0, 5)
  }, [faculty, workspace.facultyData, workspace.studentData])

  const ringPercent = faculty
    ? facultyStats.subjectCount > 0
      ? 100
      : 0
    : summaryStats.percent
  const ringOffset = RING_CIRCUMFERENCE * (1 - ringPercent / 100)

  const subtitle =
    profile?.headline ||
    (faculty
      ? `Faculty · ${faculty.departmentCode} · @${profile?.username || 'faculty'}`
      : student
        ? `${student.departmentCode} · ${student.rollNumber}${student.registrationNumber ? ` · Reg ${student.registrationNumber}` : ''} · ${student.batchLabel}`
        : profile?.username
          ? `${branchShort} • @${profile.username}`
          : branchShort)

  function openTab(nextTab) {
    setAlertsOpen(false)
    if (nextTab === tab) return
    setNavState((prev) => {
      const sliced = prev.history.slice(0, prev.index + 1)
      return { history: [...sliced, nextTab], index: sliced.length }
    })
  }

  function stepHistory(delta) {
    setAlertsOpen(false)
    setNavState((prev) => {
      const nextIndex = prev.index + delta
      if (nextIndex < 0 || nextIndex >= prev.history.length) return prev
      return { ...prev, index: nextIndex }
    })
  }

  function triggerReplay() {
    setAlertsOpen(false)
    setReplayKey((k) => k + 1)
  }

  const alertCount =
    (faculty ? facultyStats.pendingStudents + facultyStats.openCount : workspace.studentData.openSessions.length) +
    (pendingFaculty ? 1 : 0) +
    (!profile?.emailVerified ? 1 : 0)

  return (
    <div className="home-stage">
      <div className="home-window">
        <header className="home-window-bar">
          <div className="home-window-left">
            <div className="home-traffic-lights" aria-hidden="true">
              <span className="home-dot red" />
              <span className="home-dot yellow" />
              <span className="home-dot green" />
            </div>
            <div className="home-nav-arrows">
              <button
                type="button"
                className="home-nav-arrow"
                onClick={() => stepHistory(-1)}
                disabled={!canGoBack}
                aria-label="Previous tab"
                title="Back"
              >
                <Icon name="chevronLeft" />
              </button>
              <button
                type="button"
                className="home-nav-arrow"
                onClick={() => stepHistory(1)}
                disabled={!canGoForward}
                aria-label="Next tab"
                title="Forward"
              >
                <Icon name="chevronRight" />
              </button>
            </div>
          </div>

          <div className="home-url-bar" aria-label={`e-academics.in/${tab}`}>
            <span className="home-url-icon" aria-hidden="true">
              <Icon name="search" />
            </span>
            <span className="home-url-text" key={`${tab}-${replayKey}`}>
              e-academics.in/<span className="home-url-route">{tab}</span>
            </span>
            <button
              type="button"
              className="home-url-refresh"
              onClick={triggerReplay}
              aria-label="Sync campus data"
              title="Refresh workspace"
            >
              <Icon name="refresh" />
            </button>
          </div>

          <div className="home-bar-actions">
            <button
              type="button"
              className={`home-icon-btn ${alertsOpen ? 'active' : ''}`}
              onClick={() => setAlertsOpen((open) => !open)}
              aria-label="Notifications"
              aria-expanded={alertsOpen}
            >
              <Icon name="bell" />
              {alertCount > 0 && <span className="notif-badge" aria-hidden="true" />}
            </button>
            <button
              type="button"
              className={`home-avatar-chip ${tab === 'profile' ? 'active' : ''}`}
              onClick={() => openTab('profile')}
              aria-label="Open profile"
              title={profile?.displayName || profile?.username || 'Profile'}
            >
              <AvatarPreview
                avatarUrl={profile?.avatarUrl}
                displayName={profile?.displayName || profile?.username}
                tone={profile?.avatarTone ?? 0}
                size="sm"
              />
              <span className="home-avatar-chip-name">{firstName}</span>
            </button>
          </div>
        </header>

        {alertsOpen && (
          <div className="home-alerts-popover" role="dialog" aria-label="Campus updates">
            <div className="alerts-head">
              <strong>Campus alerts</strong>
              <button type="button" onClick={() => setAlertsOpen(false)}>Close</button>
            </div>
            {faculty ? (
              <>
                <div className="alert-row">
                  <span className="alert-dot blue" />
                  <div>
                    <p>{facultyStats.openCount} live attendance session(s) open right now.</p>
                    <span>Faculty live control</span>
                  </div>
                </div>
                <div className="alert-row">
                  <span className={`alert-dot ${facultyStats.pendingStudents > 0 ? 'amber' : 'green'}`} />
                  <div>
                    <p>{facultyStats.pendingStudents} student(s) awaiting verification in {faculty.departmentCode}.</p>
                    <span>Department queue</span>
                  </div>
                </div>
              </>
            ) : (
              <>
                {pendingFaculty && (
                  <div className="alert-row">
                    <span className="alert-dot amber" />
                    <div>
                      <p>
                        {pendingFaculty.verificationStatus === 'REJECTED'
                          ? `Faculty request rejected${pendingFaculty.verificationRemarks ? `: ${pendingFaculty.verificationRemarks}` : '.'}`
                          : `Faculty request (${pendingFaculty.employeeCode} · ${pendingFaculty.departmentCode}) is pending Admin approval.`}
                      </p>
                      <span>Faculty verification</span>
                    </div>
                  </div>
                )}
                {workspace.studentData.openSessions.length > 0 ? (
                  workspace.studentData.openSessions.map((s) => (
                    <div key={s.id} className="alert-row">
                      <span className="alert-dot blue" />
                      <div>
                        <p>{s.subjectName} attendance is open ({s.roomLabel || 'Classroom'}).</p>
                        <span>{s.classModeLabel} · Mark with OTP + GPS</span>
                      </div>
                    </div>
                  ))
                ) : (
                  <div className="alert-row">
                    <span className="alert-dot green" />
                    <div>
                      <p>No active attendance session right now.</p>
                      <span>{student ? `${student.departmentCode} · ${student.batchLabel}` : 'Enroll in Academic'}</span>
                    </div>
                  </div>
                )}
              </>
            )}
            {!profile?.emailVerified && (
              <div className="alert-row">
                <span className="alert-dot amber" />
                <div>
                  <p>Sign in with Google once using this email to mark it verified.</p>
                  <span>Account check</span>
                </div>
              </div>
            )}
          </div>
        )}

        <div className="home-workspace-nav">
          <div className="home-brand-lockup">
            <div className="home-brand-badge" aria-hidden="true">
              <Icon name="cap" />
            </div>
            <div className="home-brand-text">
              <span className="home-brand-name">e-Academics</span>
              <span className="home-brand-college">{collegeShort}</span>
            </div>
          </div>

          <nav className="home-desktop-tabs" aria-label="Workspace navigation">
            {NAV_ITEMS.map((item) => {
              const active = tab === item.id
              return (
                <button
                  key={item.id}
                  type="button"
                  className={`home-tab-pill ${active ? 'active' : ''}`}
                  onClick={() => openTab(item.id)}
                >
                  <span className={`tab-dot dot-${item.dot}`} aria-hidden="true" />
                  <Icon name={item.icon} />
                  <span>{item.label}</span>
                </button>
              )
            })}
          </nav>
        </div>

        <main className="home-main">
          {workspace.error && (
            <p className="campus-notice error" style={{ marginBottom: 14 }} role="alert">
              {workspace.error}
            </p>
          )}

          {tab === 'home' && (
            <div className="home-dashboard" key={`home-${replayKey}`}>
              <section className="home-hero-grid" aria-label="Welcome banner">
                <div className="home-hero-copy">
                  <p className="home-greeting-kicker">{greeting}</p>
                  <h1 className="home-greeting-title">
                    <span className="home-highlight-wrap">
                      <span className="home-highlight">{firstName}</span>
                    </span>{' '}
                    <span className="wave-hand" aria-hidden="true">👋</span>
                  </h1>
                  <p className="home-hero-subtitle">{subtitle}</p>
                  <div className="home-identity-strip">
                    <span className="id-chip">
                      <Icon name="building" />
                      <span>{collegeShort}</span>
                    </span>
                    <span className="id-chip">
                      <Icon name="cap" />
                      <span>{branchShort}</span>
                    </span>
                    {faculty && (
                      <span className="id-chip dark">Faculty · {faculty.departmentCode}</span>
                    )}
                    {pendingFaculty && (
                      <span className="id-chip dark">
                        Faculty {pendingFaculty.verificationStatus} · {pendingFaculty.departmentCode}
                      </span>
                    )}
                    {student && (
                      <span className="id-chip dark">
                        {student.rollNumber}
                        {student.registrationNumber ? ` · ${student.registrationNumber}` : ''}
                      </span>
                    )}
                    {!faculty && !pendingFaculty && !student && profile?.username && (
                      <span className="id-chip dark">@{profile.username}</span>
                    )}
                  </div>
                </div>

                <button
                  type="button"
                  className="home-polaroid"
                  onClick={() => openTab('profile')}
                  title="Open campus profile"
                >
                  <span className="home-tape" aria-hidden="true" />
                  <div className="home-polaroid-frame">
                    <img src={campusArt} alt={`${collegeShort} campus`} />
                  </div>
                  <div className="home-polaroid-caption">
                    <strong>{collegeShort}</strong>
                    <span>
                      {student
                        ? student.rollNumber
                        : faculty
                          ? faculty.departmentCode
                          : pendingFaculty
                            ? pendingFaculty.employeeCode
                            : `@${profile?.username || 'campus'}`}
                    </span>
                  </div>
                </button>
              </section>

              {!workspace.loading && faculty && (
                <FacultyLivePanel
                  token={token}
                  userId={profile?.userId}
                  faculty={faculty}
                  classes={workspace.facultyData.classes}
                  sessions={workspace.facultyData.sessions}
                  departments={workspace.departments}
                  semesters={workspace.semesters}
                  onReload={reloadWorkspace}
                />
              )}

              {!workspace.loading && !faculty && student && (
                <StudentLiveSessionsCard
                  token={token}
                  userId={profile?.userId}
                  student={student}
                  openSessions={workspace.studentData.openSessions}
                  history={workspace.studentData.history}
                  onAttendanceMarked={reloadWorkspace}
                />
              )}

              {!workspace.loading && !faculty && !student && profile?.userId && (
                <RoleOnboardingCard
                  key={`role-${pendingFaculty?.verificationStatus || 'new'}-${workspace.departments.length}-${workspace.semesters.length}`}
                  token={token}
                  userId={profile.userId}
                  pendingFaculty={pendingFaculty}
                  departments={workspace.departments}
                  semesters={workspace.semesters}
                  onSaved={reloadWorkspace}
                />
              )}

              <section className="home-tiles-row" aria-label="Campus modules">
                {FEATURE_TILES.map((tile) => (
                  <button
                    key={tile.id}
                    type="button"
                    className="home-tile"
                    onClick={() => openTab(tile.tab)}
                  >
                    <span className={`home-tile-icon tone-${tile.tone}`}>
                      <Icon name={tile.icon} />
                    </span>
                    <span className="home-tile-label">{tile.label}</span>
                  </button>
                ))}
              </section>

              <section className="home-bento-grid" aria-label="Overview cards">
                <div className="home-bento-col">
                  <button
                    type="button"
                    className="home-attendance-card"
                    onClick={() => openTab('academic')}
                  >
                    <div className="att-left">
                      <span className="att-eyebrow">{faculty ? 'FACULTY WORKSPACE' : 'LIVE RECORD'}</span>
                      <h2>{faculty ? 'Sessions & Queue' : 'Attendance'}</h2>
                      <div className="att-metrics">
                        {faculty ? (
                          <>
                            <span className="att-stat">Subjects: {facultyStats.subjectCount}</span>
                            <span className="att-stat muted">Pending Students: {facultyStats.pendingStudents}</span>
                          </>
                        ) : (
                          <>
                            <span className="att-stat">Present: {summaryStats.present}</span>
                            <span className="att-stat muted">Absent: {summaryStats.absent}</span>
                          </>
                        )}
                      </div>
                    </div>

                    <div className="att-right">
                      <div className="att-ring-wrap">
                        <svg viewBox="0 0 76 76" className="att-ring" aria-hidden="true">
                          <circle className="att-ring-track" cx="38" cy="38" r={RING_RADIUS} />
                          <circle
                            className="att-ring-progress"
                            cx="38"
                            cy="38"
                            r={RING_RADIUS}
                            strokeDasharray={RING_CIRCUMFERENCE}
                            strokeDashoffset={ringOffset}
                          />
                        </svg>
                        <span className="att-ring-value">
                          {faculty ? `${facultyStats.sessionCount}` : `${summaryStats.percent}%`}
                        </span>
                      </div>
                      <span className="att-arrow-chip" aria-hidden="true">
                        <Icon name="chevronRight" />
                      </span>
                    </div>
                  </button>

                  <div className="home-quick-block">
                    <div className="home-section-head">
                      <h3>Quick Actions</h3>
                    </div>
                    <div className="home-quick-grid">
                      {QUICK_ACTIONS.map((action) => (
                        <button
                          key={action.id}
                          type="button"
                          className={`home-quick-card quick-${action.tone}`}
                          onClick={() => openTab(action.tab)}
                        >
                          <span className="home-quick-icon">
                            <Icon name={action.icon} />
                          </span>
                          <span className="home-quick-label">{action.label}</span>
                          <span className="home-quick-chevron" aria-hidden="true">
                            <Icon name="chevronRight" />
                          </span>
                        </button>
                      ))}
                    </div>
                  </div>
                </div>

                <div className="home-bento-col">
                  <div className="home-classes-card">
                    <div className="home-section-head">
                      <h3>Today’s Classes</h3>
                      <button
                        type="button"
                        className="home-text-link"
                        onClick={() => openTab('calendar')}
                      >
                        <span>View Timetable</span>
                        <Icon name="arrow" />
                      </button>
                    </div>

                    <div className="home-classes-list">
                      {todayClasses.length === 0 ? (
                        <p className="campus-subtext">
                          No live or scheduled classes today. Check Calendar for the full weekly routine.
                        </p>
                      ) : (
                        todayClasses.map((item) => (
                          <div key={item.id} className="home-class-row">
                            <span className={`class-track-dot ${item.statusType}`} aria-hidden="true" />
                            <span className={`class-icon-box tone-${item.tone}`} aria-hidden="true">
                              <Icon name={item.icon} />
                            </span>
                            <div className="class-meta">
                              <strong>{item.title}</strong>
                              <span>{item.time} • {item.room}</span>
                            </div>
                            <span className={`class-badge ${item.statusType}`}>
                              {item.statusType === 'ongoing' && <span className="badge-dot" />}
                              {item.status}
                            </span>
                          </div>
                        ))
                      )}
                    </div>
                  </div>

                  <div className="home-student-pass">
                    <span className="pass-tape" aria-hidden="true" />
                    <div className="pass-main">
                      <AvatarPreview
                        avatarUrl={profile?.avatarUrl}
                        displayName={profile?.displayName || profile?.username}
                        tone={profile?.avatarTone ?? 0}
                        size="md"
                      />
                      <div className="pass-meta">
                        <div className="pass-name-row">
                          <strong>{profile?.displayName || firstName}</strong>
                          <span
                            className={`pass-verify ${
                              faculty || student?.verificationStatus === 'VERIFIED' || (!pendingFaculty && profile?.emailVerified)
                                ? 'ok'
                                : ''
                            }`}
                          >
                            {faculty
                              ? 'FACULTY'
                              : pendingFaculty
                                ? `FACULTY ${pendingFaculty.verificationStatus}`
                                : student
                                  ? student.verificationStatus
                                  : profile?.emailVerified
                                    ? 'Verified Email'
                                    : 'Unverified'}
                          </span>
                        </div>
                        <p className="pass-line">{profile?.email || 'No email synced'}</p>
                        <p className="pass-subline">
                          {student
                            ? [student.rollNumber, student.registrationNumber, student.batchLabel]
                                .filter(Boolean)
                                .join(' · ')
                            : faculty
                              ? `${faculty.departmentCode} · ${faculty.employeeCode || faculty.designation || 'Faculty'}`
                              : pendingFaculty
                                ? `${pendingFaculty.departmentCode} · ${pendingFaculty.employeeCode} · Pending Approval`
                                : `${profile?.phoneNumber || 'Phone not added'} • ${branchShort}`}
                        </p>
                      </div>
                    </div>
                    <button
                      type="button"
                      className="pass-edit-btn"
                      onClick={() => openTab('profile')}
                    >
                      <span>Profile</span>
                      <Icon name="chevronRight" />
                    </button>
                  </div>
                </div>
              </section>
            </div>
          )}

          {tab === 'academic' && (
            <section className="home-panel">
              <div className="home-panel-head">
                <div>
                  <h2>
                    <span className="home-highlight">Academic</span> Workspace
                  </h2>
                  <p>{branchShort} • {collegeShort}</p>
                </div>
                <button type="button" className="home-back-chip" onClick={() => openTab('home')}>
                  <Icon name="chevronLeft" />
                  <span>Home</span>
                </button>
              </div>

              {faculty ? (
                <FacultyAcademicPanel
                  token={token}
                  userId={profile?.userId}
                  faculty={faculty}
                  classes={workspace.facultyData.classes}
                  sessions={workspace.facultyData.sessions}
                  departmentStudents={workspace.facultyData.departmentStudents}
                  departments={workspace.departments}
                  semesters={workspace.semesters}
                  onReload={reloadWorkspace}
                />
              ) : (
                <StudentAcademicPanel
                  token={token}
                  userId={profile?.userId}
                  student={student}
                  pendingFaculty={pendingFaculty}
                  departments={workspace.departments}
                  semesters={workspace.semesters}
                  classes={workspace.studentData.classes}
                  summary={workspace.studentData.summary}
                  history={workspace.studentData.history}
                  overallPercent={summaryStats.percent}
                  presentTotal={summaryStats.present}
                  absentTotal={summaryStats.absent}
                  onReload={reloadWorkspace}
                />
              )}
            </section>
          )}

          {tab === 'calendar' && (
            <section className="home-panel">
              <div className="home-panel-head">
                <div>
                  <h2>
                    <span className="home-highlight">Timetable</span> &amp; Schedule
                  </h2>
                  <p>Live weekly routine for {branchShort}</p>
                </div>
                <button type="button" className="home-back-chip" onClick={() => openTab('home')}>
                  <Icon name="chevronLeft" />
                  <span>Home</span>
                </button>
              </div>

              {faculty ? (
                <FacultyCalendarPanel
                  token={token}
                  classes={workspace.facultyData.classes}
                  timetable={workspace.facultyData.timetable}
                  onReload={reloadWorkspace}
                />
              ) : (
                <StudentCalendarPanel
                  student={student}
                  pendingFaculty={pendingFaculty}
                  timetable={workspace.studentData.timetable}
                />
              )}
            </section>
          )}

          {tab === 'community' && (
            <section className="home-panel">
              <div className="home-panel-head">
                <div>
                  <h2>
                    <span className="home-highlight">{collegeShort}</span> Community
                  </h2>
                  <p>Your campus identity card and peer visibility</p>
                </div>
                <button type="button" className="home-back-chip" onClick={() => openTab('home')}>
                  <Icon name="chevronLeft" />
                  <span>Home</span>
                </button>
              </div>

              <div className="home-panel-grid">
                <div className="bento-card">
                  <span className="bento-eyebrow">CAMPUS IDENTITY</span>
                  <div className="community-id-head">
                    <AvatarPreview
                      avatarUrl={profile?.avatarUrl}
                      displayName={profile?.displayName || profile?.username}
                      tone={profile?.avatarTone ?? 0}
                      size="lg"
                    />
                    <div>
                      <h3>{profile?.displayName || firstName}</h3>
                      <p className="community-handle">@{profile?.username || 'student'}</p>
                    </div>
                  </div>
                  <p className="community-headline">
                    {profile?.headline || `${branchShort} at ${collegeShort}`}
                  </p>
                  <button
                    type="button"
                    className="pill-btn primary"
                    onClick={() => openTab('profile')}
                  >
                    Manage Profile
                  </button>
                </div>

                <div className="bento-card">
                  <span className="bento-eyebrow">CAMPUS SNAPSHOT</span>
                  <div className="community-photo-box">
                    <img src={campusArt} alt={`${collegeShort} campus`} />
                  </div>
                  <p className="community-note">
                    Peers in <strong>{branchShort}</strong> at <strong>{collegeShort}</strong> can discover your public handle @{profile?.username || 'student'}.
                  </p>
                </div>
              </div>
            </section>
          )}

          {tab === 'profile' && (
              <ProfileTab
                token={token}
                profile={profile}
                student={student}
                faculty={rawFaculty}
                onProfileUpdated={onProfileUpdated}
                onSignOut={onSignOut}
              />
          )}
        </main>

        <nav className="mobile-bottom-nav" aria-label="Bottom navigation">
          {NAV_ITEMS.map((item) => {
            const active = tab === item.id
            return (
              <button
                key={item.id}
                type="button"
                className={`bottom-nav-item ${active ? 'active' : ''}`}
                onClick={() => openTab(item.id)}
              >
                <Icon name={item.icon} />
                <span>{item.label}</span>
              </button>
            )
          })}
        </nav>
      </div>
    </div>
  )
}
