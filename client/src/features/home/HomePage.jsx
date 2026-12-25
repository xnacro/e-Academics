import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import campusArt from '../../assets/campus.png'
import { Icon } from '../../components/Icon'
import { CONNECTION_WAIT_MESSAGE } from '../../services/httpClient'
import { AvatarPreview } from '../auth/components/AvatarPreview'
import {
  formatBranchShort,
  formatCollegeShort,
  resolveProfileCoverStyle,
} from '../auth/data/campusOptions'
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
import { StatusSnackbar } from './components/CampusLoader'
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
import { formatDepartmentList } from './utils/campusFormat'

const FEATURE_TILES = [
  { id: 'subjects', label: 'Subjects', icon: 'book', tab: 'academic', anchorId: 'academic-subjects', tone: 'blue' },
  { id: 'reports', label: 'Reports', icon: 'barChart', tab: 'academic', anchorId: 'academic-reports', tone: 'mint' },
  { id: 'timetable', label: 'Timetable', icon: 'calendar', tab: 'calendar', tone: 'purple' },
  { id: 'profile', label: 'Profile', icon: 'user', tab: 'profile', tone: 'amber' },
]

const FUTURE_MENU_ITEMS = [
  { id: 'messages', label: 'Messages', icon: 'message', tone: 'blue', tab: 'community', desc: 'Direct class chats & updates' },
  { id: 'community', label: 'Community', icon: 'users', tone: 'purple', tab: 'community', desc: 'Campus clubs & peer feed' },
  { id: 'syllabus', label: 'Syllabus', icon: 'layers', tone: 'amber', tab: 'community', desc: 'Branch & semester modules' },
  { id: 'connect', label: 'Connect', icon: 'link', tone: 'green', tab: 'community', desc: 'Peers, seniors & mentors' },
]

