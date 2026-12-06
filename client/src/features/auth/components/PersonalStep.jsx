import { useState } from 'react'
import { Icon } from '../../../components/Icon'
import { AVATAR_TONES, AvatarPreview } from './AvatarPreview'

export const COUNTRY_CODES = [
  { value: '+91', label: '🇮🇳 +91' },
  { value: '+1', label: '🇺🇸 +1' },
  { value: '+44', label: '🇬🇧 +44' },
  { value: '+971', label: '🇦🇪 +971' },
  { value: '+65', label: '🇸🇬 +65' },
  { value: '+61', label: '🇦🇺 +61' },
  { value: 'other', label: 'Other' },
]

export function formatE164Phone(draft) {
  const rawCode = draft.phoneCode === 'other' ? draft.customPhoneCode : draft.phoneCode
  const codeDigits = (rawCode || '').replace(/[^\d]/g, '')
  const localDigits = (draft.phoneLocal || '').replace(/[^\d]/g, '')
  if (!codeDigits || !localDigits) return ''
  return `+${codeDigits}${localDigits}`
}

export function isValidE164(phone) {
  return /^\+[1-9]\d{7,14}$/.test(phone)
}

export function splitE164Phone(phone) {
  if (!phone || !phone.startsWith('+')) return null
  const matched = COUNTRY_CODES.find(c => c.value !== 'other' && phone.startsWith(c.value))
  if (matched) {
    return { phoneCode: matched.value, customPhoneCode: '', phoneLocal: phone.slice(matched.value.length) }
  }
  return { phoneCode: 'other', customPhoneCode: phone.slice(0, 4), phoneLocal: phone.slice(4) }
}

export function PersonalStep({ draft, isGoogle, onChange, onNext, onBack }) {
  const [validationError, setValidationError] = useState('')
  const phone = formatE164Phone(draft)

  function handleSubmit(event) {
    event.preventDefault()
    const name = draft.displayName.trim()
    if (!name) {
      setValidationError('Enter your full name to continue.')
      return
    }
    if (!isValidE164(phone)) {
      setValidationError('Enter a valid mobile number with country code (8–15 digits total).')
      return
    }
    setValidationError('')
    onNext()
  }

  return <form className="screen signup-form" onSubmit={handleSubmit}>
    <header className="step-head">
      <h2>Personal details</h2>
      <p>Tell us who you are and add your mandatory mobile number.</p>
    </header>

    <div className="identity-pill">
      <Icon name="mail"/>
      <span className="identity-email">{draft.email}</span>
      <span className={`badge ${isGoogle || draft.emailVerified ? 'verified' : ''}`}>
        {isGoogle || draft.emailVerified ? 'Google verified' : 'Email signup'}
      </span>
    </div>

    <div className="avatar-card">
      <AvatarPreview
        avatarUrl={draft.avatarUrl}
        displayName={draft.displayName}
        tone={draft.avatarTone}
        size="md"
      />
      <div className="avatar-meta">
        <strong>{draft.avatarUrl ? 'Google profile photo' : 'Dummy avatar'}</strong>
        <small>
          {draft.avatarUrl
            ? 'Imported from Google. Cover photo & custom upload can be updated later.'
            : 'Placeholder avatar for now — photo & cover upload coming soon.'}
        </small>
        {!draft.avatarUrl && <div className="tone-row" role="group" aria-label="Choose avatar color">
          {AVATAR_TONES.map(tone => <button
            key={tone.id}
            type="button"
            className="tone-dot"
            style={{ background: tone.bg }}
            aria-label={tone.name}
            aria-pressed={draft.avatarTone === tone.id}
            onClick={() => onChange('avatarTone', tone.id)}
          />)}
        </div>}
      </div>
    </div>

    <label className="form-label">
      <span>Full name <em className="req">Required</em></span>
      <div className="field">
        <Icon name="user"/>
        <input
          type="text"
          autoComplete="name"
          placeholder="e.g. Prince Kumar"
          maxLength={150}
          required
          value={draft.displayName}
          onChange={e => { setValidationError(''); onChange('displayName', e.target.value) }}
        />
      </div>
    </label>

    <div className="form-label">
      <label htmlFor="signup-phone">
        <span>Mobile number <em className="req">Required</em></span>
      </label>
      <div className="phone-row">
        <select
          className="phone-code"
          aria-label="Country code"
          value={draft.phoneCode}
          onChange={e => { setValidationError(''); onChange('phoneCode', e.target.value) }}
        >
          {COUNTRY_CODES.map(c => <option key={c.value} value={c.value}>{c.label}</option>)}
        </select>
        {draft.phoneCode === 'other' && <input
          className="custom-code"
          type="text"
          inputMode="tel"
          aria-label="Custom country code"
          placeholder="+81"
          maxLength={5}
          value={draft.customPhoneCode}
          onChange={e => { setValidationError(''); onChange('customPhoneCode', e.target.value) }}
        />}
        <div className="field phone-input">
          <Icon name="phone"/>
          <input
            id="signup-phone"
            type="tel"
            inputMode="numeric"
            autoComplete="tel-national"
            placeholder="98765 43210"
            maxLength={15}
            required
            value={draft.phoneLocal}
            onChange={e => { setValidationError(''); onChange('phoneLocal', e.target.value) }}
          />
        </div>
      </div>
      <small className="field-help">Stored in international format (e.g. +919876543210).</small>
    </div>

    {validationError && <p className="notice error-notice" role="alert">{validationError}</p>}

    <button className="action primary">Continue<Icon name="arrow"/></button>
    <button type="button" className="text-action" onClick={onBack}>
      {isGoogle ? 'Back to login' : 'Back'}
    </button>
  </form>
}
