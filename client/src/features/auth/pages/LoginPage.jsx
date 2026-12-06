import { EmailLogin } from '../components/EmailLogin'
import { GoogleButton } from '../components/GoogleButton'
import { Icon } from '../../../components/Icon'

export function LoginPage({ onLogin }) {
  return <div className="screen">
    <GoogleButton/><div className="divider">or</div><EmailLogin onLogin={onLogin}/>
    <footer className="join"><div className="divider"><Icon name="cap"/>New to E-Academics?</div>
      <a className="text-action" href="#register">Create your account <Icon name="arrow"/></a>
    </footer>
  </div>
}

