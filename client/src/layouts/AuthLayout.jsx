import { useState } from 'react'
import campusPhoto from '../assets/campus.png'
import { Icon } from '../components/Icon'
import './AuthLayout.css'

function FolderTab({ color, label, active, href, onClick }) {
  const Tag = href ? 'a' : 'button'
  return <Tag
    className={`folder-tab folder-${color}`}
    data-active={active}
    href={href}
    type={href ? undefined : 'button'}
    onClick={onClick}
  >
    <span className="folder-svg" aria-hidden="true">
      <svg viewBox="0 0 48 38" fill="none">
        <path d="M4 8a4 4 0 0 1 4-4h10.5l4 4H40a4 4 0 0 1 4 4v4H4V8Z" className="folder-back"/>
        <rect x="2" y="10" width="44" height="24" rx="5" className="folder-front"/>
        <path d="M2 15h44" stroke="rgba(255,255,255,0.5)" strokeWidth="1.2"/>
      </svg>
    </span>
    <span className="folder-label">{label}</span>
  </Tag>
}

function SplitLetters({ text, startDelay = 0 }) {
  return <span className="split-word" aria-label={text}>
    {text.split('').map((char, index) => (
      <span
        key={`${char}-${index}`}
        className="split-char"
        aria-hidden="true"
        style={{ '--delay': `${startDelay + index * 18}ms` }}
      >
        {char === ' ' ? '\u00A0' : char}
      </span>
    ))}
  </span>
}

export function AuthLayout({ mode = 'login', children }) {
  const [showCampusPeek, setShowCampusPeek] = useState(false)
  const isLogin = mode === 'login'
  const addressPath = showCampusPeek
    ? 'e-academics.com/campuses'
    : mode === 'register'
      ? 'e-academics.com/register'
      : 'e-academics.com/login'

  return <main className="auth-stage">
    <div className="os-window" data-mode={mode}>
      <header className="window-bar">
        <div className="window-controls-left">
          <div className="traffic-lights" aria-hidden="true">
            <span className="dot red"/>
            <span className="dot yellow"/>
            <span className="dot green"/>
          </div>

          <div className="nav-arrows">
            <button
              type="button"
              className="nav-arrow-btn"
              aria-label="Back to login"
              disabled={!showCampusPeek && mode === 'login'}
              onClick={() => {
                if (showCampusPeek) setShowCampusPeek(false)
                else window.location.hash = 'login'
              }}
            >
              <Icon name="chevronLeft"/>
            </button>
            <button
              type="button"
              className="nav-arrow-btn"
              aria-label="Go to sign up"
              disabled={!showCampusPeek && mode === 'register'}
              onClick={() => {
                setShowCampusPeek(false)
                window.location.hash = 'register'
              }}
            >
              <Icon name="chevronRight"/>
            </button>
          </div>
        </div>

        <div className="url-bar" aria-label="Workspace address">
          <Icon name="search"/>
          <span key={addressPath} className="url-text">{addressPath}</span>
          <Icon name="refresh"/>
        </div>

        <div className="bar-spacer" aria-hidden="true"/>
      </header>

      <div className="workspace-stage">
        {/* Left & Right Symmetrical Floating Polaroid Wings (inspired by the video) */}
        <div className="wings-layer" aria-hidden="true">
          <figure className="polaroid p-left-top">
            <span className="tape"/>
            <img src={campusPhoto} alt=""/>
            <figcaption>GEC Jamui ✨</figcaption>
          </figure>

          <div className="polaroid p-left-mid">
            <span className="p-tag blue">This Week</span>
            <div className="p-stat-row">
              <strong>78%</strong>
              <span>Attendance</span>
            </div>
            <small>14 Present • 4 Absent</small>
          </div>

          <div className="polaroid p-left-bot">
            <span className="p-icon-badge amber"><Icon name="cap"/></span>
            <div>
              <strong>BEU Campuses</strong>
              <small>Jamui &amp; MIT Muzaffarpur</small>
            </div>
          </div>

          <div className="polaroid p-right-top">
            <span className="p-status">● Ongoing</span>
            <strong>Web Development</strong>
            <small>10:00 AM • Room B-204</small>
          </div>

          <figure className="polaroid p-right-mid">
            <span className="tape"/>
            <div className="p-preview-mini">
              <div className="p-mini-bar">
                <span className="p-mini-pill">Database Mgmt</span>
                <span className="p-mini-next">Next</span>
              </div>
              <small>11:15 AM • Room B-205</small>
            </div>
            <figcaption>Daily Timetable 📅</figcaption>
          </figure>

          <div className="polaroid p-right-bot">
            <span className="p-icon-badge purple"><Icon name="book"/></span>
            <div>
              <strong>7+ Branches</strong>
              <small>CSE (AI &amp; ML), IoT, Civil…</small>
            </div>
          </div>
        </div>

        {/* Centered Editorial Hero + Auth Card */}
        <div className="center-stage">
          <nav className="folder-nav" aria-label="Workspace navigation">
            <FolderTab
              color="pink"
              label="Login"
              href="#login"
              active={!showCampusPeek && mode === 'login'}
              onClick={() => setShowCampusPeek(false)}
            />
            <FolderTab
              color="blue"
              label="Sign Up"
              href="#register"
              active={!showCampusPeek && mode === 'register'}
              onClick={() => setShowCampusPeek(false)}
            />
            <FolderTab
              color="amber"
              label="Campus"
              active={showCampusPeek}
              onClick={() => setShowCampusPeek(v => !v)}
            />
          </nav>

          {isLogin ? (
            <header className="editorial-hero">
              <h1 className="editorial-title">
                <span className="title-line line-1">
                  <SplitLetters text="e-Academics" startDelay={200}/>
                </span>
                <span className="title-line line-2">
                  <span className="highlight-block">
                    <SplitLetters text="Campus" startDelay={340}/>
                  </span>
                </span>
              </h1>

              <p className="editorial-pitch">
                Your campus, your academics. All in one place.
              </p>

              {showCampusPeek && <div className="campus-peek" role="region" aria-label="Supported campuses">
                <strong>Supported Campuses</strong>
                <span>Government Engineering College, Jamui • Muzaffarpur Institute of Technology, Muzaffarpur</span>
              </div>}
            </header>
          ) : (
            showCampusPeek && <div className="campus-peek" role="region" aria-label="Supported campuses">
              <strong>Supported Campuses</strong>
              <span>Government Engineering College, Jamui • Muzaffarpur Institute of Technology, Muzaffarpur</span>
            </div>
          )}

          <section className="auth-card" aria-label="Account access">
            <div className="auth-content">{children}</div>
          </section>
        </div>
      </div>
    </div>
  </main>
}