const NAV_ITEMS = [
  { id: 'home', label: 'Home', icon: 'home', dot: 'blue' },
  { id: 'academic', label: 'Classes', icon: 'cap', dot: 'amber' },
  { id: 'calendar', label: 'Routine', icon: 'calendar', dot: 'mint' },
  { id: 'community', label: 'Connect', icon: 'sparkles', dot: 'purple' },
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

function shortBatch(batchLabel) {
  if (!batchLabel || batchLabel.length !== 9) return batchLabel || ''
  return `${batchLabel.slice(0, 4)}-${batchLabel.slice(7, 9)}`
}

function resolveRoleBadge({ faculty, pendingFaculty, student }) {
  if (faculty) {
    return {
      label: 'FACULTY ✓',
      shortLabel: 'FACULTY',
      tone: 'faculty',
      icon: 'shieldCheck',
    }
  }
  if (pendingFaculty) {
    const rejected = pendingFaculty.verificationStatus === 'REJECTED'
    return {
      label: rejected ? 'FACULTY · REJECTED' : 'FACULTY · PENDING',
      shortLabel: rejected ? 'REJECTED' : 'FACULTY PENDING',
      tone: rejected ? 'danger' : 'warn',
      icon: 'clipboard',
    }
  }
  if (student) {
    const verified = student.verificationStatus === 'VERIFIED'
    const rejected = student.verificationStatus === 'REJECTED'
    return {
      label: verified
        ? 'STUDENT ✓'
        : rejected
          ? 'STUDENT · REJECTED'
          : 'STUDENT · PENDING',
      shortLabel: verified ? 'STUDENT' : rejected ? 'REJECTED' : 'STUDENT',
      tone: verified ? 'ok' : rejected ? 'danger' : 'warn',
      icon: verified ? 'shieldCheck' : 'cap',
    }
  }
  return {
    label: 'PICK YOUR ROLE',
    shortLabel: 'NEW',
    tone: 'neutral',
    icon: 'sparkles',
  }
}

function WorkspaceSkeleton() {
  return (
    <div className="home-skeleton" aria-busy="true" aria-label="Loading campus workspace">
      <div className="home-skeleton-showcase">
        <div className="skel-banner" />
        <div className="home-skeleton-showcase-body">
          <div className="skel-avatar-dot" />
          <span className="skel-bar w-sm" />
          <span className="skel-bar w-lg" />
          <span className="skel-bar w-md" />
          <div className="skel-chips">
            <span className="skel-pill" />
            <span className="skel-pill" />
            <span className="skel-pill" />
          </div>
        </div>
      </div>
      <div className="home-skeleton-card" />
      <div className="home-skeleton-tiles">
        {[0, 1, 2, 3].map((i) => (
          <span key={i} className="skel-tile" />
        ))}
      </div>
      <div className="home-skeleton-bento">
        <span className="skel-bento" />
        <span className="skel-bento" />
      </div>
    </div>
  )
}

const BACKGROUND_SYNC_MS = 60000
const FOCUS_SYNC_MIN_GAP_MS = 15000

function resolveCatalogs(token, cachedCatalogs) {
  const departments = cachedCatalogs?.departments?.length
    ? Promise.resolve(cachedCatalogs.departments)
    : listDepartments(token, true)
  const semesters = cachedCatalogs?.semesters?.length
    ? Promise.resolve(cachedCatalogs.semesters)
    : listSemesters(token, true)
  return [departments, semesters]
}

async function fetchCampusWorkspace(token, cachedCatalogs = null) {
  const ctx = await getCampusContext(token)
  const userId = ctx.profile?.userId

  if (ctx.faculty && ctx.faculty.verificationStatus === 'VERIFIED') {
    const [deptReq, semReq] = resolveCatalogs(token, cachedCatalogs)
    const [departments, semesters, classes, sessions, timetable, departmentStudents] = await Promise.all([
      deptReq,
      semReq,
      listFacultyClasses(token, ctx.faculty.id, false),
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
    const [deptReq, semReq] = needsCatalog
      ? resolveCatalogs(token, cachedCatalogs)
      : [Promise.resolve([]), Promise.resolve([])]
    const [openSessions, classes, timetable, history, summary, departments, semesters] = await Promise.all([
      getStudentOpenSessions(token, userId),
      getStudentVisibleClasses(token, userId),
      getStudentTimetable(token, userId),
      getStudentHistory(token, userId),
      getStudentSummary(token, userId),
      deptReq,
      semReq,
    ])
    return {
      context: ctx,
      departments,
      semesters,
      studentData: { openSessions, classes, timetable, history, summary },
      facultyData: { classes: [], sessions: [], timetable: [], departmentStudents: [] },
    }
  }

  const [departments, semesters] = await Promise.all(resolveCatalogs(token, cachedCatalogs))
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
  const [syncing, setSyncing] = useState(false)
  const [backgroundSyncing, setBackgroundSyncing] = useState(false)
  const [toast, setToast] = useState(null)
  const [focusedHubId, setFocusedHubId] = useState(null)
  const [workspace, setWorkspace] = useState({
    loading: true,
    error: '',
    context: { profile: initialProfile, faculty: null, student: null },
    departments: [],
    semesters: [],
    studentData: { openSessions: [], classes: [], timetable: [], history: [], summary: [] },
    facultyData: { classes: [], sessions: [], timetable: [], departmentStudents: [] },
  })
  const onProfileUpdatedRef = useRef(onProfileUpdated)
  const onSignOutRef = useRef(onSignOut)
  const syncInFlightRef = useRef(false)
  const syncQueuedRef = useRef(false)
  const toastTimerRef = useRef(null)
  const catalogsRef = useRef({ departments: [], semesters: [] })
  const lastSyncAtRef = useRef(0)
  const syncErrorsRef = useRef(0)
  const avatarTone = initialProfile?.avatarTone ?? 0

  useEffect(() => {
    onProfileUpdatedRef.current = onProfileUpdated
    onSignOutRef.current = onSignOut
  }, [onProfileUpdated, onSignOut])

  useEffect(() => {
    return () => {
      if (toastTimerRef.current) clearTimeout(toastTimerRef.current)
    }
  }, [])

  const showToast = useCallback((type, message) => {
    if (!message) return
    if (toastTimerRef.current) clearTimeout(toastTimerRef.current)
    setToast({ id: Date.now(), type: type || 'success', message })
    toastTimerRef.current = setTimeout(() => {
      setToast(null)
    }, 3400)
  }, [])

  const dismissToast = useCallback(() => {
    if (toastTimerRef.current) clearTimeout(toastTimerRef.current)
    setToast(null)
  }, [])

  const applyWorkspacePatch = useCallback((updater) => {
    setWorkspace((prev) => (typeof updater === 'function' ? updater(prev) : { ...prev, ...updater }))
  }, [])

  const handleProfileUpdated = useCallback(
    (nextProfile) => {
      setWorkspace((prev) => ({
        ...prev,
        context: { ...prev.context, profile: nextProfile },
      }))
      if (onProfileUpdatedRef.current) {
        onProfileUpdatedRef.current(nextProfile)
      }
    },
    [],
  )

  const syncWorkspace = useCallback(
    async ({ silent = false, showBar = !silent } = {}) => {
      if (syncInFlightRef.current) {
        syncQueuedRef.current = true
        return
      }
      syncInFlightRef.current = true
      if (showBar) setBackgroundSyncing(true)
      try {
        const data = await fetchCampusWorkspace(token, silent ? catalogsRef.current : null)
        syncErrorsRef.current = 0
        lastSyncAtRef.current = Date.now()
        catalogsRef.current = {
          departments: data.departments || [],
          semesters: data.semesters || [],
        }
        setWorkspace({ loading: false, error: '', ...data })
        if (data.context?.profile && onProfileUpdatedRef.current) {
          onProfileUpdatedRef.current({ ...data.context.profile, avatarTone })
        }
      } catch (err) {
        if (err?.status === 401 && onSignOutRef.current) {
          onSignOutRef.current()
          return
        }
        syncErrorsRef.current += 1
        if (!silent || syncErrorsRef.current >= 2) {
          setWorkspace((prev) => ({
            ...prev,
            loading: false,
            error: err.message || CONNECTION_WAIT_MESSAGE,
          }))
        }
      } finally {
        syncInFlightRef.current = false
        if (syncQueuedRef.current) {
          syncQueuedRef.current = false
          void syncWorkspace({ silent: true, showBar: true })
        } else {
          setBackgroundSyncing(false)
        }
      }
    },
    [token, avatarTone],
  )

  const reloadWorkspace = useCallback(() => syncWorkspace({ silent: false, showBar: true }), [syncWorkspace])
  const refreshInBackground = useCallback(() => syncWorkspace({ silent: true, showBar: true }), [syncWorkspace])

  useEffect(() => {
    if (!token) return undefined
    const syncOnInterval = () => {
      if (document.visibilityState === 'visible') {
        void syncWorkspace({ silent: true })
      }
    }
    const syncOnVisible = () => {
      if (document.visibilityState === 'visible' && Date.now() - lastSyncAtRef.current >= FOCUS_SYNC_MIN_GAP_MS) {
        void syncWorkspace({ silent: true })
      }
    }
    const intervalId = setInterval(syncOnInterval, BACKGROUND_SYNC_MS)
    window.addEventListener('focus', syncOnVisible)
    document.addEventListener('visibilitychange', syncOnVisible)
    return () => {
      clearInterval(intervalId)
      window.removeEventListener('focus', syncOnVisible)
      document.removeEventListener('visibilitychange', syncOnVisible)
    }
  }, [token, syncWorkspace])

  useEffect(() => {
    let active = true
    fetchCampusWorkspace(token)
      .then((data) => {
        if (!active) return
        syncErrorsRef.current = 0
        lastSyncAtRef.current = Date.now()
        catalogsRef.current = {
          departments: data.departments || [],
          semesters: data.semesters || [],
        }
        setSyncing(false)
        setWorkspace({ loading: false, error: '', ...data })
        if (data.context?.profile && onProfileUpdatedRef.current) {
          onProfileUpdatedRef.current({ ...data.context.profile, avatarTone })
        }
      })
      .catch((err) => {
        if (!active) return
        if (err?.status === 401 && onSignOutRef.current) {
          onSignOutRef.current()
          return
        }
        setSyncing(false)
        setWorkspace((prev) => ({
          ...prev,
          loading: false,
          error: err.message || CONNECTION_WAIT_MESSAGE,
        }))
      })
    return () => {
      active = false
    }
  }, [token, replayKey, avatarTone])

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
      formatBranchShort(
        faculty?.departmentName ||
          student?.departmentName ||
          pendingFaculty?.departmentName ||
          profile?.branch ||
          faculty?.departmentCode ||
          student?.departmentCode ||
          pendingFaculty?.departmentCode,
      ) || 'B.Tech Campus',
    [faculty, pendingFaculty, student, profile?.branch],
  )
  const roleBadge = useMemo(
    () => resolveRoleBadge({ faculty, pendingFaculty, student }),
    [faculty, pendingFaculty, student],
  )
  const coverStyle = useMemo(
    () => resolveProfileCoverStyle(profile?.coverImageUrl),
    [profile?.coverImageUrl],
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
    const subjectCount = (workspace.facultyData.classes || []).filter((c) => c.active !== false).length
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
          room: [formatDepartmentList(s.allowedDepartments), s.roomLabel || 'Room TBA']
            .filter(Boolean)
            .join(' · '),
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
          room: [formatDepartmentList(slot.allowedDepartments), slot.roomLabel || 'Room TBA']
            .filter(Boolean)
            .join(' · '),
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
      ? `${faculty.designation || 'Faculty'} · ${branchShort} · @${profile?.username || 'faculty'}`
      : student
        ? `${student.semesterName} · Batch ${shortBatch(student.batchLabel)} · @${profile?.username || 'student'}`
        : profile?.username
          ? `${branchShort} • @${profile.username}`
          : branchShort)

  function openTab(nextTab, options = {}) {
    const { anchorId = null, hubId = null } = options
    setAlertsOpen(false)
    if (hubId) setFocusedHubId(hubId)
    if (anchorId) {
      requestAnimationFrame(() => {
        requestAnimationFrame(() => {
          document.getElementById(anchorId)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
        })
      })
    }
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
    setSyncing(true)
    setReplayKey((k) => k + 1)
  }

  const alertCount = workspace.loading
    ? 0
    : (faculty ? facultyStats.pendingStudents + facultyStats.openCount : workspace.studentData.openSessions.length) +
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

          <div className="home-url-bar" aria-label={`e-academics.com/${tab}`}>
            <span className="home-url-icon" aria-hidden="true">
              <Icon name="search" />
            </span>
            <span className="home-url-text" key={`${tab}-${replayKey}`}>
              e-academics.com/<span className="home-url-route">{tab}</span>
            </span>
            <button
              type="button"
              className={`home-url-refresh ${syncing || backgroundSyncing ? 'spinning' : ''}`}
              onClick={triggerReplay}
              aria-label="Sync campus data"
              title="Refresh workspace"
            >
              <Icon name="refresh" />
            </button>
          </div>

          {(syncing || backgroundSyncing) && (
            <div className="home-window-sync-track" aria-hidden="true">
              <span className="home-window-sync-bar" />
            </div>
          )}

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
                    <p>{facultyStats.pendingStudents} student(s) awaiting verification in {branchShort}.</p>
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
                          : `Faculty request (${pendingFaculty.employeeCode} · ${branchShort}) is pending Admin approval.`}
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
                      <span>{student ? `${branchShort} · ${student.batchLabel}` : 'Enroll in Academic'}</span>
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
            <div className="campus-notice error" style={{ marginBottom: 14, display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 10, flexWrap: 'wrap' }} role="alert">
              <span>{workspace.error}</span>
              <button
                type="button"
                className="pill-btn secondary compact"
                onClick={triggerReplay}
              >
                <Icon name="refresh" />
                Retry
              </button>
            </div>
          )}

          {workspace.loading ? (
            <WorkspaceSkeleton />
          ) : (
            <>
              {tab === 'home' && (
                <div className="home-dashboard home-stagger" key={`home-${replayKey}`}>
                  <section className="home-hero-showcase home-reveal" aria-label="Welcome banner">
                    <div className="home-hero-banner" style={coverStyle}>
                      <div className="campus-profile-cover-grid" aria-hidden="true" />
                      <div className="campus-profile-cover-bar">
                        <button
                          type="button"
                          className={`home-role-badge tone-${roleBadge.tone}`}
                          onClick={() => openTab(student || rawFaculty ? 'profile' : 'academic')}
                          title="View role & profile details"
                        >
                          <Icon name={roleBadge.icon} />
                          <span>{roleBadge.label}</span>
                        </button>
                        <button
                          type="button"
                          className="cover-edit-fab"
                          onClick={() => openTab('profile')}
                          title="Open dedicated profile page"
                        >
                          <span>Full Profile</span>
                          <Icon name="arrow" />
                        </button>
                      </div>
                    </div>

                    <div className="home-hero-showcase-body">
                      <div className="home-hero-copy">
                        <div className="home-hero-top-split">
                          <div className="home-hero-greeting-col">
                            <div className="home-hero-overlap-row">
                              <button
                                type="button"
                                className="home-hero-avatar-ring"
                                onClick={() => openTab('profile')}
                                title="Open dedicated profile page"
                              >
                                <AvatarPreview
                                  avatarUrl={profile?.avatarUrl}
                                  displayName={profile?.displayName || profile?.username}
                                  tone={profile?.avatarTone ?? 0}
                                  size="lg"
                                />
                              </button>
                            </div>

                            <p className="home-greeting-kicker">{greeting}</p>
                            <h1 className="home-greeting-title" title={firstName}>
                              <span className="home-highlight-wrap">
                                <span className="home-highlight">{firstName}</span>
                              </span>
                              <span className="wave-hand" aria-hidden="true">👋</span>
                            </h1>
                          </div>

                          <button
                            type="button"
                            className="home-mobile-sticker"
                            onClick={() => openTab('profile')}
                            title="Open college card"
                          >
                            <span className="home-mobile-sticker-tape" aria-hidden="true" />
                            <div className="home-mobile-sticker-frame">
                              <img src={campusArt} alt={`${collegeShort} college campus`} />
                              <span className="college-corner-tag">
                                <Icon name="building" />
                                <span>COLLEGE</span>
                              </span>
                            </div>
                            <div className="home-mobile-sticker-meta">
                              <strong>{collegeShort}</strong>
                            </div>
                          </button>
                        </div>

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
                            <span className="id-chip accent">
                              <Icon name="shieldCheck" />
                              <span>{faculty.designation?.trim() || 'Faculty'}</span>
                            </span>
                          )}
                          {pendingFaculty && (
                            <span className="id-chip warn">
                              <Icon name="user" />
                              <span>
                                {pendingFaculty.designation?.trim()
                                  ? `${pendingFaculty.designation.trim()} · Pending`
                                  : 'Faculty · Pending'}
                              </span>
                            </span>
                          )}
                          {student && (
                            <span className="id-chip accent" title={`Session ${student.batchLabel}`}>
                              <Icon name="calendar" />
                              <span>{shortBatch(student.batchLabel)}</span>
                            </span>
                          )}
                          {!faculty && !pendingFaculty && !student && profile?.username && (
                            <span className="id-chip accent">
                              <Icon name="user" />
                              <span>@{profile.username}</span>
                            </span>
                          )}
                        </div>
                      </div>

                      <button
                        type="button"
                        className="home-polaroid home-hero-polaroid-pin"
                        onClick={() => openTab('profile')}
                        title="Open dedicated profile page"
                      >
                        <span className="home-tape" aria-hidden="true" />
                        <div className="home-polaroid-frame">
                          <img src={campusArt} alt={`${collegeShort} campus`} />
                          <span className="college-corner-tag">
                            <Icon name="building" />
                            <span>COLLEGE</span>
                          </span>
                        </div>
                        <div className="home-polaroid-caption">
                          <strong>{collegeShort}</strong>
                          <span>
                            {student
                              ? `@${profile?.username || 'campus'} · ${shortBatch(student.batchLabel)}`
                              : faculty
                                ? `@${profile?.username || 'faculty'} · ${branchShort}`
                                : pendingFaculty
                                  ? `@${profile?.username || 'campus'} · Pending`
                                  : `@${profile?.username || 'campus'}`}
                          </span>
                        </div>
                      </button>
                    </div>
                  </section>

                  {faculty && (
                    <FacultyLivePanel
                      token={token}
                      userId={profile?.userId}
                      faculty={faculty}
                      classes={workspace.facultyData.classes}
                      sessions={workspace.facultyData.sessions}
                      departments={workspace.departments}
                      semesters={workspace.semesters}
                      onReload={reloadWorkspace}
                      onSyncBackground={refreshInBackground}
                      onPatchWorkspace={applyWorkspacePatch}
                      onNotify={showToast}
                    />
                  )}

                  {!faculty && student && (
                    <StudentLiveSessionsCard
                      token={token}
                      userId={profile?.userId}
                      student={student}
                      openSessions={workspace.studentData.openSessions}
                      history={workspace.studentData.history}
                      onAttendanceMarked={reloadWorkspace}
                      onSyncBackground={refreshInBackground}
                      onPatchWorkspace={applyWorkspacePatch}
                      onNotify={showToast}
                    />
                  )}

                  {!faculty && !student && profile?.userId && (
                    <RoleOnboardingCard
                      key={`role-${pendingFaculty?.verificationStatus || 'new'}-${workspace.departments.length}-${workspace.semesters.length}`}
                      token={token}
                      userId={profile.userId}
                      pendingFaculty={pendingFaculty}
                      departments={workspace.departments}
                      semesters={workspace.semesters}
                      onSaved={reloadWorkspace}
                      onNotify={showToast}
                    />
                  )}

              <section className="home-tiles-row" aria-label="Campus modules">
                {FEATURE_TILES.map((tile) => (
                  <button
                    key={tile.id}
                    type="button"
                    className="home-tile"
                    onClick={() => openTab(tile.tab, { anchorId: tile.anchorId })}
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
                      <span className="att-eyebrow">{faculty ? 'WORKSPACE' : 'LIVE RECORD'}</span>
                      <h2>{faculty ? 'Sessions & Queue' : 'Attendance'}</h2>
                      <div className="att-metrics">
                        {faculty ? (
                          <>
                            <span className="att-stat">
                              <Icon name="book" />
                              {facultyStats.subjectCount} subjects
                            </span>
                            <span className="att-stat muted">
                              <Icon name="users" />
                              {facultyStats.pendingStudents} pending
                            </span>
                          </>
                        ) : (
                          <>
                            <span className="att-stat">
                              <Icon name="check" />
                              {summaryStats.present} present
                            </span>
                            <span className="att-stat muted">
                              {summaryStats.absent} absent
                            </span>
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
                      <h3>Explore Hub</h3>
                      <span className="campus-pill warn">Coming Soon</span>
                    </div>
                    <div className="home-quick-grid">
                      {FUTURE_MENU_ITEMS.map((item) => (
                        <button
                          key={item.id}
                          type="button"
                          className={`home-quick-card quick-${item.tone}`}
                          onClick={() => openTab(item.tab, { hubId: item.id })}
                        >
                          <span className="home-quick-icon">
                            <Icon name={item.icon} />
                          </span>
                          <span className="home-quick-label">{item.label}</span>
                          <span className="quick-soon-badge">Soon</span>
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
                          No classes today · Open Calendar for routine.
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
                          <span className={`pass-verify ${roleBadge.tone}`}>
                            {roleBadge.shortLabel}
                          </span>
                        </div>
                        <p className="pass-line">@{profile?.username || 'campus'} · {branchShort}</p>
                        <p className="pass-subline">
                          {student
                            ? `${collegeShort} · Session ${shortBatch(student.batchLabel)}`
                            : faculty
                              ? `${collegeShort} · ${branchShort}`
                              : pendingFaculty
                                ? `${collegeShort} · Pending Approval`
                                : collegeShort}
                        </p>
                      </div>
                    </div>
                    <button
                      type="button"
                      className="pass-edit-btn"
                      onClick={() => openTab('profile')}
                    >
                      <span>Profile</span>
                      <Icon name="arrow" />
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
                    <span className="home-highlight">Academic</span>
                  </h2>
                  <div className="home-identity-strip home-panel-chips">
                    <span className="id-chip">
                      <Icon name="cap" />
                      <span>{branchShort}</span>
                    </span>
                    <span className="id-chip">
                      <Icon name="building" />
                      <span>{collegeShort}</span>
                    </span>
                  </div>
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
                  onSyncBackground={refreshInBackground}
                  onPatchWorkspace={applyWorkspacePatch}
                  onNotify={showToast}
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
                  onSyncBackground={refreshInBackground}
                  onNotify={showToast}
                />
              )}
            </section>
          )}

          {tab === 'calendar' && (
            <section className="home-panel">
              <div className="home-panel-head">
                <div>
                  <h2>
                    <span className="home-highlight">Timetable</span>
                  </h2>
                  <div className="home-identity-strip home-panel-chips">
                    <span className="id-chip accent">
                      <Icon name="calendar" />
                      <span>Weekly Routine</span>
                    </span>
                    <span className="id-chip">
                      <Icon name="cap" />
                      <span>{branchShort}</span>
                    </span>
                  </div>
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
                  onSyncBackground={refreshInBackground}
                  onPatchWorkspace={applyWorkspacePatch}
                  onNotify={showToast}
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
                    <span className="home-highlight">{collegeShort}</span> Hub
                  </h2>
                  <div className="home-identity-strip home-panel-chips">
                    <span className="id-chip">
                      <Icon name="sparkles" />
                      <span>Community &amp; Roadmap</span>
                    </span>
                  </div>
                </div>
                <button type="button" className="home-back-chip" onClick={() => openTab('home')}>
                  <Icon name="chevronLeft" />
                  <span>Home</span>
                </button>
              </div>

              <div className="home-panel-grid">
                {FUTURE_MENU_ITEMS.map((item) => (
                  <div
                    key={item.id}
                    className={`bento-card future-hub-card ${focusedHubId === item.id ? 'highlighted' : ''}`}
                  >
                    <div className="home-section-head">
                      <span className={`home-tile-icon tone-${item.tone}`}>
                        <Icon name={item.icon} />
                      </span>
                      <span className="campus-pill warn">Coming Soon</span>
                    </div>
                    <h3>{item.label}</h3>
                    <p className="campus-subtext">{item.desc}</p>
                  </div>
                ))}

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
                    className="pill-btn primary compact"
                    onClick={() => openTab('profile')}
                  >
                    <Icon name="user" />
                    <span>View Profile</span>
                  </button>
                </div>

                <div className="bento-card">
                  <span className="bento-eyebrow">CAMPUS SNAPSHOT</span>
                  <div className="community-photo-box">
                    <img src={campusArt} alt={`${collegeShort} campus`} />
                  </div>
                  <p className="community-note">
                    Peers in <strong>{branchShort}</strong> at <strong>{collegeShort}</strong> will connect here soon.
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
                stats={
                  faculty
                    ? {
                        primaryValue: facultyStats.subjectCount,
                        primaryLabel: 'Subjects',
                        secondaryValue: facultyStats.sessionCount,
                        secondaryLabel: 'Sessions',
                      }
                    : {
                        primaryValue: `${summaryStats.percent}%`,
                        primaryLabel: 'Attendance',
                        secondaryValue: summaryStats.present,
                        secondaryLabel: 'Attended',
                      }
                }
                onNavigateTab={openTab}
                onProfileUpdated={handleProfileUpdated}
                onNotify={showToast}
                onSignOut={onSignOut}
              />
          )}
            </>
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
                <span className="bottom-nav-icon" aria-hidden="true">
                  <Icon name={item.icon} />
                </span>
                <span>{item.label}</span>
              </button>
            )
          })}
        </nav>
      </div>
      <StatusSnackbar toast={toast} onDismiss={dismissToast} />
    </div>
  )
}
