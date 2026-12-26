import { useState } from 'react'
import { Icon } from '../../../components/Icon'
import { formatClassOptionLabel } from '../../home/utils/campusFormat'
import { downloadAttendanceCsv, listAttendanceSessions } from '../services/adminApi'

export function SessionsTab({
  token,
  faculty,
  classes,
  sessions,
  onSessionsChange,
  onNotify,
}) {
  const [filters, setFilters] = useState({
    facultyClassId: '',
    facultyId: '',
    status: '',
    fromDate: '',
    toDate: '',
  })
  const [busy, setBusy] = useState('')

  async function applyFilters(nextFilters = filters) {
    setBusy('filter')
    try {
      const data = await listAttendanceSessions(token, nextFilters)
      onSessionsChange(data)
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusy('')
    }
  }

  async function handleExportCsv() {
    setBusy('export')
    try {
      await downloadAttendanceCsv(token, {
        facultyClassId: filters.facultyClassId,
        facultyId: filters.facultyId,
        fromDate: filters.fromDate,
        toDate: filters.toDate,
      })
      onNotify('success', 'Downloaded attendance CSV report.')
    } catch (err) {
      onNotify('error', err.message)
    } finally {
      setBusy('')
    }
  }

  return (
    <>
      <div className="adm-card">
        {busy && <div className="adm-async-track" aria-hidden="true"><span className="adm-async-bar" /></div>}
        <div className="adm-card-header">
          <div className="adm-title-wrap">
            <span className="adm-head-icon" aria-hidden="true"><Icon name="clipboard" /></span>
            <div>
              <h3 className="adm-title">Attendance Sessions & Excel/CSV Export ({sessions.length})</h3>
              <span className="adm-muted">
                Filter live/past sessions across classes and export Excel-compatible reports labeled Normal (Regular) vs Extra.
              </span>
            </div>
          </div>
          <button
            type="button"
            className="adm-btn adm-btn-success"
            disabled={busy === 'export'}
            onClick={handleExportCsv}
          >
            {busy === 'export' ? <span className="adm-spinner is-sm" aria-hidden="true" /> : <Icon name="download" />}
            {busy === 'export' ? 'Exporting...' : 'Download Excel CSV'}
          </button>
        </div>

        <div className="adm-form-grid" style={{ marginBottom: 14 }}>
          <div className="adm-field">
            <label>Class / Subject</label>
            <select
              className="adm-select"
              value={filters.facultyClassId}
              onChange={(e) => setFilters({ ...filters, facultyClassId: e.target.value })}
            >
              <option value="">All Classes</option>
              {classes.map((c) => (
                <option key={c.id} value={c.id}>
                  {formatClassOptionLabel(c)} - {c.facultyDisplayName}
                </option>
              ))}
            </select>
          </div>
          <div className="adm-field">
            <label>Faculty</label>
            <select
              className="adm-select"
              value={filters.facultyId}
              onChange={(e) => setFilters({ ...filters, facultyId: e.target.value })}
            >
              <option value="">All Faculty</option>
              {faculty.map((f) => (
                <option key={f.id} value={f.id}>
                  {f.displayName} ({f.departmentCode})
                </option>
              ))}
            </select>
          </div>
          <div className="adm-field">
            <label>Status</label>
            <select
              className="adm-select"
              value={filters.status}
              onChange={(e) => setFilters({ ...filters, status: e.target.value })}
            >
              <option value="">All</option>
              <option value="OPEN">OPEN</option>
              <option value="CLOSED">CLOSED</option>
              <option value="CANCELLED">CANCELLED</option>
            </select>
          </div>
          <div className="adm-field">
            <label>From Date</label>
            <input
              type="date"
              className="adm-input"
              value={filters.fromDate}
              onChange={(e) => setFilters({ ...filters, fromDate: e.target.value })}
            />
          </div>
          <div className="adm-field">
            <label>To Date</label>
            <input
              type="date"
              className="adm-input"
              value={filters.toDate}
              onChange={(e) => setFilters({ ...filters, toDate: e.target.value })}
            />
          </div>
          <button
            type="button"
            className="adm-btn adm-btn-primary"
            disabled={busy === 'filter'}
            onClick={() => applyFilters()}
          >
            {busy === 'filter' && <span className="adm-spinner is-sm" aria-hidden="true" />}
            {busy === 'filter' ? 'Filtering...' : 'Apply Filters'}
          </button>
        </div>

        <div className="adm-table-wrap">
          <table className="adm-table">
            <thead>
              <tr>
                <th>Date / Time</th>
                <th>Subject</th>
                <th>Faculty</th>
                <th>Departments</th>
                <th>Class Mode</th>
                <th>Headcount</th>
                <th>Status</th>
              </tr>
            </thead>
            <tbody>
              {sessions.length === 0 ? (
                <tr>
                  <td colSpan={7} className="adm-muted">No attendance sessions recorded yet.</td>
                </tr>
              ) : (
                sessions.map((s) => (
                  <tr key={s.id}>
                    <td>
                      <div><strong>{s.sessionDate}</strong></div>
                      <div className="adm-muted">{s.scheduledStart} – {s.scheduledEnd}</div>
                    </td>
                    <td>
                      <div><strong>{s.subjectName}</strong></div>
                      <div className="adm-muted">{s.roomLabel || 'No room'} · {s.topicCovered || '-'}</div>
                    </td>
                    <td>{s.facultyDisplayName}</td>
                    <td>
                      <div className="adm-row" style={{ gap: 4 }}>
                        {(s.allowedDepartments || []).map((d) => (
                          <span key={d.id} className="adm-badge adm-badge-gray">{d.code}</span>
                        ))}
                      </div>
                    </td>
                    <td>
                      <span
                        className={`adm-badge ${
                          s.sessionType === 'REGULAR' ? 'adm-badge-blue' : 'adm-badge-amber'
                        }`}
                      >
                        {s.classModeLabel}
                      </span>
                    </td>
                    <td>{s.physicalHeadcount ?? '-'}</td>
                    <td>
                      <span
                        className={`adm-badge ${
                          s.status === 'OPEN'
                            ? 'adm-badge-green'
                            : s.status === 'CLOSED'
                              ? 'adm-badge-gray'
                              : 'adm-badge-red'
                        }`}
                      >
                        {s.status}
                      </span>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      <div className="adm-card">
        <div className="adm-card-header">
          <div className="adm-title-wrap">
            <span className="adm-head-icon tone-purple" aria-hidden="true"><Icon name="book" /></span>
            <h3 className="adm-title">Active Class Offerings ({classes.length})</h3>
          </div>
        </div>
        <div className="adm-table-wrap">
          <table className="adm-table">
            <thead>
              <tr>
                <th>Subject</th>
                <th>Type</th>
                <th>Faculty</th>
                <th>Branches / Batch</th>
                <th>Visibility</th>
                <th>Join Code</th>
              </tr>
            </thead>
            <tbody>
              {classes.length === 0 ? (
                <tr>
                  <td colSpan={6} className="adm-muted">No faculty classes created yet.</td>
                </tr>
              ) : (
                classes.map((c) => (
                  <tr key={c.id}>
                    <td>
                      <div><strong>{c.subjectName}</strong></div>
                      <div className="adm-muted">{c.subjectCode || 'No code'} · {c.semesterName}</div>
                    </td>
                    <td><span className="adm-badge adm-badge-gray">{c.subjectType}</span></td>
                    <td>{c.facultyDisplayName}</td>
                    <td>
                      <div className="adm-row" style={{ gap: 4 }}>
                        {(c.allowedDepartments || []).map((d) => (
                          <span key={d.id} className="adm-badge adm-badge-blue">{d.code}</span>
                        ))}
                        {c.batchLabel && <span className="adm-muted">· {c.batchLabel}</span>}
                      </div>
                    </td>
                    <td>
                      <span className={`adm-badge ${c.openToDepartments ? 'adm-badge-green' : 'adm-badge-amber'}`}>
                        {c.openToDepartments ? 'Open to Branches' : 'Code Channel'}
                      </span>
                    </td>
                    <td className="adm-mono"><strong>{c.joinCode}</strong></td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </>
  )
}
