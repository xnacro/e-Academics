import { useEffect, useState } from 'react'
import { GoogleButton } from '../components/GoogleButton'
import { SignupProgress } from '../components/SignupProgress'
import { ProfileStep } from '../components/ProfileStep'
import { registerWithEmail, loadProfile, saveProfile } from '../services/accountApi'
import { Icon } from '../../../components/Icon'

export function RegisterPage({ route, googleToken, onReady, onCancel }) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [profile, setProfile] = useState(null)
  const [attempt, setAttempt] = useState(0)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const showProfile = Boolean(googleToken || (route === '#profile' && password))
  const showEmail = route === '#email' || (route === '#profile' && !password)
  useEffect(() => {
    if (!googleToken) return
    let active = true
    loadProfile(googleToken).then(data => { if (active) setProfile(data) })
      .catch(e => { if (active) setError(e.message) })
    return () => { active = false }
  }, [googleToken, attempt])

  async function finish(details) {
    if (busy) return
    setBusy(true)
    setError('')
    try {
      let token = googleToken
      if (token) await saveProfile(token, details)
      else ({ accessToken: token } = await registerWithEmail({ email, password }, details))
      onReady(token, 'register')
    } catch (e) { setError(e.message) }
    finally { setBusy(false) }
  }

  return <div className="signup"><SignupProgress step={showProfile ? 1 : 0}/>
    {showProfile ? (googleToken && !profile ?
      <div className="flow" role="status"><p>{error || 'Loading your profile…'}</p>
        {error && <button className="action primary" onClick={() => { setError(''); setAttempt(attempt + 1) }}>Try again</button>}
        <button className="text-action" onClick={onCancel}>Back to login</button></div>
      : <ProfileStep initial={profile || { email }} onSave={finish} busy={busy} error={error}
          onBack={() => { setError(''); if (googleToken) onCancel(); else window.location.hash = 'email' }}/>)
    : showEmail ? <form className="screen signup-form" onSubmit={e => { e.preventDefault(); setError(''); window.location.hash = 'profile' }}>
      <h2>Continue with email</h2><label>Email address<input type="email" autoComplete="email" required maxLength={320} value={email} onChange={e => setEmail(e.target.value)}/></label>
      <label>Password<input type="password" autoComplete="new-password" required minLength={12} maxLength={128} aria-describedby="password-help" value={password} onChange={e => setPassword(e.target.value)}/></label>
      <small id="password-help">Use at least 12 characters.</small>
      <button className="action primary">Continue<Icon name="arrow"/></button><a className="text-action" href="#register">Back</a>
    </form> : <div className="screen flow method-picker">
      <h2>Create your account</h2><p>How would you like to sign in?</p><GoogleButton intent="register"/>
      <a className="action email-choice" href="#email"><Icon name="mail"/>Continue with email</a>
      <a className="text-action" href="#login">Back to login</a>
    </div>}
  </div>
}

