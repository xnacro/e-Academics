import { useState } from 'react'
import { loginWithEmail } from '../../auth/services/accountApi'
import { googleSignInUrl, rememberIntent } from '../../auth/services/googleAuth'
import '../admin.css'

export const ADMIN_RETURN_KEY = 'eacademics.admin.return'

export function AdminLoginScreen({ onLogin }) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function handleSubmit(event) {
    event.preventDefault()
    setError('')
    setBusy(true)
    try {
      const auth = await loginWithEmail({ email: email.trim(), password })
      onLogin(auth)
    } catch (err) {
      setError(err.message || 'Sign in failed.')
    } finally {
      setBusy(false)
    }
  }

  function handleGoogle() {
    try {
      sessionStorage.setItem(ADMIN_RETURN_KEY, '1')
    } catch {
      // Ignore storage error
    }
    rememberIntent('login')
    window.location.assign(googleSignInUrl)
  }

  return (
    <div className="adm-login-wrap">
      <div className="adm-login-card">
        <h2 style={{ margin: '0 0 4px', fontSize: 18 }}>Admin Console Sign In</h2>
        <p className="adm-muted" style={{ margin: '0 0 16px' }}>
          Sign in with an administrator account to access e-Campus governance tools.
        </p>

        {error && (
          <div className="adm-alert adm-alert-error" role="alert">
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="adm-field" style={{ gap: 12 }}>
          <div className="adm-field">
            <label htmlFor="adm-email">Email</label>
            <input
              id="adm-email"
              className="adm-input"
              type="email"
              required
              autoComplete="username"
              placeholder="admin@example.com"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />
          </div>

          <div className="adm-field">
            <label htmlFor="adm-password">Password</label>
            <input
              id="adm-password"
              className="adm-input"
              type="password"
              required
              autoComplete="current-password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>

          <button className="adm-btn adm-btn-primary" type="submit" disabled={busy}>
            {busy ? 'Signing in...' : 'Sign In'}
          </button>
        </form>

        <div style={{ margin: '14px 0', borderTop: '1px solid #e2e8f0' }} />

        <div className="adm-row" style={{ justifyContent: 'space-between' }}>
          <button type="button" className="adm-btn" onClick={handleGoogle}>
            Continue with Google
          </button>
          <a href="/" className="adm-muted" style={{ textDecoration: 'underline' }}>
            Campus portal
          </a>
        </div>
      </div>
    </div>
  )
}
