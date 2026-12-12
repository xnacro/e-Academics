import { useEffect, useId, useMemo, useRef, useState } from 'react'
import { Icon } from '../../../components/Icon'
import {
  formatDepartmentLabel,
  formatDepartmentList,
  formatSubjectType,
  shortBatch,
} from '../utils/campusFormat'

function formatShortSemester(cls) {
  if (cls.semesterNumber) return `Sem ${cls.semesterNumber}`
  if (!cls.semesterName) return ''
  return String(cls.semesterName).replace(/\bSemester\b/i, 'Sem').trim()
}

function formatShortSession(cls) {
  return cls.batchLabel ? shortBatch(cls.batchLabel) : 'All'
}

export function SubjectPicker({
  classes,
  value,
  onChange,
  placeholder = 'Select a subject',
  ariaLabel = 'Subject',
}) {
  const [open, setOpen] = useState(false)
  const [query, setQuery] = useState('')
  const [activeIndex, setActiveIndex] = useState(0)

  const containerRef = useRef(null)
  const triggerRef = useRef(null)
  const searchInputRef = useRef(null)
  const listboxId = useId()

  const selected = useMemo(
    () => (classes || []).find((c) => String(c.id) === String(value)) || null,
    [classes, value],
  )

  const filteredClasses = useMemo(() => {
    const items = classes || []
    const needle = query.trim().toLowerCase()
    if (!needle) return items
    return items.filter((c) => {
      const branches = formatDepartmentList(c.allowedDepartments).toLowerCase()
      const rawCodes = (c.allowedDepartments || []).map((d) => (d.code || '').toLowerCase()).join(' ')
      return (
        (c.subjectName || '').toLowerCase().includes(needle) ||
        (c.subjectCode || '').toLowerCase().includes(needle) ||
        branches.includes(needle) ||
        rawCodes.includes(needle) ||
        (c.semesterName || '').toLowerCase().includes(needle) ||
        formatShortSemester(c).toLowerCase().includes(needle) ||
        (c.batchLabel || '').toLowerCase().includes(needle) ||
        shortBatch(c.batchLabel).toLowerCase().includes(needle) ||
        (c.joinCode || '').toLowerCase().includes(needle)
      )
    })
  }, [classes, query])

  function closeMenu({ restoreFocus = false } = {}) {
    setOpen(false)
    setQuery('')
    if (restoreFocus) {
      requestAnimationFrame(() => triggerRef.current?.focus())
    }
  }

  function openMenu() {
    const selectedIdx = (classes || []).findIndex((c) => String(c.id) === String(value))
    setActiveIndex(selectedIdx >= 0 ? selectedIdx : 0)
    setQuery('')
    setOpen(true)
  }

  function toggleMenu() {
    if (open) {
      closeMenu()
    } else {
      openMenu()
    }
  }

  function selectOption(cls) {
    onChange(String(cls.id))
    closeMenu({ restoreFocus: true })
  }

  useEffect(() => {
    if (!open) return undefined

    if ((classes || []).length >= 5) {
      requestAnimationFrame(() => searchInputRef.current?.focus())
    }

    const handlePointerDown = (event) => {
      if (containerRef.current?.contains(event.target)) return
      setOpen(false)
      setQuery('')
    }

    document.addEventListener('mousedown', handlePointerDown)
    document.addEventListener('touchstart', handlePointerDown)

    return () => {
      document.removeEventListener('mousedown', handlePointerDown)
      document.removeEventListener('touchstart', handlePointerDown)
    }
  }, [open, classes])

  function handleKeyDown(event) {
    if (!open) {
      if (event.key === 'ArrowDown' || event.key === 'ArrowUp' || event.key === 'Enter' || event.key === ' ') {
        event.preventDefault()
        openMenu()
      }
      return
    }

    if (event.key === 'Escape') {
      event.preventDefault()
      closeMenu({ restoreFocus: true })
      return
    }

    if (filteredClasses.length === 0) return

    if (event.key === 'ArrowDown') {
      event.preventDefault()
      setActiveIndex((idx) => (idx + 1) % filteredClasses.length)
    } else if (event.key === 'ArrowUp') {
      event.preventDefault()
      setActiveIndex((idx) => (idx - 1 + filteredClasses.length) % filteredClasses.length)
    } else if (event.key === 'Enter') {
      event.preventDefault()
      const chosen = filteredClasses[Math.min(activeIndex, filteredClasses.length - 1)]
      if (chosen) selectOption(chosen)
    }
  }

  const totalCount = (classes || []).length
  const showSearch = totalCount >= 5
  const selectedBranches = selected ? formatDepartmentList(selected.allowedDepartments) : ''
  const selectedTitle = selected
    ? [selected.subjectName, selectedBranches].filter(Boolean).join(' · ')
    : ''

  return (
    <div
      ref={containerRef}
      className={`subject-picker ${open ? 'is-open' : ''}`}
      onKeyDown={handleKeyDown}
    >
      <button
        ref={triggerRef}
        type="button"
        className={`subject-picker-trigger ${open ? 'is-open' : ''}`}
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-controls={open ? listboxId : undefined}
        aria-label={ariaLabel}
        title={selectedTitle || undefined}
        onClick={toggleMenu}
      >
        <span className="subject-picker-summary">
          {selected ? (
            <>
              <span className="subject-picker-summary-name">{selected.subjectName}</span>
              {selectedBranches && (
                <span className="subject-picker-summary-branch"> · {selectedBranches}</span>
              )}
            </>
          ) : (
            <span className="subject-picker-placeholder">{placeholder}</span>
          )}
        </span>

        <span className={`subject-picker-chevron ${open ? 'is-open' : ''}`} aria-hidden="true">
          <Icon name="chevron" />
        </span>
      </button>

      {open && (
        <div className="subject-picker-popover">
          <div className="subject-picker-popover-head">
            <span className="subject-picker-eyebrow">SELECT CLASS &amp; TARGET BRANCH</span>
            <span className="subject-picker-count">{totalCount}</span>
          </div>

          {showSearch && (
            <div className="subject-picker-search">
              <Icon name="search" />
              <input
                ref={searchInputRef}
                type="text"
                placeholder="Search subject, code, or branch…"
                value={query}
                onChange={(e) => {
                  setQuery(e.target.value)
                  setActiveIndex(0)
                }}
              />
            </div>
          )}

          <div
            id={listboxId}
            role="listbox"
            aria-label={ariaLabel}
            className="subject-picker-list"
          >
            {filteredClasses.length === 0 ? (
              <div className="subject-picker-empty">No matching subjects found.</div>
            ) : (
              filteredClasses.map((c, idx) => {
                const isSelected = String(c.id) === String(value)
                const isHighlighted = idx === activeIndex
                const isLab = c.subjectType === 'LAB'
                const shortSemester = formatShortSemester(c)
                const shortSession = formatShortSession(c)
                return (
                  <button
                    key={c.id}
                    type="button"
                    role="option"
                    aria-selected={isSelected}
                    className={`subject-picker-option ${isSelected ? 'is-selected' : ''} ${isHighlighted ? 'is-highlighted' : ''
                      }`}
                    onMouseEnter={() => setActiveIndex(idx)}
                    onClick={() => selectOption(c)}
                  >
                    <span
                      className={`subject-picker-option-icon ${isLab ? 'tone-purple' : 'tone-blue'}`}
                      aria-hidden="true"
                    >
                      <Icon name={isLab ? 'code' : 'book'} />
                    </span>

                    <div className="subject-picker-option-body">
                      <div className="subject-picker-option-kicker">
                        {c.subjectCode && (
                          <span
                            className="subject-picker-kicker-code campus-mono"
                            title={`Subject Code: ${c.subjectCode}`}
                          >
                            {c.subjectCode}
                          </span>
                        )}
                        {c.subjectCode && (
                          <span className="subject-picker-kicker-sep" aria-hidden="true">·</span>
                        )}
                        <span className={`subject-picker-kicker-type ${isLab ? 'is-lab' : ''}`}>
                          {formatSubjectType(c.subjectType)}
                        </span>
                      </div>

                      <div className="subject-picker-option-name">{c.subjectName}</div>

                      {(c.allowedDepartments || []).length > 0 && (
                        <div className="subject-picker-branches">
                          {c.allowedDepartments.map((d) => (
                            <span key={d.id} className="subject-picker-branch">
                              {formatDepartmentLabel(d)}
                            </span>
                          ))}
                        </div>
                      )}

                      <div className="subject-picker-meta-group">
                        {shortSemester && (
                          <span
                            className="subject-picker-meta-item"
                            title={c.semesterName || shortSemester}
                          >
                            <Icon name="cap" />
                            <span>{shortSemester}</span>
                          </span>
                        )}
                        <span
                          className="subject-picker-meta-item"
                          title={c.batchLabel ? `Session ${c.batchLabel}` : 'All Sessions'}
                        >
                          <Icon name="calendar" />
                          <span>{shortSession}</span>
                        </span>
                      </div>
                    </div>

                    {isSelected && (
                      <span className="subject-picker-check" aria-hidden="true">
                        <Icon name="check" />
                      </span>
                    )}
                  </button>
                )
              })
            )}
          </div>
        </div>
      )}
    </div>
  )
}
