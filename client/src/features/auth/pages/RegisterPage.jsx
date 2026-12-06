import { useState } from 'react'
import { GoogleButton } from '../components/GoogleButton'
import { SignupProgress } from '../components/SignupProgress'
import { PersonalStep, formatE164Phone, splitE164Phone } from '../components/PersonalStep'
import { SetupStep } from '../components/SetupStep'
import { registerWithEmail, saveProfile } from '../services/accountApi'
import { Icon } from '../../../components/Icon'

function initialDraft(googleProfile) {
  const split = splitE164Phone(googleProfile?.phoneNumber)
  return {
    email: googleProfile?.email || '',
    emailVerified: Boolean(googleProfile?.emailVerified),
    displayName: googleProfile?.displayName || '',
    avatarUrl: googleProfile?.avatarUrl || '',
    avatarTone: 0,
    phoneCode: split?.phoneCode || '+91',
    customPhoneCode: split?.customPhoneCode || '',
    phoneLocal: split?.phoneLocal || '',
    username: googleProfile?.username || '',
    password: '',
    confirmPassword: '',
    branch: googleProfile?.branch || '',
    customBranch: '',
    collegeName: googleProfile?.collegeName || '',
    headline: googleProfile?.headline || '',
  }
}

export function RegisterPage({ googleToken, googleProfile, onReady, onCancel }) {
  const isGoogle = Boolean(googleToken)
  const [step, setStep] = useState(isGoogle ? 1 : 0)
  const [draft, setDraft] = useState(() => initialDraft(googleProfile))
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  function updateField(field, value) {
    setDraft(current => ({ ...current, [field]: value }))
  }

  function submitEmailStep(event) {
    event.preventDefault()
    const cleanEmail = draft.email.trim().toLowerCase()
    if (!cleanEmail) return
    updateField('email', cleanEmail)
    setError('')
    setStep(1)
  }

  async function finish() {
    if (busy) return
    setBusy(true)
    setError('')
    const details = {
      displayName: draft.displayName.trim(),
      username: draft.username.trim(),
      phoneNumber: formatE164Phone(draft),
      collegeName: draft.collegeName.trim(),
      branch: draft.branch === 'Other' ? draft.customBranch.trim() : draft.branch,
      headline: draft.headline.trim(),
    }
    try {
      if (isGoogle) {
        const saved = await saveProfile(googleToken, details)
        onReady(googleToken, 'register', { ...saved, avatarTone: draft.avatarTone })
      } else {
        const { accessToken, profile } = await registerWithEmail(
          { email: draft.email.trim(), password: draft.password },
          details,
        )
        onReady(accessToken, 'register', { ...profile, avatarTone: draft.avatarTone })
      }
    } catch (e) {
      setError(e.message)
      if (e.code === 'EMAIL_IN_USE') setStep(0)
    } finally {
      setBusy(false)
    }
  }

  return <div className="signup">
    <SignupProgress step={step} />

    {step === 0 && <div className="screen signup-form">
      <header className="step-head">
        <h2>Create your account</h2>
        <p>Start with Google for instant details, or enter your email.</p>
      </header>

      <div className="google-signup-box">
        <GoogleButton intent="register" />
        {/* <small className="field-help center-help">Auto-fills your verified email, name &amp; profile photo in Step 1.</small> */}
      </div>

      <div className="divider">or</div>

      <form className="signup-email-form" onSubmit={submitEmailStep}>
        <label className="form-label">
          <span>Email address <em className="req">Required</em></span>
          <div className="field">
            <Icon name="mail" />
            <input
              type="email"
              autoComplete="email"
              placeholder="you@example.com"
              required
              maxLength={320}
              value={draft.email}
              onChange={e => { setError(''); updateField('email', e.target.value) }}
            />
          </div>
        </label>
        {error && <p className="notice error-notice" role="alert">
          {error}{' '}
          <a className="inline-link" href="#login">Log in instead</a>
        </p>}
        <button className="action primary">Continue with email<Icon name="arrow" /></button>
      </form>

      <a className="text-action" href="#login">Back to login</a>
    </div>}

    {step === 1 && <PersonalStep
      draft={draft}
      isGoogle={isGoogle}
      onChange={updateField}
      onNext={() => { setError(''); setStep(2) }}
      onBack={() => { setError(''); if (isGoogle) onCancel(); else setStep(0) }}
    />}

    {step === 2 && <SetupStep
      draft={draft}
      isGoogle={isGoogle}
      googleToken={googleToken}
      onChange={updateField}
      onSubmit={finish}
      onBack={() => { setError(''); setStep(1) }}
      busy={busy}
      error={error}
    />}
  </div>
}
