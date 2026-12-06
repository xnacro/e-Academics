import { GoogleButton } from '../components/GoogleButton'
import { SignupProgress } from '../components/SignupProgress'

export function SessionPage({ session, onDismiss }) {
  const { status, intent } = session
  return <div className="screen flow" aria-live="polite">
    {intent === 'register' && <SignupProgress step={status === 'ready' ? 2 : 1}/>}
    {status === 'pending' && <p>Finishing your sign-in…</p>}
    {status === 'ready' && <><h2>Your account is ready</h2><p>You’re signed in to E-Academics.</p><button className="action primary" onClick={onDismiss}>Sign out</button></>}
    {status === 'retry' && <><h2>Sign-in incomplete</h2><p>We couldn’t finish this sign-in. Try again with Google.</p><GoogleButton intent={intent}/><button className="text-action" onClick={onDismiss}>Back to login</button></>}
  </div>
}
