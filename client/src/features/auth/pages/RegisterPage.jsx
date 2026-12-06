import { GoogleButton } from '../components/GoogleButton'
import { SignupProgress } from '../components/SignupProgress'

export function RegisterPage({ verify }) {
  return <><SignupProgress step={verify ? 1 : 0}/>
    <div className="screen flow" key={verify}>
      <h2>{verify ? 'Verify with Google' : 'Create your account'}</h2>
      <p>{verify ? 'Choose your Google account to verify your email and finish setting up E-Academics.' : 'Connect your Google account to create your campus profile.'}</p>
      {verify ? <GoogleButton intent="register"/> : <a className="action primary" href="#verify">Get started</a>}
      <a className="text-action" href={verify ? '#register' : '#login'}>{verify ? 'Back' : 'Back to login'}</a>
    </div>
  </>
}
