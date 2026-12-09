import { useMemo, useState } from 'react'
import campusArt from '../../assets/campus.png'
import { Icon } from '../../components/Icon'
import { AvatarPreview } from '../auth/components/AvatarPreview'
import { formatBranchShort, formatCollegeShort } from '../auth/data/campusOptions'
import { ProfileTab } from './ProfileTab'
import './home.css'

const FEATURE_TILES = [
  { id: 'attendance', label: 'Attendance', icon: 'calendarCheck', tab: 'academic', tone: 'blue' },
  { id: 'courses', label: 'Courses', icon: 'book', tab: 'academic', tone: 'amber' },
  { id: 'academic', label: 'Academic', icon: 'barChart', tab: 'academic', tone: 'mint' },
  { id: 'exam', label: 'Exam', icon: 'clipboard', tab: 'calendar', tone: 'purple' },
  { id: 'more', label: 'More', icon: 'grid', tab: 'profile', tone: 'pink' },
]

const CLASSES_TODAY = [
  {
    id: 'web-dev',
    title: 'Web Development',
    time: '10:00 AM - 11:00 AM',
    room: 'Room B-204',
    status: 'Ongoing',
    statusType: 'ongoing',
    tone: 'blue',
    icon: 'code',
  },
  {
    id: 'dbms',
    title: 'Database Management',
    time: '11:15 AM - 12:15 PM',
    room: 'Room B-205',
    status: 'Next',
    statusType: 'next',
    tone: 'purple',
    icon: 'database',
  },
]

const QUICK_ACTIONS = [
  { id: 'assignments', label: 'Assignments', icon: 'fileText', tone: 'blue', tab: 'academic' },
  { id: 'timetable', label: 'Timetable', icon: 'calendar', tone: 'green', tab: 'calendar' },
  { id: 'resources', label: 'Resources', icon: 'layers', tone: 'amber', tab: 'academic' },
  { id: 'notices', label: 'Notices', icon: 'bell', tone: 'purple', tab: 'community' },
]

const NAV_ITEMS = [
  { id: 'home', label: 'Home', icon: 'home', dot: 'blue' },
  { id: 'academic', label: 'Academic', icon: 'cap', dot: 'amber' },
  { id: 'calendar', label: 'Calendar', icon: 'calendar', dot: 'mint' },
  { id: 'community', label: 'Community', icon: 'users', dot: 'purple' },
  { id: 'profile', label: 'Profile', icon: 'user', dot: 'pink' },
]

const SAMPLE_COURSES = [
  { id: 'web-dev', code: 'CS-501', name: 'Web Development', room: 'Room B-204', attendance: 82, tone: 'blue' },
  { id: 'dbms', code: 'CS-503', name: 'Database Management', room: 'Room B-205', attendance: 76, tone: 'purple' },
  { id: 'networks', code: 'CS-505', name: 'Computer Networks', room: 'Lab C-102', attendance: 75, tone: 'amber' },
]

const ATTENDANCE_SUMMARY = { present: 14, absent: 4, percent: 78 }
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

