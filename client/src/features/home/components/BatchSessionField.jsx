import { useId, useState } from 'react'
import { BATCH_SESSION_OPTIONS } from '../../auth/data/campusOptions'

const PRESET_VALUES = new Set(BATCH_SESSION_OPTIONS.map((opt) => opt.value))
const CUSTOM_OPTION = '__CUSTOM__'

/**
 * Reusable Batch / Session selector with preset 4-year engineering cohorts
 * and a custom YYYY-YYYY (or YYYY-YY) input fallback.
 */
export function BatchSessionField({
  value,
  onChange,
  required = false,
  allowAll = false,
  label = 'Batch / Session',
}) {
  const selectId = useId()
  const [customSelected, setCustomSelected] = useState(
    () => Boolean(value) && !PRESET_VALUES.has(value),
  )

  const isCustomValue = Boolean(value) && !PRESET_VALUES.has(value)
  const showCustomInput = customSelected || isCustomValue
  const selectValue = showCustomInput ? CUSTOM_OPTION : (value ?? '')

  function handleSelectChange(event) {
    const next = event.target.value
    if (next === CUSTOM_OPTION) {
      setCustomSelected(true)
      if (!value || PRESET_VALUES.has(value)) {
        onChange('')
      }
      return
    }
    setCustomSelected(false)
    onChange(next)
  }

  return (
    <div className="form-label">
      <label htmlFor={selectId}>
        <span>
          {label}{' '}
          <em className={required ? 'req' : 'opt'}>
            {required ? 'Required' : 'Optional'}
          </em>
        </span>
      </label>

      <select
        id={selectId}
        className="select-box"
        required={required && !showCustomInput}
        value={selectValue}
        onChange={handleSelectChange}
      >
        {allowAll && <option value="">All Batches (Any Session)</option>}
        {!allowAll && required && !showCustomInput && !value && (
          <option value="">Select batch / session</option>
        )}
        {BATCH_SESSION_OPTIONS.map((opt) => (
          <option key={opt.value} value={opt.value}>
            {opt.label}
          </option>
        ))}
        <option value={CUSTOM_OPTION}>Other / Custom Session…</option>
      </select>

      {showCustomInput && (
        <input
          className="solo-input campus-mono"
          style={{ marginTop: 8 }}
          type="text"
          required={required}
          maxLength={20}
          pattern="([0-9]{4}\s*-\s*[0-9]{4}|[0-9]{4}\s*-\s*[0-9]{2})"
          title="Enter YYYY-YYYY or YYYY-YY (e.g. 2025-2029 or 2025-29)"
          placeholder="YYYY-YYYY (e.g. 2021-2025)"
          aria-label="Custom batch session"
          value={value}
          onChange={(e) => onChange(e.target.value)}
        />
      )}
    </div>
  )
}
