export function WorkspaceLoader({
  title = 'Loading your workspace…',
  detail = 'Verifying your saved session and campus profile.',
}) {
  return (
    <div className="screen campus-loader" role="status" aria-live="polite">
      <div className="campus-dots" aria-hidden="true">
        <span className="c-dot c-navy" />
        <span className="c-dot c-blue" />
        <span className="c-dot c-gold" />
        <span className="c-dot c-mint" />
      </div>
      <strong className="campus-loader-title">{title}</strong>
      <p className="campus-loader-reason">{detail}</p>
    </div>
  )
}
