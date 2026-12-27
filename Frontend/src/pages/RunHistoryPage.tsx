import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { getAllRuns, type Run, type RunStatus } from '../api/reconflow'
import ApiState from '../components/ApiState'
import './RunHistoryPage.css'
import '../components/ApiState.css'

const pageSize = 5

const statusLabels: Record<RunStatus, string> = {
  PENDING: 'Pending',
  RUNNING: 'Running',
  COMPLETED: 'Completed',
  FAILED: 'Failed',
}

function formatDate(value: string | null) {
  if (!value) return '—'
  return new Intl.DateTimeFormat(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(value))
}

function RunHistoryPage() {
  const [runs, setRuns] = useState<Run[]>([])
  const [statusFilter, setStatusFilter] = useState('ALL')
  const [page, setPage] = useState(1)
  const [selectedRunId, setSelectedRunId] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [reload, setReload] = useState(0)

  useEffect(() => {
    let active = true
    setLoading(true)
    getAllRuns()
      .then((items) => {
        if (active) {
          setRuns(items)
          setError('')
        }
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : 'Could not load run history.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => { active = false }
  }, [reload])

  const filteredRuns = useMemo(
    () => runs.filter((run) => statusFilter === 'ALL' || run.status === statusFilter),
    [runs, statusFilter],
  )
  const pageCount = Math.max(1, Math.ceil(filteredRuns.length / pageSize))
  const currentPage = Math.min(page, pageCount)
  const start = (currentPage - 1) * pageSize
  const visibleRuns = filteredRuns.slice(start, start + pageSize)
  const selectedRun = runs.find((run) => run.id === selectedRunId)
  const numberFormat = new Intl.NumberFormat('en-IN')

  return (
    <ApiState
      loading={loading}
      error={error}
      onRetry={() => setReload((current) => current + 1)}
    >
      <section className="history-panel" aria-label="All reconciliation runs">
        <div className="history-heading">
          <h2>All reconciliation runs</h2>
          <label>
            <span className="sr-only">Filter runs by status</span>
            <select
              value={statusFilter}
              onChange={(event) => {
                setStatusFilter(event.target.value)
                setPage(1)
                setSelectedRunId('')
              }}
            >
              <option value="ALL">All statuses</option>
              <option value="PENDING">Pending</option>
              <option value="RUNNING">Running</option>
              <option value="COMPLETED">Completed</option>
              <option value="FAILED">Failed</option>
            </select>
          </label>
        </div>

        <div className="history-table-scroll" role="region" aria-label="Reconciliation run history" tabIndex={0}>
          <table className="history-table">
            <thead>
              <tr>
                <th scope="col">Run ID</th>
                <th scope="col">Started</th>
                <th scope="col">Records</th>
                <th scope="col">Exceptions</th>
                <th scope="col">Status</th>
              </tr>
            </thead>
            <tbody>
              {visibleRuns.map((run) => (
                <tr className={selectedRunId === run.id ? 'selected' : ''} key={run.id}>
                  <td>
                    <button
                      className="history-run-link"
                      type="button"
                      aria-pressed={selectedRunId === run.id}
                      onClick={() => setSelectedRunId(run.id)}
                    >
                      {run.id}
                    </button>
                  </td>
                  <td>{formatDate(run.startedAt ?? run.createdAt)}</td>
                  <td>{run.status === 'COMPLETED' ? numberFormat.format(run.recordCount) : '—'}</td>
                  <td>{run.status === 'COMPLETED' ? numberFormat.format(run.exceptionCount) : '—'}</td>
                  <td>
                    <span className={`history-status ${run.status.toLowerCase()}`}>
                      {statusLabels[run.status]}
                    </span>
                  </td>
                </tr>
              ))}
              {visibleRuns.length === 0 && (
                <tr><td className="history-empty" colSpan={5}>No runs match this status.</td></tr>
              )}
            </tbody>
          </table>
        </div>

        <div className="history-pagination" aria-live="polite">
          <span>
            {filteredRuns.length === 0
              ? 'Showing 0 runs'
              : `Showing ${start + 1}–${Math.min(start + pageSize, filteredRuns.length)} of ${filteredRuns.length} runs`}
          </span>
          <div>
            <button type="button" disabled={currentPage <= 1} onClick={() => setPage(currentPage - 1)}>
              Previous
            </button>
            <button type="button" disabled={currentPage >= pageCount} onClick={() => setPage(currentPage + 1)}>
              Next <span aria-hidden="true">→</span>
            </button>
          </div>
        </div>

        <section className="run-details" aria-label="Run details" aria-live="polite">
          {selectedRun ? (
            <>
              <div className="run-details-heading">
                <div>
                  <h3>{selectedRun.id}</h3>
                  <p>{formatDate(selectedRun.startedAt ?? selectedRun.createdAt)}</p>
                </div>
                <span className={`history-status ${selectedRun.status.toLowerCase()}`}>
                  {statusLabels[selectedRun.status]}
                </span>
              </div>
              <dl className="run-details-grid">
                <div><dt>Rule version</dt><dd>{selectedRun.ruleVersion}</dd></div>
                <div><dt>Records</dt><dd>{selectedRun.status === 'COMPLETED' ? numberFormat.format(selectedRun.recordCount) : '—'}</dd></div>
                <div><dt>Matched</dt><dd>{selectedRun.status === 'COMPLETED' ? numberFormat.format(selectedRun.matchedCount) : '—'}</dd></div>
                <div><dt>Exceptions</dt><dd>{selectedRun.status === 'COMPLETED' ? numberFormat.format(selectedRun.exceptionCount) : '—'}</dd></div>
                <div><dt>Internal feed ID</dt><dd>{selectedRun.internalFileId ?? '—'}</dd></div>
                <div><dt>External feed ID</dt><dd>{selectedRun.externalFileId ?? '—'}</dd></div>
              </dl>
              {selectedRun.failureReason && (
                <p className="run-failure-reason"><strong>Failure reason:</strong> {selectedRun.failureReason}</p>
              )}
              {selectedRun.status === 'COMPLETED' && (
                <div className="run-detail-links">
                  <Link to={`/reconciliation?run=${encodeURIComponent(selectedRun.id)}`}>View results</Link>
                  {selectedRun.exceptionCount > 0 && (
                    <Link to={`/exceptions?run=${encodeURIComponent(selectedRun.id)}`}>Review exceptions</Link>
                  )}
                </div>
              )}
            </>
          ) : (
            <>
              <h3>Run details</h3>
              <p>Select a run to view its rule version, input files, results, and failure details.</p>
            </>
          )}
        </section>
      </section>
    </ApiState>
  )
}

export default RunHistoryPage