export function HomePage({ token, profile, onProfileUpdated, onSignOut }) {
  const [navState, setNavState] = useState({ history: ['home'], index: 0 })
  const [alertsOpen, setAlertsOpen] = useState(false)
  const [replayKey, setReplayKey] = useState(0)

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
    () => formatBranchShort(profile?.branch) || 'B.Tech Student',
    [profile?.branch],
  )
  const subtitle = profile?.headline || (profile?.username ? `${branchShort} • @${profile.username}` : branchShort)
  const ringOffset = RING_CIRCUMFERENCE * (1 - ATTENDANCE_SUMMARY.percent / 100)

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
              aria-label="Refresh workspace animation"
              title="Refresh view"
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
              <span className="notif-badge" aria-hidden="true" />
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
            <div className="alert-row">
              <span className="alert-dot blue" />
              <div>
                <p>Web Development is active now in Room B-204.</p>
                <span>Sample schedule</span>
              </div>
            </div>
            {!profile?.emailVerified && (
              <div className="alert-row">
                <span className="alert-dot amber" />
                <div>
                  <p>Email verification is pending for your account.</p>
                  <span>Account check</span>
                </div>
              </div>
            )}
            <div className="alert-row">
              <span className="alert-dot green" />
              <div>
                <p>Signed in as @{profile?.username || 'student'} ({collegeShort}).</p>
                <span>Account synced</span>
              </div>
            </div>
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
                    {profile?.username && (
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
                    <span>{profile?.username ? `@${profile.username}` : branchShort}</span>
                  </div>
                </button>
              </section>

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
                      <span className="att-eyebrow">THIS WEEK</span>
                      <h2>Attendance</h2>
                      <div className="att-metrics">
                        <span className="att-stat">Present: {ATTENDANCE_SUMMARY.present}</span>
                        <span className="att-stat muted">Absent: {ATTENDANCE_SUMMARY.absent}</span>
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
                        <span className="att-ring-value">{ATTENDANCE_SUMMARY.percent}%</span>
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
                      {CLASSES_TODAY.map((item) => (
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
                      ))}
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
                          <span className={`pass-verify ${profile?.emailVerified ? 'ok' : ''}`}>
                            {profile?.emailVerified ? 'Verified' : 'Unverified'}
                          </span>
                        </div>
                        <p className="pass-line">{profile?.email || 'No email synced'}</p>
                        <p className="pass-subline">
                          {profile?.phoneNumber || 'Phone not added'} • {branchShort}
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
                    <span className="home-highlight">Academic</span> Overview
                  </h2>
                  <p>
                    {branchShort} • {collegeShort} • Sample coursework metrics alongside your synced department details
                  </p>
                </div>
                <button type="button" className="home-back-chip" onClick={() => openTab('home')}>
                  <Icon name="chevronLeft" />
                  <span>Home</span>
                </button>
              </div>

              <div className="home-panel-grid">
                <div className="bento-card dark-card">
                  <span className="bento-eyebrow">WEEKLY TRACKER</span>
                  <div className="bento-stat-big">{ATTENDANCE_SUMMARY.percent}%</div>
                  <p className="bento-muted-light">
                    Sample preview: {ATTENDANCE_SUMMARY.present} sessions attended, {ATTENDANCE_SUMMARY.absent} missed.
                  </p>
                </div>

                <div className="bento-card">
                  <span className="bento-eyebrow">ENROLLED RECORD</span>
                  <h3>{profile?.displayName || firstName}</h3>
                  <div className="bento-kv-list">
                    <div>
                      <span>College</span>
                      <strong>{profile?.collegeName || 'Not set'}</strong>
                    </div>
                    <div>
                      <span>Branch</span>
                      <strong>{profile?.branch || 'Not set'}</strong>
                    </div>
                    <div>
                      <span>Handle</span>
                      <strong>@{profile?.username || 'unset'}</strong>
                    </div>
                  </div>
                </div>
              </div>

              <div className="bento-card">
                <div className="home-section-head">
                  <h3>Active Subjects (Sample Preview)</h3>
                </div>
                <div className="course-progress-list">
                  {SAMPLE_COURSES.map((course) => (
                    <div key={course.id} className="course-progress-row">
                      <div className="course-progress-meta">
                        <strong>{course.name}</strong>
                        <span>{course.code} • {course.room}</span>
                      </div>
                      <div className="course-bar-wrap">
                        <div className="course-bar">
                          <span
                            className={`course-fill tone-${course.tone}`}
                            style={{ width: `${course.attendance}%` }}
                          />
                        </div>
                        <strong>{course.attendance}%</strong>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            </section>
          )}

          {tab === 'calendar' && (
            <section className="home-panel">
              <div className="home-panel-head">
                <div>
                  <h2>
                    <span className="home-highlight">Timetable</span> &amp; Schedule
                  </h2>
                  <p>Daily session schedule preview for {branchShort}</p>
                </div>
                <button type="button" className="home-back-chip" onClick={() => openTab('home')}>
                  <Icon name="chevronLeft" />
                  <span>Home</span>
                </button>
              </div>

              <div className="home-classes-card">
                <div className="home-classes-list">
                  {CLASSES_TODAY.map((item) => (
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
                  ))}
                </div>
              </div>
            </section>
          )}

          {tab === 'community' && (
            <section className="home-panel">
              <div className="home-panel-head">
                <div>
                  <h2>
                    <span className="home-highlight">{collegeShort}</span> Community
                  </h2>
                  <p>Your campus identity card and peer notice board</p>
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
