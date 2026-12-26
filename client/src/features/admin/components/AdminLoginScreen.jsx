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
    <div className="adm-bare-login-wrap">
      <form onSubmit={handleSubmit} className="adm-bare-login">
        <div className="adm-bare-field">
          <label htmlFor="login-username">Username</label>
          <input
            id="login-username"
            className="adm-bare-input"
            type="text"
            required
            autoComplete="username"
            placeholder="Username"
            value={loginId}
            onChange={(e) => setLoginId(e.target.value)}
          />
        </div>

        <div className="adm-bare-field">
          <label htmlFor="login-password">Password</label>
          <input
            id="login-password"
            className="adm-bare-input"
            type="password"
            required
            autoComplete="current-password"
            placeholder="Password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
        </div>

        {error && (
          <div className="adm-alert adm-alert-error" style={{ marginBottom: 0 }} role="alert">
            <span>{error}</span>
          </div>
        )}

        <button className="adm-bare-btn" type="submit" disabled={busy}>
          {busy && <span className="adm-spinner is-sm" aria-hidden="true" />}
          <span>{busy ? 'Logging in...' : 'Login'}</span>
        </button>
      </form>
    </div>
  )
}
