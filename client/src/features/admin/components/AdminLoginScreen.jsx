import { useState } from 'react'
import { loginAdmin } from '../services/adminApi'
import '../admin.css'

export function AdminLoginScreen({ onLogin }) {
  const [loginId, setLoginId] = useState('')
  const [password, setPassword] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function handleSubmit(event) {
    event.preventDefault()
    setError('')
    setBusy(true)
    try {
      const auth = await loginAdmin({ loginId: loginId.trim(), password })
      onLogin(auth)
    } catch (err) {
      setError(err.message || 'Sign in failed.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="adm-login-wrap">
      <div className="adm-login-card">
        {busy && <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>}
        <h2 style={{ margin: '0 0 14px', fontSize: 18 }}>e-Campus Admin</h2>

        {error && (
          <div className="adm-alert adm-alert-error" role="alert">
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="adm-field" style={{ gap: 12 }}>
          <div className="adm-field">
            <label htmlFor="adm-login-id">Login ID</label>
            <input
              id="adm-login-id"
              className="adm-input"
              type="text"
              required
              autoComplete="username"
              placeholder="admin@example.com"
              value={loginId}
              onChange={(e) => setLoginId(e.target.value)}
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
            {busy && <span className="adm-spinner" aria-hidden="true" />}
            {busy ? 'Signing in...' : 'Sign In'}
          </button>
        </form>

        <div style={{ margin: '14px 0', borderTop: '1px solid #e2e8f0' }} />

        <div className="adm-row" style={{ justifyContent: 'flex-end' }}>
          <a href="/" className="adm-muted" style={{ textDecoration: 'underline' }}>
            Back to e-Campus
          </a>
        </div>
      </div>
    </div>
  )
}
