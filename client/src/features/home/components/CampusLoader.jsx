import { Icon } from '../../../components/Icon'

export function ButtonSpinner({ size = 'md' }) {
  return (
    <span
      className={`campus-btn-spinner ${size === 'sm' ? 'is-sm' : ''}`}
      aria-hidden="true"
    />
  )
}

export function CardAsyncRibbon({ active, label = '' }) {
  if (!active) return null
  return (
    <div className="campus-card-ribbon" role="status" aria-live="polite">
      <div className="campus-ribbon-track" aria-hidden="true">
        <span className="campus-ribbon-bar" />
      </div>
      {label && (
        <span className="campus-ribbon-pill">
          <ButtonSpinner size="sm" />
          <span>{label}</span>
        </span>
      )}
    </div>
  )
}

export function StatusSnackbar({ toast, onDismiss }) {
  if (!toast?.message) return null
  const tone = toast.type || 'success'
  return (
    <div className="campus-snackbar-wrap" aria-live="polite" aria-atomic="true">
      <div className={`campus-snackbar tone-${tone}`} role="status">
        <span className="campus-snackbar-icon" aria-hidden="true">
          {tone === 'info' ? (
            <ButtonSpinner size="sm" />
          ) : (
            <Icon name={tone === 'error' ? 'lock' : 'check'} />
          )}
        </span>
        <span className="campus-snackbar-text">{toast.message}</span>
        {onDismiss && (
          <button
            type="button"
            className="campus-snackbar-close"
            onClick={onDismiss}
            aria-label="Dismiss notification"
          >
            ×
          </button>
        )}
      </div>
    </div>
  )
}

export function AsyncProgressBar({ active, label = 'Updating…' }) {
  if (!active) return null
  return (
    <div className="campus-async-status" role="status" aria-live="polite">
      <div className="campus-async-track" aria-hidden="true">
        <span className="campus-async-bar" />
      </div>
      <span className="campus-async-pill">
        <span className="campus-spin" aria-hidden="true">
          <Icon name="refresh" />
        </span>
        <span>{label}</span>
      </span>
    </div>
  )
}

export function SectionSkeleton({ variant = 'analytics', label = 'Loading…' }) {
  return (
    <div className="campus-section-loader" role="status" aria-live="polite">
      <div className="campus-section-loader-head">
        <div className="campus-dots campus-dots-compact" aria-hidden="true">
          <span className="c-dot c-navy" />
          <span className="c-dot c-blue" />
          <span className="c-dot c-gold" />
          <span className="c-dot c-mint" />
        </div>
        <span className="campus-section-loader-label">{label}</span>
      </div>

      {variant === 'calendar' ? (
        <div className="campus-skeleton-stack" aria-hidden="true">
          <div className="campus-skeleton-block is-calendar" />
          <div className="campus-skeleton-block is-detail" />
        </div>
      ) : variant === 'compact-list' ? (
        <div className="campus-skeleton-stack" aria-hidden="true">
          {Array.from({ length: 3 }).map((_, idx) => (
            <span key={idx} className="campus-skeleton-block is-row" />
          ))}
        </div>
      ) : (
        <div className="campus-skeleton-stack" aria-hidden="true">
          <div className={variant === 'sheet' ? 'campus-skeleton-kpis is-3' : 'campus-skeleton-kpis'}>
            {Array.from({ length: variant === 'sheet' ? 3 : 4 }).map((_, idx) => (
              <span key={idx} className="campus-skeleton-block is-kpi" />
            ))}
          </div>
          {Array.from({ length: 3 }).map((_, idx) => (
            <span key={idx} className="campus-skeleton-block is-row" />
          ))}
        </div>
      )}
    </div>
  )
}
