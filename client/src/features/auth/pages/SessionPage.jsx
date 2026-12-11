import { Icon } from '../../../components/Icon'
import { AvatarPreview } from '../components/AvatarPreview'
import { GoogleButton } from '../components/GoogleButton'
import { SignupProgress } from '../components/SignupProgress'
import { WorkspaceLoader } from '../components/WorkspaceLoader'

export function SessionPage({ session, onRetryProfile, onDismiss }) {
  const { status, intent, profile } = session
  const inSignup = intent === 'register'
  const content = <div className="screen flow" aria-live="polite">
    {status === 'pending' && (
      <WorkspaceLoader
        title="Finishing your Google sign-in…"
        detail={
          inSignup
            ? 'Checking your Google account to continue registration.'
            : 'Verifying your Google account and loading your workspace.'
        }
      />
    )}
    {status === 'profile-error' && <>
      <h2>Couldn’t load your account</h2>
      <p>Signed in with Google, but your profile is taking a moment to load. Please wait or refresh the page.</p>
      <button className="action primary" onClick={onRetryProfile}>Try again</button>
      <button className="text-action" onClick={onDismiss}>Back to login</button>
    </>}
    {(status === 'retry' || status === 'oauth-error') && <>
      <h2>Sign-in incomplete</h2>
      <p>{status === 'oauth-error' ? 'Google sign-in did not finish. Please try again.' : 'Sign-in took a little too long. Please wait a moment or refresh the page, then try again.'}</p>
      <GoogleButton intent={intent}/>
      <button className="text-action" onClick={onDismiss}>Back to login</button>
    </>}
    {status === 'ready' && <>
      <h2>{inSignup ? 'Your account is ready' : 'Welcome back'}</h2>
      <p>{inSignup ? 'Your account and campus profile have been created.' : 'You’re signed in to E-Academics.'}</p>

      {profile && <div className="summary-card">
        <div className="summary-top">
          <AvatarPreview
            avatarUrl={profile.avatarUrl}
            displayName={profile.displayName}
            tone={profile.avatarTone ?? 0}
            size="lg"
          />
          <div>
            <strong>{profile.displayName || 'E-Academics Member'}</strong>
            {profile.username && <span className="summary-handle">@{profile.username}</span>}
            {profile.headline && <p className="summary-headline">{profile.headline}</p>}
          </div>
        </div>
        <dl className="summary-list">
          {profile.email && <div><dt><Icon name="mail"/>Email</dt><dd>{profile.email}</dd></div>}
          {profile.phoneNumber && <div><dt><Icon name="phone"/>Mobile</dt><dd>{profile.phoneNumber}</dd></div>}
          {(profile.branch || profile.collegeName) && <div>
            <dt><Icon name="building"/>Campus</dt>
            <dd>{[profile.branch, profile.collegeName].filter(Boolean).join(' • ')}</dd>
          </div>}
        </dl>
      </div>}

      <button className="action primary" onClick={onDismiss}>Sign out</button>
    </>}
  </div>

  if (inSignup) {
    return <div className="signup">
      <SignupProgress step={status === 'ready' ? 3 : 0}/>
      {content}
    </div>
  }
  return content
}
