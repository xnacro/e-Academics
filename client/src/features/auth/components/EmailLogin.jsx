import { useState } from 'react'
import { Icon } from '../../../components/Icon'

export function EmailLogin() {
  const [expanded, setExpanded] = useState(true)
  const [visible, setVisible] = useState(false)
  const [message, setMessage] = useState('')
  function submit(event) {
    event.preventDefault()
    setMessage('Email login is unavailable. Use Google to sign in.')
  }
  return <>
    <button className="text-action disclosure" aria-expanded={expanded} aria-controls="email-panel" onClick={() => setExpanded(!expanded)}>
      Log in with Email &amp; Password <Icon name="chevron"/>
    </button>
    <div className="reveal" id="email-panel" data-open={expanded} inert={!expanded}>
      <div><form className="email-form" onSubmit={submit}>
        <div className="field"><Icon name="mail"/><input type="email" aria-label="Email" placeholder="Email" autoComplete="username" required/></div>
        <div className="field"><Icon name="lock"/><input type={visible ? 'text' : 'password'} aria-label="Password" placeholder="Password" autoComplete="current-password" required/>
          <button className="eye" type="button" aria-label={visible ? 'Hide password' : 'Show password'} aria-pressed={visible} onClick={() => setVisible(!visible)}><Icon name="eye"/></button>
        </div>
        <button className="text-action forgot" type="button" onClick={() => setMessage('If you use Google, recover your password through Google. Email password reset is unavailable.')}>Forgot password?</button>
        <button className="action primary">Log In</button>
        {message && <p className="notice" role="status">{message}</p>}
      </form></div>
    </div>
  </>
}
