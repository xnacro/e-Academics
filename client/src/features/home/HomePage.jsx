import { useMemo, useState } from 'react'
import campusArt from '../../assets/campus.png'
import { Icon } from '../../components/Icon'
import { AvatarPreview } from '../auth/components/AvatarPreview'
import { formatBranchShort, formatCollegeShort } from '../auth/data/campusOptions'
import { ProfileTab } from './ProfileTab'
import './home.css'

const FEATURE_TILES = [
  { id: 'attendance', label: 'Attendance', icon: 'calendarCheck', tab: 'academic' },
  { id: 'courses', label: 'Courses', icon: 'book', tab: 'academic' },
  { id: 'academic', label: 'Academic', icon: 'barChart', tab: 'academic' },
  { id: 'exam', label: 'Exam', icon: 'clipboard', tab: 'academic' },
  { id: 'more', label: 'More', icon: 'grid', tab: 'profile' },
]

const CLASSES_TODAY = [
  {
    id: 'web-dev',
    title: 'Web Development',
    time: '10:00 AM – 11:00 AM',
    room: 'Room B-204',
    status: 'Ongoing',
    tone: 'blue',
    icon: 'code',
  },
  {
    id: 'dbms',
    title: 'Database Management',
    time: '11:15 AM – 12:15 PM',
    room: 'Room B-205',
    status: 'Next',
    tone: 'purple',
    icon: 'database',
  },
]

const QUICK_ACTIONS = [
  { id: 'assignments', label: 'Assignments', icon: 'fileText', tone: 'blue', target: 'academic' },
  { id: 'timetable', label: 'Timetable', icon: 'calendar', tone: 'green', target: 'calendar' },
  { id: 'resources', label: 'Resources', icon: 'layers', tone: 'orange', target: 'academic' },
  { id: 'notices', label: 'Notices', icon: 'bell', tone: 'purple', target: 'community' },
]

const NAV_ITEMS = [
  { id: 'home', label: 'Home', icon: 'home' },
  { id: 'academic', label: 'Academic', icon: 'cap' },
  { id: 'calendar', label: 'Calendar', icon: 'calendar' },
  { id: 'community', label: 'Community', icon: 'users' },
  { id: 'profile', label: 'Profile', icon: 'user' },
]

const ATTENDANCE_SUMMARY = { present: 14, absent: 4, percent: 78 }
const RING_RADIUS = 30
const RING_CIRCUMFERENCE = 2 * Math.PI * RING_RADIUS

function greetingForHour(hour) {
  if (hour < 12) return 'Good Morning,'
  if (hour < 17) return 'Good Afternoon,'
  return 'Good Evening,'
}

function extractFirstName(displayName) {
  const trimmed = (displayName || '').trim()
  if (!trimmed) return 'Student'
  return trimmed.split(/\s+/)[0]
}

