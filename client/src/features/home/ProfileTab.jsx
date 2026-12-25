import { useState } from 'react'
import { Icon } from '../../components/Icon'
import { AvatarPreview } from '../auth/components/AvatarPreview'
import {
  BRANCH_OPTIONS,
  COLLEGE_OPTIONS,
  PROFILE_COVER_PRESETS,
  formatBranchShort,
  formatCollegeShort,
  resolveProfileCoverStyle,
} from '../auth/data/campusOptions'
import { saveProfile } from '../auth/services/accountApi'
import { ButtonSpinner, CardAsyncRibbon } from './components/CampusLoader'

function resolveProfileRole(student, faculty) {
  if (faculty) {
    const verified = faculty.verificationStatus === 'VERIFIED'
    const rejected = faculty.verificationStatus === 'REJECTED'
    return {
      label: verified
        ? 'FACULTY · VERIFIED'
        : rejected
          ? 'FACULTY · REJECTED'
          : 'FACULTY · PENDING',
      statLabel: 'Faculty',
      statSub: verified ? 'Verified' : faculty.verificationStatus || 'Pending',
      tone: verified ? 'faculty' : rejected ? 'danger' : 'warn',
      icon: verified ? 'shieldCheck' : 'clipboard',
    }
  }
  if (student) {
    const verified = student.verificationStatus === 'VERIFIED'
    const rejected = student.verificationStatus === 'REJECTED'
    return {
      label: verified
        ? 'STUDENT · VERIFIED'
        : rejected
          ? 'STUDENT · REJECTED'
          : 'STUDENT · PENDING',
      statLabel: 'Student',
      statSub: verified ? 'Verified' : student.verificationStatus || 'Pending',
      tone: verified ? 'ok' : rejected ? 'danger' : 'warn',
      icon: verified ? 'shieldCheck' : 'cap',
    }
  }
  return {
    label: 'CAMPUS MEMBER',
    statLabel: 'Role',
    statSub: 'Unassigned',
    tone: 'neutral',
    icon: 'sparkles',
  }
}

function shortBatch(batchLabel) {
  if (!batchLabel || batchLabel.length !== 9) return batchLabel || '-'
  return `${batchLabel.slice(0, 4)}-${batchLabel.slice(7, 9)}`
}

