import { useState } from 'react'
import { Icon } from '../../../components/Icon'

export function ProfileStep({ initial, onSave, onBack, busy, error }) {
  const [name, setName] = useState(initial.displayName || '')
  const [username, setUsername] = useState(initial.username || '')
  return <form className="screen signup-form" onSubmit={event => {
    event.preventDefault()
    onSave({ displayName: name.trim(), username: username.trim() })
  }}>
    <div className="profile-heading"><span className="monogram" aria-hidden="true">{name.trim().slice(0, 1).toUpperCase() || <Icon name="cap"/>}</span>
      <div><h2>Your profile</h2><p>Choose how you appear on campus.</p></div>
    </div>
    {initial.email && <p className="profile-email"><Icon name="mail"/>{initial.email}</p>}
    <label>Display name<input autoComplete="nickname" value={name} maxLength={150} required pattern=".*\S.*" onChange={e => setName(e.target.value)} /></label>
    <label>Username <small>Optional</small><input autoCapitalize="none" spellCheck="false" value={username} maxLength={30}
      pattern="[a-z0-9][a-z0-9._\-]{2,29}" title="3–30 lowercase letters, numbers, dots, underscores or hyphens" onChange={e => setUsername(e.target.value)}/></label>
    {error && <p className="notice" role="alert">{error}</p>}
    <button className="action primary" disabled={busy}>{busy ? 'Saving…' : 'Finish setup'}<Icon name="arrow"/></button>
    <button type="button" className="text-action" disabled={busy} onClick={onBack}>Back</button>
  </form>
}

