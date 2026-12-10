export function WorkspaceLoader({ label = 'Loading your campus…' }) {
  return (
    <div className="screen campus-loader" role="status" aria-live="polite">
      <svg className="google-spinner" viewBox="0 0 44 44" aria-hidden="true">
        <circle className="google-spinner-track" cx="22" cy="22" r="18" />
        <circle className="google-spinner-arc" cx="22" cy="22" r="18" />
      </svg>
      <p className="campus-loader-label">{label}</p>
    </div>
  )
}
