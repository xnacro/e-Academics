import { useState } from 'react'
import { Icon } from '../../../components/Icon'
import {
  createAcademicYear,
  createDepartment,
  createSemester,
  setCurrentAcademicYear,
  toggleAcademicYearStatus,
  toggleDepartmentStatus,
  toggleSemesterStatus,
  updateDepartment,
} from '../services/adminApi'

export function AcademicsTab({
  token,
  departments,
  academicYears,
  semesters,
  onRefreshAll,
  onNotify,
}) {
  const [busy, setBusy] = useState('')
  const [deptForm, setDeptForm] = useState({ code: '', name: '', description: '' })
  const [editingDept, setEditingDept] = useState(null)
  const [yearForm, setYearForm] = useState({ label: '', startDate: '', endDate: '', current: false })
  const [semForm, setSemForm] = useState({
    academicYearId: academicYears[0] ? String(academicYears[0].id) : '',
    semesterNumber: '1',
    name: '',
    startDate: '',
    endDate: '',
  })

  async function handleCreateDept(e) {
    e.preventDefault()
    setBusy('dept-create')
    try {
      await createDepartment(token, {
        code: deptForm.code.trim(),
        name: deptForm.name.trim(),
        description: deptForm.description.trim() || null,
      })
      setDeptForm({ code: '', name: '', description: '' })
      onNotify('success', 'Department created.')
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusy('')
    }
  }

  async function handleUpdateDept(e) {
    e.preventDefault()
    if (!editingDept) return
    setBusy('dept-edit')
    try {
      await updateDepartment(token, editingDept.id, {
        name: editingDept.name.trim(),
        description: editingDept.description?.trim() || null,
      })
      setEditingDept(null)
      onNotify('success', 'Department updated.')
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusy('')
    }
  }

  async function handleToggleDept(dept) {
    setBusy('dept-' + dept.id)
    try {
      await toggleDepartmentStatus(token, dept.id, !dept.active)
      onNotify('success', `Department ${dept.code} marked ${dept.active ? 'inactive' : 'active'}.`)
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusy('')
    }
  }

  async function handleCreateYear(e) {
    e.preventDefault()
    setBusy('year-create')
    try {
      await createAcademicYear(token, {
        label: yearForm.label.trim(),
        startDate: yearForm.startDate,
        endDate: yearForm.endDate,
        current: yearForm.current,
      })
      setYearForm({ label: '', startDate: '', endDate: '', current: false })
      onNotify('success', 'Academic year created.')
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusy('')
    }
  }

  async function handleSetCurrentYear(year) {
    setBusy('year-cur-' + year.id)
    try {
      await setCurrentAcademicYear(token, year.id)
      onNotify('success', `${year.label} is now the current academic year.`)
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusy('')
    }
  }

  async function handleToggleYear(year) {
    setBusy('year-st-' + year.id)
    try {
      await toggleAcademicYearStatus(token, year.id, !year.active)
      onNotify('success', `Academic year ${year.label} updated.`)
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusy('')
    }
  }

  async function handleCreateSemester(e) {
    e.preventDefault()
    setBusy('sem-create')
    try {
      const targetYearId = semForm.academicYearId || (academicYears[0] ? String(academicYears[0].id) : '')
      await createSemester(token, {
        academicYearId: Number(targetYearId),
        semesterNumber: Number(semForm.semesterNumber),
        name: semForm.name.trim(),
        startDate: semForm.startDate,
        endDate: semForm.endDate,
      })
      setSemForm((prev) => ({ ...prev, name: '', startDate: '', endDate: '' }))
      onNotify('success', 'Semester created.')
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusy('')
    }
  }

  async function handleToggleSemester(sem) {
    setBusy('sem-' + sem.id)
    try {
      await toggleSemesterStatus(token, sem.id, !sem.active)
      onNotify('success', `Semester ${sem.name} updated.`)
      await onRefreshAll()
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusy('')
    }
  }

  return (
    <>
      <div className="adm-card">
        {(busy === 'dept-create' || busy.startsWith('dept-')) && (
          <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
        )}
        <div className="adm-card-header">
          <div className="adm-title-wrap">
            <span className="adm-head-icon" aria-hidden="true"><Icon name="building" /></span>
            <h3 className="adm-title">Departments ({departments.length})</h3>
          </div>
        </div>
        <form onSubmit={handleCreateDept} className="adm-form-grid" style={{ marginBottom: 14 }}>
          <div className="adm-field">
            <label>Code</label>
            <input
              className="adm-input"
              required
              placeholder="CSE_AI_ML"
              value={deptForm.code}
              onChange={(e) => setDeptForm({ ...deptForm, code: e.target.value })}
            />
          </div>
          <div className="adm-field">
            <label>Department Name</label>
            <input
              className="adm-input"
              required
              placeholder="CSE (AI & ML)"
              value={deptForm.name}
              onChange={(e) => setDeptForm({ ...deptForm, name: e.target.value })}
            />
          </div>
          <div className="adm-field">
            <label>Description</label>
            <input
              className="adm-input"
              placeholder="Optional description"
              value={deptForm.description}
              onChange={(e) => setDeptForm({ ...deptForm, description: e.target.value })}
            />
          </div>
          <button type="submit" className="adm-btn adm-btn-primary" disabled={busy === 'dept-create'}>
            {busy === 'dept-create' && <span className="adm-spinner is-sm" aria-hidden="true" />}
            {busy === 'dept-create' ? 'Adding...' : 'Add Department'}
          </button>
        </form>

        <div className="adm-table-wrap">
          <table className="adm-table">
            <thead>
              <tr>
                <th>Code</th>
                <th>Name</th>
                <th>Description</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {departments.map((d) => (
                <tr key={d.id} className={busy === 'dept-' + d.id ? 'adm-row-updating' : ''}>
                  <td className="adm-mono"><strong>{d.code}</strong></td>
                  <td>{d.name}</td>
                  <td className="adm-muted">{d.description || '-'}</td>
                  <td>
                    <span className={`adm-badge ${d.active ? 'adm-badge-green' : 'adm-badge-gray'}`}>
                      {d.active ? 'ACTIVE' : 'INACTIVE'}
                    </span>
                  </td>
                  <td>
                    <div className="adm-row">
                      <button
                        type="button"
                        className="adm-btn adm-btn-sm"
                        onClick={() => setEditingDept({ ...d })}
                      >
                        Edit
                      </button>
                      <button
                        type="button"
                        className={`adm-btn adm-btn-sm ${d.active ? 'adm-btn-danger' : 'adm-btn-success'}`}
                        disabled={busy === 'dept-' + d.id}
                        onClick={() => handleToggleDept(d)}
                      >
                        {busy === 'dept-' + d.id && <span className="adm-spinner is-sm" aria-hidden="true" />}
                        {busy === 'dept-' + d.id ? 'Updating...' : d.active ? 'Deactivate' : 'Activate'}
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <div className="adm-grid-2">
        <div className="adm-card">
          {(busy === 'year-create' || busy.startsWith('year-')) && (
            <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
          )}
          <div className="adm-card-header">
            <div className="adm-title-wrap">
              <span className="adm-head-icon tone-purple" aria-hidden="true"><Icon name="calendar" /></span>
              <h3 className="adm-title">Academic Years ({academicYears.length})</h3>
            </div>
          </div>
          <form onSubmit={handleCreateYear} className="adm-form-grid" style={{ marginBottom: 14 }}>
            <div className="adm-field">
              <label>Label</label>
              <input
                className="adm-input"
                required
                placeholder="2025-2026"
                value={yearForm.label}
                onChange={(e) => setYearForm({ ...yearForm, label: e.target.value })}
              />
            </div>
            <div className="adm-field">
              <label>Start Date</label>
              <input
                className="adm-input"
                type="date"
                required
                value={yearForm.startDate}
                onChange={(e) => setYearForm({ ...yearForm, startDate: e.target.value })}
              />
            </div>
            <div className="adm-field">
              <label>End Date</label>
              <input
                className="adm-input"
                type="date"
                required
                value={yearForm.endDate}
                onChange={(e) => setYearForm({ ...yearForm, endDate: e.target.value })}
              />
            </div>
            <label className="adm-row" style={{ cursor: 'pointer' }}>
              <input
                type="checkbox"
                checked={yearForm.current}
                onChange={(e) => setYearForm({ ...yearForm, current: e.target.checked })}
              />
              <span>Current</span>
            </label>
            <button type="submit" className="adm-btn adm-btn-primary" disabled={busy === 'year-create'}>
              {busy === 'year-create' && <span className="adm-spinner is-sm" aria-hidden="true" />}
              {busy === 'year-create' ? 'Adding...' : 'Add Year'}
            </button>
          </form>

          <div className="adm-table-wrap">
            <table className="adm-table">
              <thead>
                <tr>
                  <th>Label</th>
                  <th>Window</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {academicYears.map((y) => (
                  <tr
                    key={y.id}
                    className={busy === 'year-cur-' + y.id || busy === 'year-st-' + y.id ? 'adm-row-updating' : ''}
                  >
                    <td>
                      <strong>{y.label}</strong>{' '}
                      {y.current && <span className="adm-badge adm-badge-blue">CURRENT</span>}
                    </td>
                    <td className="adm-muted">{y.startDate} → {y.endDate}</td>
                    <td>
                      <span className={`adm-badge ${y.active ? 'adm-badge-green' : 'adm-badge-gray'}`}>
                        {y.active ? 'ACTIVE' : 'INACTIVE'}
                      </span>
                    </td>
                    <td>
                      <div className="adm-row">
                        {!y.current && y.active && (
                          <button
                            type="button"
                            className="adm-btn adm-btn-sm"
                            disabled={busy === 'year-cur-' + y.id}
                            onClick={() => handleSetCurrentYear(y)}
                          >
                            {busy === 'year-cur-' + y.id && <span className="adm-spinner is-sm" aria-hidden="true" />}
                            {busy === 'year-cur-' + y.id ? 'Saving...' : 'Set Current'}
                          </button>
                        )}
                        <button
                          type="button"
                          className={`adm-btn adm-btn-sm ${y.active ? 'adm-btn-danger' : 'adm-btn-success'}`}
                          disabled={busy === 'year-st-' + y.id}
                          onClick={() => handleToggleYear(y)}
                        >
                          {busy === 'year-st-' + y.id && <span className="adm-spinner is-sm" aria-hidden="true" />}
                          {busy === 'year-st-' + y.id ? 'Updating...' : y.active ? 'Disable' : 'Enable'}
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>

        <div className="adm-card">
          {(busy === 'sem-create' || busy.startsWith('sem-')) && (
            <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
          )}
          <div className="adm-card-header">
            <div className="adm-title-wrap">
              <span className="adm-head-icon tone-green" aria-hidden="true"><Icon name="layers" /></span>
              <h3 className="adm-title">Semesters ({semesters.length})</h3>
            </div>
          </div>
          <form onSubmit={handleCreateSemester} className="adm-form-grid" style={{ marginBottom: 14 }}>
            <div className="adm-field">
              <label>Academic Year</label>
              <select
                className="adm-select"
                required
                value={semForm.academicYearId || (academicYears[0] ? String(academicYears[0].id) : '')}
                onChange={(e) => setSemForm({ ...semForm, academicYearId: e.target.value })}
              >
                {academicYears.map((y) => (
                  <option key={y.id} value={y.id}>{y.label}</option>
                ))}
              </select>
            </div>
            <div className="adm-field">
              <label>Number (1-12)</label>
              <input
                className="adm-input"
                type="number"
                min={1}
                max={12}
                required
                value={semForm.semesterNumber}
                onChange={(e) => setSemForm({ ...semForm, semesterNumber: e.target.value })}
              />
            </div>
            <div className="adm-field">
              <label>Name</label>
              <input
                className="adm-input"
                required
                placeholder="Semester 1"
                value={semForm.name}
                onChange={(e) => setSemForm({ ...semForm, name: e.target.value })}
              />
            </div>
            <div className="adm-field">
              <label>Start</label>
              <input
                className="adm-input"
                type="date"
                required
                value={semForm.startDate}
                onChange={(e) => setSemForm({ ...semForm, startDate: e.target.value })}
              />
            </div>
            <div className="adm-field">
              <label>End</label>
              <input
                className="adm-input"
                type="date"
                required
                value={semForm.endDate}
                onChange={(e) => setSemForm({ ...semForm, endDate: e.target.value })}
              />
            </div>
            <button
              type="submit"
              className="adm-btn adm-btn-primary"
              disabled={busy === 'sem-create' || academicYears.length === 0}
            >
              {busy === 'sem-create' && <span className="adm-spinner is-sm" aria-hidden="true" />}
              {busy === 'sem-create' ? 'Adding...' : 'Add Semester'}
            </button>
          </form>

          <div className="adm-table-wrap">
            <table className="adm-table">
              <thead>
                <tr>
                  <th>Year</th>
                  <th>Semester</th>
                  <th>Dates</th>
                  <th>Status</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {semesters.map((s) => (
                  <tr key={s.id} className={busy === 'sem-' + s.id ? 'adm-row-updating' : ''}>
                    <td className="adm-muted">{s.academicYearLabel}</td>
                    <td><strong>#{s.semesterNumber} · {s.name}</strong></td>
                    <td className="adm-muted">{s.startDate} → {s.endDate}</td>
                    <td>
                      <span className={`adm-badge ${s.active ? 'adm-badge-green' : 'adm-badge-gray'}`}>
                        {s.active ? 'ACTIVE' : 'INACTIVE'}
                      </span>
                    </td>
                    <td>
                      <button
                        type="button"
                        className={`adm-btn adm-btn-sm ${s.active ? 'adm-btn-danger' : 'adm-btn-success'}`}
                        disabled={busy === 'sem-' + s.id}
                        onClick={() => handleToggleSemester(s)}
                      >
                        {busy === 'sem-' + s.id && <span className="adm-spinner is-sm" aria-hidden="true" />}
                        {busy === 'sem-' + s.id ? 'Updating...' : s.active ? 'Disable' : 'Enable'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </div>

      {editingDept && (
        <div className="adm-modal-backdrop" role="dialog" aria-modal="true">
          <div className="adm-modal">
            {busy === 'dept-edit' && (
              <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>
            )}
            <div className="adm-card-header">
              <h3 className="adm-title">Edit Department · {editingDept.code}</h3>
              <button type="button" className="adm-btn adm-btn-sm" onClick={() => setEditingDept(null)}>
                Close
              </button>
            </div>
            <form onSubmit={handleUpdateDept} className="adm-field" style={{ gap: 10 }}>
              <div className="adm-field">
                <label>Name</label>
                <input
                  className="adm-input"
                  required
                  value={editingDept.name}
                  onChange={(e) => setEditingDept({ ...editingDept, name: e.target.value })}
                />
              </div>
              <div className="adm-field">
                <label>Description</label>
                <input
                  className="adm-input"
                  value={editingDept.description || ''}
                  onChange={(e) => setEditingDept({ ...editingDept, description: e.target.value })}
                />
              </div>
              <div className="adm-row" style={{ justifyContent: 'flex-end', marginTop: 6 }}>
                <button type="button" className="adm-btn" onClick={() => setEditingDept(null)}>
                  Cancel
                </button>
                <button type="submit" className="adm-btn adm-btn-primary" disabled={busy === 'dept-edit'}>
                  {busy === 'dept-edit' && <span className="adm-spinner is-sm" aria-hidden="true" />}
                  {busy === 'dept-edit' ? 'Saving...' : 'Save Changes'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </>
  )
}
