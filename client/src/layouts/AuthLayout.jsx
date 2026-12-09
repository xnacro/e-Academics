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
        <path d="M2 15h44" stroke="rgba(255,255,255,0.45)" strokeWidth="1.2"/>
      </svg>
    </span>
    <span className="folder-label">{label}</span>
  </Tag>
}

export function AuthLayout({ mode = 'login', children }) {
  const [showCampusPeek, setShowCampusPeek] = useState(false)

  return <main className="auth-stage">
    <div className="os-window">
      <header className="window-bar">
        <div className="traffic-lights" aria-hidden="true">
          <span className="dot red"/>
          <span className="dot yellow"/>
          <span className="dot green"/>
        </div>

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

        <div className="window-badge" aria-hidden="true">
          <span className="live-dot"/>BEU Portal
        </div>
      </header>

      <div className="auth-layout">
        <section className="campus-showcase" aria-label="E-Academics overview">
          <div className="showcase-center">
            <div className="role-pill">
              <span className="live-dot" aria-hidden="true"/>
              <span>Digital Campus Workspace</span>
            </div>

            <h1 className="hero-title">
              <span className="word-reveal word-1">E-Academics</span>
              <span className="word-reveal word-2">
                <span className="highlight-wrap">Campus Hub</span>
              </span>
            </h1>

            <p className="hero-pitch">
              Track attendance, stay ahead of today’s classes, and connect across your engineering campus in one fast workspace.
            </p>

            {showCampusPeek && <div className="campus-peek" role="region" aria-label="Supported campuses">
              <strong>Active Campuses</strong>
              <span>Government Engineering College, Jamui • MIT Muzaffarpur</span>
            </div>}
          </div>

          <div className="polaroid-stage" aria-hidden="true">
            <figure className="polaroid-card card-campus">
              <span className="tape tape-top"/>
              <img src={campusPhoto} alt=""/>
              <figcaption>GEC Jamui &amp; BEU ✨</figcaption>
            </figure>

            <div className="polaroid-card card-attendance">
              <span className="mini-card-tag">This Week</span>
              <strong>78% Attendance</strong>
              <small>14 Present • 4 Absent</small>
            </div>

            <div className="polaroid-card card-class">
              <span className="mini-status">● Ongoing</span>
              <strong>Web Development</strong>
              <small>10:00 AM • Room B-204</small>
            </div>

            <div className="polaroid-card card-branch">
              <Icon name="cap"/>
              <div>
                <strong>7+ Branches</strong>
                <small>CSE (AI &amp; ML), IoT, Civil…</small>
              </div>
            </div>
          </div>
        </section>

        <section className="auth-sheet" aria-label="Account access">
          <div className="auth-content">{children}</div>
        </section>
      </div>
    </div>
  </main>
}
