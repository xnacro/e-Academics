import { EmailLogin } from '../components/EmailLogin'
import { GoogleButton } from '../components/GoogleButton'
import { Icon } from '../../../components/Icon'

const MODULE_DOCK = [
  { id: 'attendance', label: 'Attendance', icon: 'calendarCheck', tone: 'blue' },
  { id: 'timetable', label: 'Timetable', icon: 'calendar', tone: 'green' },
  { id: 'courses', label: 'Courses', icon: 'book', tone: 'amber' },
  { id: 'community', label: 'Campus', icon: 'users', tone: 'purple' },
]

export function LoginPage({ onLogin }) {
  return <div className="screen">
    <GoogleButton/><div className="divider">or</div><EmailLogin onLogin={onLogin}/>
    <footer className="join"><div className="divider"><Icon name="cap"/>New to E-Academics?</div>
      <a className="text-action" href="#register">Create your account <Icon name="arrow"/></a>
      <div className="module-dock" aria-label="Platform highlights">
        {MODULE_DOCK.map(item => (
          <span key={item.id} className={`dock-chip dock-${item.tone}`} title={item.label}>
            <Icon name={item.icon}/>
          </span>
        ))}
      </div>
    </footer>
  </div>
}

