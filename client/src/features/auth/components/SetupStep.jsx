import { useEffect, useState } from 'react'
import { Icon } from '../../../components/Icon'
import { checkUsernameAvailability } from '../services/accountApi'

const BRANCH_OPTIONS = [
  'Civil Engineering',
  'Electrical Engineering',
  'Mechanical Engineering',
  'Electronics and Communication Engineering',
  'Computer Science and Engineering (Internet of Things)',
  'Computer Science and Engineering (Data Science)',
  'Computer Science and Engineering (Artificial Intelligence and Machine Learning)',
  'Computer Science and Engineering',
  'Information Technology',
  'Chemical Engineering',
  'Other',
]

const COLLEGE_OPTIONS = [
  'Government Engineering College, Jamui',
  'Muzaffarpur Institute of Technology, Muzaffarpur',
]

const USERNAME_PATTERN = /^[a-z0-9][a-z0-9._-]{2,29}$/

export function SetupStep({ draft, isGoogle, googleToken, onChange, onSubmit, onBack, busy, error }) {
  const [showPass, setShowPass] = useState(false)
  const [showConfirm, setShowConfirm] = useState(false)
  const [localError, setLocalError] = useState('')
  const [availability, setAvailability] = useState({ status: 'idle', checked: '' })

  useEffect(() => {
    const handle = draft.username.trim()
    if (!handle) {
      setAvailability({ status: 'idle', checked: '' })
      return
    }
    if (!USERNAME_PATTERN.test(handle)) {
      setAvailability({ status: 'invalid', checked: handle })
      return
    }
    let active = true
    setAvailability({ status: 'checking', checked: handle })
    const timer = setTimeout(() => {
      checkUsernameAvailability(handle, googleToken)
        .then(res => {
          if (!active) return
          if (!res.valid) setAvailability({ status: 'invalid', checked: handle })
          else setAvailability({ status: res.available ? 'available' : 'taken', checked: handle })
        })
        .catch(() => {
          if (active) setAvailability({ status: 'idle', checked: handle })
        })
    }, 320)
    return () => { active = false; clearTimeout(timer) }
  }, [draft.username, googleToken])

  function handleSubmit(event) {
    event.preventDefault()
    const handle = draft.username.trim()
    if (!USERNAME_PATTERN.test(handle)) {
      setLocalError('Username must be 3–30 lowercase letters, numbers, dots, underscores, or hyphens.')
      return
    }
    if (availability.status === 'taken' && availability.checked === handle) {
      setLocalError('That username is already taken. Try another one.')
      return
    }
    if (!isGoogle) {
      if (draft.password.length < 12) {
        setLocalError('Password must be at least 12 characters.')
        return
      }
      if (draft.password !== draft.confirmPassword) {
        setLocalError('Passwords do not match.')
        return
      }
    }
    setLocalError('')
    onSubmit()
  }

  const passwordsMatch = !draft.confirmPassword || draft.password === draft.confirmPassword
  const displayError = localError || error

  return <form className="screen signup-form" onSubmit={handleSubmit}>
    <header className="step-head">
      <h2>Set up your profile</h2>
      <p>Choose your handle{!isGoogle ? ', password,' : ''} and campus details.</p>
    </header>

    <div className="form-label">
      <label htmlFor="signup-username">
        <span>
          Username <em className="req">Required</em>
        </span>
        {availability.status === 'checking' && <span className="status-tag">Checking…</span>}
        {availability.status === 'available' && <span className="status-tag ok">Available</span>}
        {availability.status === 'taken' && <span className="status-tag warn">Already taken</span>}
      </label>
      <div className="field">
        <span className="at-prefix" aria-hidden="true">@</span>
        <input
          id="signup-username"
          type="text"
          autoCapitalize="none"
          autoComplete="username"
          spellCheck={false}
          placeholder="e.g. prince.kumar"
          maxLength={30}
          required
          value={draft.username}
          onChange={e => {
            setLocalError('')
            onChange('username', e.target.value.toLowerCase().replace(/\s+/g, ''))
          }}
        />
      </div>
      <small className="field-help">3–30 chars: lowercase letters, numbers, dots, underscores, hyphens.</small>
    </div>

    {isGoogle ? (
      <div className="google-pass-note">
        <Icon name="check" />
        <span>Signed in with Google - no separate password needed.</span>
      </div>
    ) : (
      <div className="password-pair">
        <div className="form-label">
          <label htmlFor="signup-password">
            <span>Password <em className="req">Required</em></span>
            {draft.password.length >= 12 && <span className="status-tag ok">Strong length</span>}
          </label>
          <div className="field">
            <Icon name="lock" />
            <input
              id="signup-password"
              type={showPass ? 'text' : 'password'}
              autoComplete="new-password"
              placeholder="At least 12 characters"
              minLength={12}
              maxLength={128}
              required
              value={draft.password}
              onChange={e => { setLocalError(''); onChange('password', e.target.value) }}
            />
            <button
              type="button"
              className="eye"
              aria-label={showPass ? 'Hide password' : 'Show password'}
              aria-pressed={showPass}
              onClick={() => setShowPass(!showPass)}
            >
              <Icon name={showPass ? 'eyeOff' : 'eye'} />
            </button>
          </div>
        </div>

        <div className="form-label">
          <label htmlFor="signup-confirm">
            <span>Confirm password <em className="req">Required</em></span>
            {!passwordsMatch && <span className="status-tag warn">Does not match</span>}
          </label>
          <div className="field">
            <Icon name="lock" />
            <input
              id="signup-confirm"
              type={showConfirm ? 'text' : 'password'}
              autoComplete="new-password"
              placeholder="Re-enter password"
              minLength={12}
              maxLength={128}
              required
              value={draft.confirmPassword}
              onChange={e => { setLocalError(''); onChange('confirmPassword', e.target.value) }}
            />
            <button
              type="button"
              className="eye"
              aria-label={showConfirm ? 'Hide confirm password' : 'Show confirm password'}
              aria-pressed={showConfirm}
              onClick={() => setShowConfirm(!showConfirm)}
            >
              <Icon name={showConfirm ? 'eyeOff' : 'eye'} />
            </button>
          </div>
        </div>
      </div>
    )}

    <div className="form-label">
      <label htmlFor="signup-branch">
        <span>Branch <em className="opt">Required</em></span>
      </label>
      <select
        id="signup-branch"
        className="select-box"
        value={draft.branch}
        onChange={e => onChange('branch', e.target.value)}
      >
        <option value="">Select your branch</option>
        {BRANCH_OPTIONS.map(option => <option key={option} value={option}>{option}</option>)}
      </select>
      {draft.branch === 'Other' && <input
        className="solo-input"
        type="text"
        aria-label="Custom branch"
        placeholder="Enter your branch or department"
        maxLength={150}
        value={draft.customBranch}
        onChange={e => onChange('customBranch', e.target.value)}
      />}
    </div>

    <div className="form-label">
      <label htmlFor="signup-college">
        <span>College <em className="opt">Optional</em></span>
      </label>
      <select
        id="signup-college"
        className="select-box"
        value={draft.collegeName}
        onChange={e => onChange('collegeName', e.target.value)}
      >
        <option value="">Select your college</option>
        {COLLEGE_OPTIONS.map(option => <option key={option} value={option}>{option}</option>)}
      </select>
    </div>

    <label className="form-label">
      <span>Headline <em className="opt">Optional</em></span>
      <input
        className="solo-input"
        type="text"
        placeholder="e.g. B.Tech CSE '29 • Exploring Backend & AI"
        maxLength={200}
        value={draft.headline}
        onChange={e => onChange('headline', e.target.value)}
      />
    </label>

    <p className="later-note">Cover photo, bio &amp; social links are optional and can be added later.</p>

    {displayError && <p className="notice error-notice" role="alert">{displayError}</p>}

    <button className="action primary" disabled={busy}>
      {busy ? 'Creating account…' : (isGoogle ? 'Finish setup' : 'Create account')}
      <Icon name="arrow" />
    </button>
    <button type="button" className="text-action" disabled={busy} onClick={onBack}>Back</button>
  </form>
}
