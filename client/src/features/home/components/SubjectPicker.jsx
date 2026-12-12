import { useCallback, useEffect, useId, useMemo, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { Icon } from '../../../components/Icon'
import {
  formatDepartmentLabel,
  formatDepartmentList,
  formatSubjectType,
  shortBatch,
} from '../utils/campusFormat'

function formatSessionPeriod(cls) {
  const sem = cls.semesterName || (cls.semesterNumber ? `Semester ${cls.semesterNumber}` : '')
  const session = cls.batchLabel ? `Session ${shortBatch(cls.batchLabel)}` : 'All Sessions'
  return [sem, session].filter(Boolean).join(' · ')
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
  const [menuStyle, setMenuStyle] = useState(null)
  const [activeIndex, setActiveIndex] = useState(0)

  const triggerRef = useRef(null)
  const menuRef = useRef(null)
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
        (c.batchLabel || '').toLowerCase().includes(needle) ||
        (c.joinCode || '').toLowerCase().includes(needle)
      )
    })
  }, [classes, query])

  const computeMenuPosition = useCallback(() => {
    const el = triggerRef.current
    if (!el) return null
    const rect = el.getBoundingClientRect()
    const viewportW = window.innerWidth
    const viewportH = window.innerHeight
    const width = Math.min(Math.max(rect.width, 350), viewportW - 24)
    const left = Math.max(12, Math.min(rect.left, viewportW - width - 12))
    const spaceBelow = viewportH - rect.bottom - 12
    const spaceAbove = rect.top - 12
    const openUpward = spaceBelow < 220 && spaceAbove > spaceBelow
    const maxHeight = Math.max(170, Math.min(320, (openUpward ? spaceAbove : spaceBelow) - 48))

    if (openUpward) {
      return {
        left,
        width,
        bottom: viewportH - rect.top + 8,
        maxHeight,
        openUpward: true,
      }
    }
    return {
      left,
      width,
      top: rect.bottom + 8,
      maxHeight,
      openUpward: false,
    }
  }, [])

  function closeMenu({ restoreFocus = false } = {}) {
    setOpen(false)
    setQuery('')
    if (restoreFocus) {
      requestAnimationFrame(() => triggerRef.current?.focus())
    }
  }

  function openMenu() {
    const pos = computeMenuPosition()
    setMenuStyle(pos)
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
      if (triggerRef.current?.contains(event.target) || menuRef.current?.contains(event.target)) {
        return
      }
      setOpen(false)
      setQuery('')
    }

    const handleReposition = () => {
      const next = computeMenuPosition()
      if (next) setMenuStyle(next)
    }

    document.addEventListener('mousedown', handlePointerDown)
    document.addEventListener('touchstart', handlePointerDown)
    window.addEventListener('resize', handleReposition)
    window.addEventListener('scroll', handleReposition, true)

    return () => {
      document.removeEventListener('mousedown', handlePointerDown)
      document.removeEventListener('touchstart', handlePointerDown)
      window.removeEventListener('resize', handleReposition)
      window.removeEventListener('scroll', handleReposition, true)
    }
  }, [open, classes, computeMenuPosition])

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
  const selectedIsLab = selected?.subjectType === 'LAB'

  return (
    <div className="subject-picker" onKeyDown={handleKeyDown}>
      <button
        ref={triggerRef}
        type="button"
        className={`subject-picker-trigger ${open ? 'is-open' : ''}`}
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-controls={open ? listboxId : undefined}
        aria-label={ariaLabel}
        onClick={toggleMenu}
      >
        <span
          className={`subject-picker-icon ${selectedIsLab ? 'tone-purple' : 'tone-amber'}`}
          aria-hidden="true"
        >
          <Icon name={selectedIsLab ? 'code' : 'book'} />
        </span>

        <div className="subject-picker-value">
          {selected ? (
            <>
              <div className="subject-picker-top">
                <span className="subject-picker-title">{selected.subjectName}</span>
                {selected.subjectCode && (
                  <span className="subject-picker-code campus-mono">Code: {selected.subjectCode}</span>
                )}
                {selectedIsLab && <span className="subject-picker-type">Lab</span>}
              </div>
              <div className="subject-picker-sub">
                {(selected.allowedDepartments || []).map((d) => (
                  <span key={d.id} className="subject-picker-branch">
                    {formatDepartmentLabel(d)}
                  </span>
                ))}
              </div>
              <div className="subject-picker-meta-row">
                <span className="subject-picker-meta">{formatSessionPeriod(selected)}</span>
              </div>
            </>
          ) : (
            <span className="subject-picker-placeholder">{placeholder}</span>
          )}
        </div>

        <span className={`subject-picker-chevron ${open ? 'is-open' : ''}`} aria-hidden="true">
          <Icon name="chevron" />
        </span>
      </button>

      {open && menuStyle && createPortal(
        <div
          ref={menuRef}
          className={`subject-picker-popover ${menuStyle.openUpward ? 'is-up' : ''}`}
          style={{
            left: `${menuStyle.left}px`,
            width: `${menuStyle.width}px`,
            ...(menuStyle.top !== undefined ? { top: `${menuStyle.top}px` } : {}),
            ...(menuStyle.bottom !== undefined ? { bottom: `${menuStyle.bottom}px` } : {}),
          }}
        >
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
            style={{ maxHeight: `${menuStyle.maxHeight}px` }}
          >
            {filteredClasses.length === 0 ? (
              <div className="subject-picker-empty">No matching subjects found.</div>
            ) : (
              filteredClasses.map((c, idx) => {
                const isSelected = String(c.id) === String(value)
                const isHighlighted = idx === activeIndex
                const isLab = c.subjectType === 'LAB'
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
                      className={`subject-picker-option-icon ${isLab ? 'tone-purple' : 'tone-amber'}`}
                      aria-hidden="true"
                    >
                      <Icon name={isLab ? 'code' : 'book'} />
                    </span>

                    <div className="subject-picker-option-body">
                      <div className="subject-picker-option-head">
                        <span className="subject-picker-option-name">{c.subjectName}</span>
                        <span className="subject-picker-type">
                          {formatSubjectType(c.subjectType)}
                        </span>
                      </div>

                      <div className="subject-picker-sub">
                        {(c.allowedDepartments || []).map((d) => (
                          <span key={d.id} className="subject-picker-branch">
                            {formatDepartmentLabel(d)}
                          </span>
                        ))}
                      </div>

                      <div className="subject-picker-meta-row">
                        <span className="subject-picker-meta">{formatSessionPeriod(c)}</span>
                        {c.subjectCode && (
                          <span className="subject-picker-code campus-mono">Code: {c.subjectCode}</span>
                        )}
                        {c.joinCode && (
                          <span className="subject-picker-code campus-mono">Join: {c.joinCode}</span>
                        )}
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
        </div>,
        document.body,
      )}
    </div>
  )
}
