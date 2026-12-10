import { useState } from 'react'
import { Icon } from '../../components/Icon'
import { AvatarPreview } from '../auth/components/AvatarPreview'
import { BRANCH_OPTIONS, COLLEGE_OPTIONS } from '../auth/data/campusOptions'
import { saveProfile } from '../auth/services/accountApi'

export function ProfileTab({ token, profile, student, faculty, onProfileUpdated, onSignOut }) {
  const [editing, setEditing] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [savedNotice, setSavedNotice] = useState('')
  const [form, setForm] = useState(() => ({
    displayName: profile.displayName || '',
    username: profile.username || '',
    phoneNumber: profile.phoneNumber || '',
    collegeName: profile.collegeName || '',
    branch: profile.branch || '',
    headline: profile.headline || '',
  }))

  function startEdit() {
    setForm({
      displayName: profile.displayName || '',
      username: profile.username || '',
      phoneNumber: profile.phoneNumber || '',
      collegeName: profile.collegeName || '',
      branch: profile.branch || '',
      headline: profile.headline || '',
    })
    setError('')
    setSavedNotice('')
    setEditing(true)
  }

  async function submitEdit(event) {
    event.preventDefault()
    if (busy) return
    setBusy(true)
    setError('')
    try {
      const updated = await saveProfile(token, {
        displayName: form.displayName.trim(),
        username: form.username.trim().toLowerCase(),
        phoneNumber: form.phoneNumber.trim(),
        collegeName: form.collegeName.trim(),
        branch: form.branch.trim(),
        headline: form.headline.trim(),
      })
      onProfileUpdated({ ...updated, avatarTone: profile.avatarTone ?? 0 })
      setEditing(false)
      setSavedNotice('Profile updated.')
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  return <section className="home-panel profile-tab" aria-label="User profile">
    <div className="dash-card profile-hero-card">
      <div className="profile-hero-top">
        <AvatarPreview
          avatarUrl={profile.avatarUrl}
          displayName={profile.displayName}
          tone={profile.avatarTone ?? 0}
          size="lg"
        />
        <div className="profile-hero-meta">
          <h2>{profile.displayName || 'E-Academics Member'}</h2>
          {profile.username && <span className="profile-handle">@{profile.username}</span>}
          {profile.headline && <p className="profile-headline-text">{profile.headline}</p>}
        </div>
      </div>

      <div className="profile-actions-row">
        {!editing && <button type="button" className="pill-btn secondary" onClick={startEdit}>
          <Icon name="edit"/>Edit profile
        </button>}
        <button type="button" className="pill-btn danger-soft" onClick={onSignOut}>
          <Icon name="logOut"/>Sign out
        </button>
      </div>
    </div>

    {savedNotice && <p className="dash-banner success">{savedNotice}</p>}

    {editing ? (
      <form className="dash-card profile-edit-form" onSubmit={submitEdit}>
        <h3>Edit profile details</h3>
        <label className="form-label">
          <span>Full name <em className="req">Required</em></span>
          <input
            className="solo-input"
            type="text"
            required
            maxLength={150}
            value={form.displayName}
            onChange={e => setForm(f => ({ ...f, displayName: e.target.value }))}
          />
        </label>

        <label className="form-label">
          <span>Username <em className="req">Required</em></span>
          <input
            className="solo-input"
            type="text"
            required
            maxLength={30}
            pattern="[a-z0-9][a-z0-9._\-]{2,29}"
            value={form.username}
            onChange={e => setForm(f => ({ ...f, username: e.target.value.toLowerCase().replace(/\s+/g, '') }))}
          />
        </label>

        <label className="form-label">
          <span>Mobile number <em className="req">Required</em></span>
          <input
            className="solo-input"
            type="tel"
            required
            maxLength={16}
            placeholder="+919876543210"
            value={form.phoneNumber}
            onChange={e => setForm(f => ({ ...f, phoneNumber: e.target.value }))}
          />
        </label>

        <label className="form-label">
          <span>College <em className="opt">Optional</em></span>
          <select
            className="select-box"
            value={form.collegeName}
            onChange={e => setForm(f => ({ ...f, collegeName: e.target.value }))}
          >
            <option value="">Select your college</option>
            {COLLEGE_OPTIONS.map(c => <option key={c} value={c}>{c}</option>)}
            {form.collegeName && !COLLEGE_OPTIONS.includes(form.collegeName) && (
              <option value={form.collegeName}>{form.collegeName}</option>
            )}
          </select>
        </label>

        <label className="form-label">
          <span>Branch <em className="opt">Optional</em></span>
          <select
            className="select-box"
            value={form.branch}
            onChange={e => setForm(f => ({ ...f, branch: e.target.value }))}
          >
            <option value="">Select your branch</option>
            {BRANCH_OPTIONS.filter(b => b !== 'Other').map(b => <option key={b} value={b}>{b}</option>)}
            {form.branch && !BRANCH_OPTIONS.includes(form.branch) && (
              <option value={form.branch}>{form.branch}</option>
            )}
          </select>
        </label>

        <label className="form-label">
          <span>Headline <em className="opt">Optional</em></span>
          <input
            className="solo-input"
            type="text"
            maxLength={200}
            placeholder="e.g. 3rd Year • CSE (AI & ML)"
            value={form.headline}
            onChange={e => setForm(f => ({ ...f, headline: e.target.value }))}
          />
        </label>

        {error && <p className="notice error-notice" role="alert">{error}</p>}

        <div className="profile-actions-row">
          <button className="pill-btn primary" disabled={busy}>
            {busy ? 'Saving…' : 'Save changes'}
          </button>
          <button type="button" className="pill-btn secondary" disabled={busy} onClick={() => setEditing(false)}>
            Cancel
          </button>
        </div>
      </form>
    ) : (
      <div className="dash-card">
        <h3 className="card-heading">Account &amp; Campus Details</h3>
        <dl className="detail-rows">
          <div>
            <dt><Icon name="mail"/>Email</dt>
            <dd>
              <span>{profile.email || 'Not set'}</span>
              <em className={`mini-pill ${profile.emailVerified ? 'ok' : ''}`}>
                {profile.emailVerified ? 'Verified' : 'Unverified'}
              </em>
            </dd>
          </div>
          <div>
            <dt><Icon name="phone"/>Mobile</dt>
            <dd>{profile.phoneNumber || 'Not added'}</dd>
          </div>
          <div>
            <dt><Icon name="building"/>College</dt>
            <dd>{profile.collegeName || 'Not selected'}</dd>
          </div>
          <div>
            <dt><Icon name="book"/>Branch</dt>
            <dd>{profile.branch || 'Not selected'}</dd>
          </div>
          <div>
            <dt><Icon name="user"/>Headline</dt>
            <dd>{profile.headline || 'Not added'}</dd>
          </div>
          {student && (
            <>
              <div>
                <dt><Icon name="clipboard"/>Roll / Reg No</dt>
                <dd className="campus-mono">
                  {student.rollNumber}
                  {student.registrationNumber ? ` · Reg ${student.registrationNumber}` : ''}
                </dd>
              </div>
              <div>
                <dt><Icon name="cap"/>Enrollment</dt>
                <dd>
                  <span>{student.departmentCode} · {student.semesterName} · {student.batchLabel}</span>
                  <em className={`mini-pill ${student.verificationStatus === 'VERIFIED' ? 'ok' : ''}`}>
                    {student.verificationStatus}
                  </em>
                </dd>
              </div>
            </>
          )}
          {faculty && (
            <div>
              <dt><Icon name="cap"/>Faculty Role</dt>
              <dd>
                <span>
                  {faculty.departmentCode} · {faculty.designation || 'Faculty'}
                  {faculty.employeeCode ? ` · ${faculty.employeeCode}` : ''}
                </span>
                <em className={`mini-pill ${faculty.verificationStatus === 'VERIFIED' ? 'ok' : ''}`}>
                  {faculty.verificationStatus === 'VERIFIED'
                    ? 'VERIFIED'
                    : (faculty.verificationStatus || 'PENDING')}
                </em>
              </dd>
            </div>
          )}
        </dl>
      </div>
    )}
  </section>
}
