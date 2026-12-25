import { useState } from 'react'
import { Icon } from '../../../components/Icon'

import { loginWithEmail } from '../services/accountApi'

export function EmailLogin({ onLogin }) {
  const [expanded, setExpanded] = useState(true)
  const [visible, setVisible] = useState(false)
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  async function submit(event) {
    event.preventDefault()
    if (busy) return
    const fields = new FormData(event.currentTarget)
    setBusy(true)
    setMessage('')
    try {
      const result = await loginWithEmail({ email: fields.get('email'), password: fields.get('password') })
      onLogin(result)
    } catch (error) { setMessage(error.message) }
    finally { setBusy(false) }
  }
  return <>
    <button className="text-action disclosure" aria-expanded={expanded} aria-controls="email-panel" onClick={() => setExpanded(!expanded)}>
      Log in with Email &amp; Password <Icon name="chevron"/>
    </button>
    <div className="reveal" id="email-panel" data-open={expanded} inert={!expanded}>
      <div><form className="email-form" onSubmit={submit}>
        {busy && <div className="auth-async-track" aria-hidden="true"><span className="auth-async-bar" /></div>}
        <div className="field"><Icon name="mail"/><input name="email" type="email" aria-label="Email" placeholder="Email" autoComplete="username" required/></div>
        <div className="field"><Icon name="lock"/><input name="password" type={visible ? 'text' : 'password'} aria-label="Password" placeholder="Password" autoComplete="current-password" required/>
          <button className="eye" type="button" aria-label={visible ? 'Hide password' : 'Show password'} aria-pressed={visible} onClick={() => setVisible(!visible)}><Icon name={visible ? 'eyeOff' : 'eye'}/></button>
        </div>
        <button className="text-action forgot" type="button" onClick={() => setMessage('If you use Google, recover your password through Google. Email password reset is unavailable.')}>Forgot password?</button>
        <button className="action primary" disabled={busy}>
          {busy && <span className="auth-spinner" aria-hidden="true" />}
          {busy ? 'Signing in...' : 'Log In'}
        </button>
        {message && <p className="notice" role="status">{message}</p>}
      </form></div>
    </div>
  </>
}