export function HomePage({ token, profile, onProfileUpdated, onSignOut }) {
  const [tab, setTab] = useState('home')
  const [academicFocus, setAcademicFocus] = useState('attendance')
  const [showAlerts, setShowAlerts] = useState(false)
  const [unreadAlert, setUnreadAlert] = useState(true)

  const greeting = useMemo(() => greetingForHour(new Date().getHours()), [])
  const firstName = extractFirstName(profile.displayName)
  const collegeShort = formatCollegeShort(profile.collegeName)
  const branchShort = formatBranchShort(profile.branch)
  const subtitle = profile.headline
    || [branchShort, profile.username ? `@${profile.username}` : ''].filter(Boolean).join(' • ')
    || 'Welcome to E-Academics'

  const dashOffset = RING_CIRCUMFERENCE * (1 - ATTENDANCE_SUMMARY.percent / 100)

  function openSection(nextTab, subFocus) {
    if (subFocus) setAcademicFocus(subFocus)
    setShowAlerts(false)
    setTab(nextTab)
  }

  return <div className="home-shell">
    <header className="home-topbar">
      <div className="home-topbar-inner">
        <button type="button" className="brand-lockup" onClick={() => openSection('home')}>
          <span className="brand-cap"><Icon name="cap"/></span>
          <span className="brand-copy">
            <strong>E-Academics</strong>
            <small>{collegeShort}</small>
          </span>
        </button>

        <nav className="desktop-nav" aria-label="Primary navigation">
          {NAV_ITEMS.map(item => (
            <button
              key={item.id}
              type="button"
              className="desktop-nav-btn"
              data-active={tab === item.id}
              onClick={() => openSection(item.id)}
            >
              <Icon name={item.icon}/>
              <span>{item.label}</span>
            </button>
          ))}
        </nav>

        <div className="topbar-actions">
          <button
            type="button"
            className="icon-circle-btn"
            aria-label="Notifications"
            aria-expanded={showAlerts}
            onClick={() => { setShowAlerts(v => !v); setUnreadAlert(false) }}
          >
            <Icon name="bell"/>
            {unreadAlert && <span className="unread-dot" aria-hidden="true"/>}
          </button>

          <button
            type="button"
            className="avatar-btn"
            aria-label="Open profile"
            onClick={() => openSection('profile')}
          >
            <AvatarPreview
              avatarUrl={profile.avatarUrl}
              displayName={profile.displayName}
              tone={profile.avatarTone ?? 0}
              size="sm"
            />
          </button>
        </div>
      </div>

      {showAlerts && <div className="alerts-popover" role="region" aria-label="Campus notifications">
        <div className="alerts-head">
          <strong>Notifications</strong>
          <button type="button" className="text-mini" onClick={() => setShowAlerts(false)}>Close</button>
        </div>
        <ul className="alerts-list">
          <li>
            <strong>Welcome, {firstName}!</strong>
            <span>Your profile at {collegeShort} is active{profile.username ? ` as @${profile.username}` : ''}.</span>
          </li>
          <li>
            <strong>Weekly attendance</strong>
            <span>Currently at {ATTENDANCE_SUMMARY.percent}% ({ATTENDANCE_SUMMARY.present} present, {ATTENDANCE_SUMMARY.absent} absent).</span>
          </li>
        </ul>
      </div>}
    </header>

    <main className="home-main">
      {tab === 'home' && <div className="home-dashboard">
        <section className="hero-banner" aria-label="Welcome greeting">
          <div className="hero-copy">
            <h1>
              <span>{greeting}</span>
              <span className="hero-name">{firstName} <span aria-hidden="true">👋</span></span>
            </h1>
            <p className="hero-sub">{subtitle}</p>
          </div>
          <div className="hero-art" aria-hidden="true">
            <img src={campusArt} alt=""/>
          </div>
        </section>

        <section className="feature-strip" aria-label="Campus modules">
          {FEATURE_TILES.map(tile => (
            <button
              key={tile.id}
              type="button"
              className="feature-tile"
              onClick={() => openSection(tile.tab, tile.id)}
            >
              <span className="feature-tile-icon"><Icon name={tile.icon}/></span>
              <span>{tile.label}</span>
            </button>
          ))}
        </section>

        <div className="dashboard-grid">
          <button
            type="button"
            className="attendance-card"
            onClick={() => openSection('academic', 'attendance')}
          >
            <div className="attendance-left">
              <span className="attendance-badge-icon"><Icon name="calendarCheck"/></span>
              <div className="attendance-text">
                <span className="attendance-eyebrow">This Week</span>
                <strong>Attendance</strong>
                <span className="attendance-stats">
                  <span>Present: {ATTENDANCE_SUMMARY.present}</span>
                  <span>Absent: {ATTENDANCE_SUMMARY.absent}</span>
                </span>
              </div>
            </div>

            <div className="attendance-divider" aria-hidden="true"/>

            <div className="attendance-right">
              <div className="ring-wrap" aria-label={`${ATTENDANCE_SUMMARY.percent}% attendance`}>
                <svg viewBox="0 0 76 76" className="ring-svg">
                  <circle className="ring-track" cx="38" cy="38" r={RING_RADIUS}/>
                  <circle
                    className="ring-fill"
                    cx="38"
                    cy="38"
                    r={RING_RADIUS}
                    strokeDasharray={RING_CIRCUMFERENCE}
                    strokeDashoffset={dashOffset}
                  />
                </svg>
                <span className="ring-value">{ATTENDANCE_SUMMARY.percent}%</span>
              </div>
              <span className="attendance-arrow" aria-hidden="true"><Icon name="chevronRight"/></span>
            </div>
          </button>

          <section className="dash-card classes-card" aria-label="Today's classes">
            <div className="card-head">
              <h2>Today’s Classes</h2>
              <button type="button" className="link-action" onClick={() => openSection('calendar')}>
                View Timetable <Icon name="arrow"/>
              </button>
            </div>

            <ul className="timeline-list">
              {CLASSES_TODAY.map(item => (
                <li key={item.id} className="timeline-item">
                  <span className="timeline-dot" aria-hidden="true"/>
                  <span className={`class-icon tone-${item.tone}`} aria-hidden="true">
                    <Icon name={item.icon}/>
                  </span>
                  <div className="class-info">
                    <strong>{item.title}</strong>
                    <small>{item.time} • {item.room}</small>
                  </div>
                  <span className={`status-chip ${item.status === 'Ongoing' ? 'ongoing' : 'next'}`}>
                    {item.status === 'Ongoing' ? '• Ongoing' : 'Next'}
                  </span>
                </li>
              ))}
            </ul>
          </section>
        </div>

        <section className="quick-actions-section" aria-label="Quick actions">
          <h2>Quick Actions</h2>
          <div className="quick-actions-grid">
            {QUICK_ACTIONS.map(action => (
              <button
                key={action.id}
                type="button"
                className={`quick-pill quick-${action.tone}`}
                onClick={() => openSection(action.target, action.id)}
              >
                <span className="quick-pill-icon"><Icon name={action.icon}/></span>
                <span className="quick-pill-label">{action.label}</span>
                <Icon name="chevronRight"/>
              </button>
            ))}
          </div>
        </section>
      </div>}

      {tab === 'academic' && <section className="home-panel" aria-label="Academic overview">
        <div className="dash-card">
          <div className="card-head">
            <h2>Academic Overview</h2>
            <span className="mini-pill ok">{branchShort || 'Active Semester'}</span>
          </div>
          <p className="panel-sub">
            {collegeShort} • Focused on <strong>{academicFocus}</strong>. Subject-wise attendance and course modules will sync here as academic APIs are connected.
          </p>
          <div className="mini-metric-grid">
            <div className="mini-metric">
              <span>Weekly Attendance</span>
              <strong>{ATTENDANCE_SUMMARY.percent}%</strong>
              <small>{ATTENDANCE_SUMMARY.present} Present / {ATTENDANCE_SUMMARY.absent} Absent</small>
            </div>
            <div className="mini-metric">
              <span>Active Courses</span>
              <strong>{CLASSES_TODAY.length} Today</strong>
              <small>Web Development, DBMS</small>
            </div>
          </div>
        </div>
      </section>}

      {tab === 'calendar' && <section className="home-panel" aria-label="Timetable and calendar">
        <div className="dash-card">
          <div className="card-head">
            <h2>Class Timetable</h2>
            <span className="mini-pill">{collegeShort}</span>
          </div>
          <p className="panel-sub">Today’s schedule for {profile.displayName || 'your account'}:</p>
          <ul className="timeline-list">
            {CLASSES_TODAY.map(item => (
              <li key={item.id} className="timeline-item">
                <span className="timeline-dot" aria-hidden="true"/>
                <span className={`class-icon tone-${item.tone}`} aria-hidden="true"><Icon name={item.icon}/></span>
                <div className="class-info">
                  <strong>{item.title}</strong>
                  <small>{item.time} • {item.room}</small>
                </div>
                <span className={`status-chip ${item.status === 'Ongoing' ? 'ongoing' : 'next'}`}>
                  {item.status === 'Ongoing' ? '• Ongoing' : 'Next'}
                </span>
              </li>
            ))}
          </ul>
        </div>
      </section>}

      {tab === 'community' && <section className="home-panel" aria-label="Campus community">
        <div className="dash-card">
          <div className="card-head">
            <h2>Campus Community &amp; Notices</h2>
            <span className="mini-pill">{collegeShort}</span>
          </div>
          <p className="panel-sub">
            Connect with peers from <strong>{profile.collegeName || 'your campus'}</strong>
            {profile.branch ? ` (${branchShort})` : ''}. Campus announcements, clubs, and peer directories will appear here.
          </p>
        </div>
      </section>}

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
      {NAV_ITEMS.map(item => (
        <button
          key={item.id}
          type="button"
          className="bottom-nav-btn"
          data-active={tab === item.id}
          onClick={() => openSection(item.id)}
        >
          <Icon name={item.icon}/>
          <span>{item.label}</span>
        </button>
      ))}
    </nav>
  </div>
}