export function ProfileTab({
  token,
  profile,
  student,
  faculty,
  stats,
  onNavigateTab,
  onProfileUpdated,
  onNotify,
  onSignOut,
}) {
  const [editing, setEditing] = useState(false)
  const [showOfficialIds, setShowOfficialIds] = useState(false)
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
    bio: profile.bio || '',
    location: profile.location || '',
    coverImageUrl: profile.coverImageUrl || PROFILE_COVER_PRESETS[0].id,
  }))

  const role = resolveProfileRole(student, faculty)
  const academicLocked =
    student?.verificationStatus === 'VERIFIED' || faculty?.verificationStatus === 'VERIFIED'
  const displayCollege = profile.collegeName || ''
  const displayBranch =
    faculty?.departmentName ||
    student?.departmentName ||
    profile.branch ||
    ''
  const shortCollege = formatCollegeShort(displayCollege)
  const shortBranch = formatBranchShort(displayBranch)
  const coverStyle = resolveProfileCoverStyle(
    editing ? form.coverImageUrl : profile.coverImageUrl,
  )

  function startEdit() {
    setForm({
      displayName: profile.displayName || '',
      username: profile.username || '',
      phoneNumber: profile.phoneNumber || '',
      collegeName: profile.collegeName || '',
      branch: (academicLocked ? displayBranch : profile.branch) || '',
      headline: profile.headline || '',
      bio: profile.bio || '',
      location: profile.location || '',
      coverImageUrl: profile.coverImageUrl || PROFILE_COVER_PRESETS[0].id,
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
        bio: form.bio.trim(),
        location: form.location.trim(),
        coverImageUrl: form.coverImageUrl.trim(),
      })
      onProfileUpdated({ ...updated, avatarTone: profile.avatarTone ?? 0 })
      setEditing(false)
      setSavedNotice('Profile updated.')
      if (onNotify) onNotify('success', 'Profile saved')
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  const cohortValue = student
    ? shortBatch(student.batchLabel)
    : faculty
      ? shortBranch || faculty.departmentCode
      : shortBranch || 'Member'
  const cohortLabel = student ? 'Session' : faculty ? 'Dept' : 'Track'

  return (
    <section className="home-panel campus-profile-page home-stagger" aria-label="Campus profile">
      <div className="home-panel-head">
        <div>
          <h2>
            <span className="home-highlight">Profile</span>
          </h2>
          <div className="home-identity-strip home-panel-chips">
            <span className="id-chip">
              <Icon name="building" />
              <span>{shortCollege}</span>
            </span>
            {shortBranch && (
              <span className="id-chip accent">
                <Icon name="cap" />
                <span>{shortBranch}</span>
              </span>
            )}
          </div>
        </div>
        {onNavigateTab && (
          <button type="button" className="home-back-chip" onClick={() => onNavigateTab('home')}>
            <Icon name="chevronLeft" />
            <span>Home</span>
          </button>
        )}
      </div>

      {savedNotice && <p className="dash-banner success" role="status">{savedNotice}</p>}

      <div className="campus-profile-hero home-reveal">
        <div className="campus-profile-cover" style={coverStyle}>
          <div className="campus-profile-cover-grid" aria-hidden="true" />
          <div className="campus-profile-cover-bar">
            <span className={`home-role-badge tone-${role.tone}`}>
              <Icon name={role.icon} />
              <span>{role.label}</span>
            </span>
            {!editing && (
              <button
                type="button"
                className="cover-edit-fab"
                onClick={startEdit}
                title="Customize cover & profile"
              >
                <Icon name="edit" />
                <span>Edit profile</span>
              </button>
            )}
          </div>
        </div>

        <div className="campus-profile-header-body">
          <div className="campus-profile-top-row">
            <div className="campus-profile-avatar-wrap">
              <div className="campus-profile-avatar-ring">
                <AvatarPreview
                  avatarUrl={profile.avatarUrl}
                  displayName={profile.displayName || profile.username}
                  tone={profile.avatarTone ?? 0}
                  size="lg"
                />
              </div>
              {(profile.emailVerified || student?.verificationStatus === 'VERIFIED' || faculty?.verificationStatus === 'VERIFIED') && (
                <span className="campus-profile-avatar-badge" title="Verified campus identity">
                  <Icon name="check" />
                </span>
              )}
            </div>

            <div className="campus-profile-metrics">
              <div className="metric-box">
                <strong>{stats?.primaryValue ?? '0%'}</strong>
                <span>{stats?.primaryLabel ?? 'Attendance'}</span>
              </div>
              <div className="metric-box">
                <strong>{cohortValue}</strong>
                <span>{cohortLabel}</span>
              </div>
              <div className="metric-box">
                <strong>{role.statLabel}</strong>
                <span>{role.statSub}</span>
              </div>
            </div>
          </div>

          <div className="campus-profile-intro">
            <div className="campus-profile-title-row">
              <h3>{profile.displayName || 'E-Academics Member'}</h3>
              {profile.username && <span className="profile-handle">@{profile.username}</span>}
              {profile.emailVerified && (
                <span className="mini-pill ok">Verified Account</span>
              )}
            </div>

            {profile.headline && (
              <p className="campus-profile-headline">{profile.headline}</p>
            )}

            <div className="campus-profile-meta-row">
              {displayCollege && (
                <span>
                  <Icon name="building" />
                  <span>{displayCollege}</span>
                </span>
              )}
              {shortBranch && (
                <span>
                  <Icon name="cap" />
                  <span>{shortBranch}</span>
                </span>
              )}
              {profile.location && (
                <span>
                  <Icon name="mapPin" />
                  <span>{profile.location}</span>
                </span>
              )}
            </div>

            {!editing && (
              <div className="profile-actions-row">
                <button type="button" className="pill-btn primary" onClick={startEdit}>
                  <Icon name="edit" />
                  <span>Edit Profile</span>
                </button>
                {onNavigateTab && (
                  <button
                    type="button"
                    className="pill-btn secondary"
                    onClick={() => onNavigateTab('academic')}
                  >
                    <Icon name="cap" />
                    <span>{faculty ? 'Faculty Workspace' : student ? 'Academic Record' : 'Choose Role'}</span>
                  </button>
                )}
                <button type="button" className="pill-btn danger-soft" onClick={onSignOut}>
                  <Icon name="logOut" />
                  <span>Sign Out</span>
                </button>
              </div>
            )}
          </div>
        </div>
      </div>

      {editing ? (
        <form className="bento-card profile-edit-form home-reveal" onSubmit={submitEdit}>
          <CardAsyncRibbon active={busy} label="Saving profile changes..." />
          <div className="home-section-head">
            <div>
              <h3>Edit Campus Profile</h3>
              <p className="campus-subtext">Customize your public bio, cover banner, headline, and contact details.</p>
            </div>
          </div>

          <div className="form-label">
            <span>Cover Theme</span>
            <div className="cover-swatch-row">
              {PROFILE_COVER_PRESETS.map((preset) => {
                const selected = form.coverImageUrl === preset.id
                return (
                  <button
                    key={preset.id}
                    type="button"
                    className={`cover-swatch ${selected ? 'active' : ''}`}
                    style={{ backgroundImage: preset.background }}
                    onClick={() => setForm((f) => ({ ...f, coverImageUrl: preset.id }))}
                    title={preset.name}
                    aria-pressed={selected}
                  >
                    <span>{preset.name}</span>
                  </button>
                )
              })}
            </div>
          </div>

          <div className="campus-grid-2">
            <label className="form-label">
              <span>Full name <em className="req">Required</em></span>
              <input
                className="solo-input"
                type="text"
                required
                maxLength={150}
                value={form.displayName}
                onChange={(e) => setForm((f) => ({ ...f, displayName: e.target.value }))}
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
                onChange={(e) => setForm((f) => ({ ...f, username: e.target.value.toLowerCase().replace(/\s+/g, '') }))}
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
                onChange={(e) => setForm((f) => ({ ...f, phoneNumber: e.target.value }))}
              />
            </label>

            <label className="form-label">
              <span>City / Location <em className="opt">Optional</em></span>
              <input
                className="solo-input"
                type="text"
                maxLength={150}
                placeholder="e.g. Jamui, Bihar"
                value={form.location}
                onChange={(e) => setForm((f) => ({ ...f, location: e.target.value }))}
              />
            </label>

            <label className="form-label">
              <span>College <em className="opt">{academicLocked ? 'Locked' : 'Optional'}</em></span>
              <select
                className="select-box"
                disabled={academicLocked}
                value={form.collegeName}
                onChange={(e) => setForm((f) => ({ ...f, collegeName: e.target.value }))}
              >
                <option value="">Select your college</option>
                {COLLEGE_OPTIONS.map((c) => <option key={c} value={c}>{c}</option>)}
                {form.collegeName && !COLLEGE_OPTIONS.includes(form.collegeName) && (
                  <option value={form.collegeName}>{form.collegeName}</option>
                )}
              </select>
            </label>

            <label className="form-label">
              <span>Branch <em className="opt">{academicLocked ? 'Locked' : 'Optional'}</em></span>
              <select
                className="select-box"
                disabled={academicLocked}
                value={form.branch}
                onChange={(e) => setForm((f) => ({ ...f, branch: e.target.value }))}
              >
                <option value="">Select your branch</option>
                {BRANCH_OPTIONS.filter((b) => b !== 'Other').map((b) => <option key={b} value={b}>{b}</option>)}
                {form.branch && !BRANCH_OPTIONS.includes(form.branch) && (
                  <option value={form.branch}>{form.branch}</option>
                )}
              </select>
            </label>
          </div>

          {academicLocked && (
            <p className="campus-inline-note ok">
              <Icon name="lock" />
              <span>College, branch, session, roll &amp; registration numbers are locked after verification.</span>
            </p>
          )}

          <label className="form-label">
            <span>Headline <em className="opt">Optional</em></span>
            <input
              className="solo-input"
              type="text"
              maxLength={200}
              placeholder="e.g. B.Tech CSE '29 • Backend & AI Enthusiast"
              value={form.headline}
              onChange={(e) => setForm((f) => ({ ...f, headline: e.target.value }))}
            />
          </label>

          <label className="form-label">
            <span>
              About / Bio{' '}
              <em className="opt">{form.bio.length}/1000</em>
            </span>
            <textarea
              className="solo-textarea"
              rows={4}
              maxLength={1000}
              placeholder="Share your skills, interests, projects, or societies, just like LinkedIn & Instagram."
              value={form.bio}
              onChange={(e) => setForm((f) => ({ ...f, bio: e.target.value }))}
            />
          </label>

          <label className="form-label">
            <span>Custom Cover Image URL <em className="opt">Optional https://</em></span>
            <input
              className="solo-input"
              type="text"
              maxLength={500}
              placeholder="https://images.unsplash.com/..."
              value={form.coverImageUrl.startsWith('preset:') ? '' : form.coverImageUrl}
              onChange={(e) =>
                setForm((f) => ({
                  ...f,
                  coverImageUrl: e.target.value || PROFILE_COVER_PRESETS[0].id,
                }))
              }
            />
          </label>

          {error && <p className="notice error-notice" role="alert">{error}</p>}

          <div className="profile-actions-row">
            <button type="submit" className="pill-btn primary" disabled={busy}>
              {busy && <ButtonSpinner size="sm" />}
              {busy ? 'Saving profile...' : 'Save Changes'}
            </button>
            <button type="button" className="pill-btn secondary" disabled={busy} onClick={() => setEditing(false)}>
              Cancel
            </button>
          </div>
        </form>
      ) : (
        <div className="campus-profile-grid home-reveal">
          <div className="campus-stack">
            <div className="bento-card">
              <div className="home-section-head">
                <div>
                  <span className="bento-eyebrow">ABOUT</span>
                  <h3>Bio &amp; Focus</h3>
                </div>
                <button type="button" className="home-text-link" onClick={startEdit}>
                  <span>{profile.bio ? 'Edit' : '+ Add Bio'}</span>
                </button>
              </div>
              {profile.bio ? (
                <p className="campus-profile-bio-text">{profile.bio}</p>
              ) : (
                <p className="campus-subtext">
                  Share skills, coursework, clubs, or projects.
                </p>
              )}
            </div>

            {student && (
              <div className="bento-card">
                <div className="home-section-head">
                  <div>
                    <span className="bento-eyebrow">CAMPUS TRACK</span>
                    <h3>Session &amp; Program</h3>
                  </div>
                  <span
                    className={`campus-pill ${student.verificationStatus === 'VERIFIED'
                        ? 'ok'
                        : student.verificationStatus === 'REJECTED'
                          ? 'danger'
                          : 'warn'
                      }`}
                  >
                    {student.verificationStatus}
                  </span>
                </div>
                <dl className="detail-rows">
                  <div>
                    <dt><Icon name="layers" />Session</dt>
                    <dd className="campus-mono">{student.batchLabel}</dd>
                  </div>
                  <div>
                    <dt><Icon name="cap" />Program</dt>
                    <dd>{formatBranchShort(student.departmentName || student.departmentCode)}</dd>
                  </div>
                  <div>
                    <dt><Icon name="calendar" />Term</dt>
                    <dd>{student.semesterName} · {student.academicYearLabel}</dd>
                  </div>
                  {student.verifiedByName && (
                    <div>
                      <dt><Icon name="shieldCheck" />Verified By</dt>
                      <dd>{student.verifiedByName}</dd>
                    </div>
                  )}
                </dl>

                <div className="campus-id-drawer">
                  <button
                    type="button"
                    className="home-text-link"
                    onClick={() => setShowOfficialIds((v) => !v)}
                  >
                    <span>{showOfficialIds ? 'Hide Academic ID' : 'View Academic ID'}</span>
                    <Icon name={showOfficialIds ? 'chevron' : 'chevronRight'} />
                  </button>
                  {showOfficialIds && (
                    <dl className="detail-rows" style={{ marginTop: 8 }}>
                      <div>
                        <dt><Icon name="clipboard" />Roll No</dt>
                        <dd className="campus-mono">{student.rollNumber}</dd>
                      </div>
                      <div>
                        <dt><Icon name="fileText" />Reg No</dt>
                        <dd className="campus-mono">{student.registrationNumber || 'Not added yet'}</dd>
                      </div>
                    </dl>
                  )}
                </div>
              </div>
            )}

            {faculty && (
              <div className="bento-card">
                <div className="home-section-head">
                  <div>
                    <span className="bento-eyebrow">FACULTY CREDENTIAL</span>
                    <h3>Teaching Assignment</h3>
                  </div>
                  <span
                    className={`campus-pill ${faculty.verificationStatus === 'VERIFIED'
                        ? 'ok'
                        : faculty.verificationStatus === 'REJECTED'
                          ? 'danger'
                          : 'warn'
                      }`}
                  >
                    {faculty.verificationStatus || 'VERIFIED'}
                  </span>
                </div>
                <dl className="detail-rows">
                  <div>
                    <dt><Icon name="cap" />Department</dt>
                    <dd>{faculty.departmentName} ({faculty.departmentCode})</dd>
                  </div>
                  <div>
                    <dt><Icon name="clipboard" />Employee Code</dt>
                    <dd className="campus-mono">{faculty.employeeCode}</dd>
                  </div>
                  <div>
                    <dt><Icon name="user" />Designation</dt>
                    <dd>{faculty.designation || 'Faculty'}</dd>
                  </div>
                  {faculty.verifiedByName && (
                    <div>
                      <dt><Icon name="shieldCheck" />Reviewed By</dt>
                      <dd>{faculty.verifiedByName}</dd>
                    </div>
                  )}
                </dl>
              </div>
            )}

            {!student && !faculty && (
              <div className="bento-card">
                <span className="bento-eyebrow">NEXT STEP</span>
                <h3>Complete Role Verification</h3>
                <p className="campus-subtext" style={{ marginBottom: 14 }}>
                  Pick whether you are a Student or Faculty Member to unlock attendance tracking and department verification.
                </p>
                {onNavigateTab && (
                  <button type="button" className="pill-btn primary" onClick={() => onNavigateTab('home')}>
                    <span>Go to Role Setup</span>
                    <Icon name="arrow" />
                  </button>
                )}
              </div>
            )}
          </div>

          <div className="campus-stack">
            <div className="bento-card">
              <div className="home-section-head">
                <div>
                  <span className="bento-eyebrow">CONTACT &amp; IDENTITY</span>
                  <h3>Account Details</h3>
                </div>
              </div>
              <dl className="detail-rows">
                <div>
                  <dt><Icon name="mail" />Email</dt>
                  <dd>
                    <span>{profile.email || 'Not set'}</span>
                    <em className={`mini-pill ${profile.emailVerified ? 'ok' : ''}`}>
                      {profile.emailVerified ? 'Verified' : 'Unverified'}
                    </em>
                  </dd>
                </div>
                <div>
                  <dt><Icon name="phone" />Mobile</dt>
                  <dd>{profile.phoneNumber || 'Not added'}</dd>
                </div>
                <div>
                  <dt><Icon name="user" />Handle</dt>
                  <dd>@{profile.username || 'campus'}</dd>
                </div>
                <div>
                  <dt><Icon name="building" />College</dt>
                  <dd>{profile.collegeName || 'Not selected'}</dd>
                </div>
                <div>
                  <dt><Icon name="book" />Branch</dt>
                  <dd>{profile.branch || 'Not selected'}</dd>
                </div>
                <div>
                  <dt><Icon name="mapPin" />Location</dt>
                  <dd>{profile.location || 'Not added'}</dd>
                </div>
              </dl>
            </div>

            <div className="bento-card dark-card">
              <span className="bento-eyebrow">CAMPUS SNAPSHOT</span>
              <div className="bento-stat-big">{stats?.primaryValue ?? '0%'}</div>
              <p className="bento-muted-light" style={{ marginBottom: 14 }}>
                {stats?.secondaryValue ?? 0} {stats?.secondaryLabel?.toLowerCase() ?? 'sessions'} recorded this term.
              </p>
              {onNavigateTab && (
                <button
                  type="button"
                  className="pill-btn campus-gold-btn"
                  onClick={() => onNavigateTab('academic')}
                >
                  <span>Open Academic</span>
                  <Icon name="arrow" />
                </button>
              )}
            </div>
          </div>
        </div>
      )}
    </section>
  )
}
