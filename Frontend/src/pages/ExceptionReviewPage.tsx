import { useEffect, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import {
  getAllRuns,
  getException,
  getExceptionHistory,
  getExceptionSuggestions,
  getRunExceptions,
  reasonLabels,
  updateException,
  type ExceptionHistoryEvent,
  type ExceptionRecord,
  type ExceptionStatus,
  type ExceptionSuggestionResponse,
  type Run,
} from '../api/reconflow'
import ApiState from '../components/ApiState'
import './ExceptionReviewPage.css'
import '../components/ApiState.css'

const fieldRows = [
  { label: 'Trade ID', keys: ['tradeId'] },
  { label: 'Instrument', keys: ['instrument_id', 'symbol', 'instrumentId'] },
  { label: 'Side', keys: ['side', 'action'] },
  { label: 'Quantity', keys: ['quantity', 'units'] },
  { label: 'Price', keys: ['price', 'unit_price'] },
  { label: 'Currency', keys: ['currency', 'ccy'] },
  { label: 'Settlement', keys: ['settlement_date', 'settle_date', 'settlementDate'] },
] as const

const resolutionReasons = [
  { value: 'TIMING_DIFFERENCE', label: 'Timing difference' },
  { value: 'SOURCE_CORRECTION_REQUESTED', label: 'Source correction requested' },
  { value: 'OTHER', label: 'Other' },
]
const resolutionReasonLabels = Object.fromEntries(
  resolutionReasons.map((reason) => [reason.value, reason.label]),
)
const mismatchReasonByLabel: Record<string, string> = {
  Instrument: 'INSTRUMENT_MISMATCH',
  Side: 'SIDE_MISMATCH',
  Quantity: 'QUANTITY_MISMATCH',
  Price: 'PRICE_MISMATCH',
  Currency: 'CURRENCY_MISMATCH',
  Settlement: 'SETTLEMENT_DATE_MISMATCH',
}

function tradeValue(
  trade: ExceptionRecord['internalTrade'],
  keys: readonly string[],
) {
  if (!trade) return undefined
  for (const key of keys) {
    const sourceValue = trade.sourceFields?.[key]
    if (sourceValue) return sourceValue
  }
  const normalizedValue = keys.includes('tradeId')
    ? trade.tradeId
    : keys.includes('instrumentId')
      ? trade.instrumentId
      : keys.includes('side')
        ? trade.side
        : keys.includes('settlementDate')
          ? trade.settlementDate
          : undefined
  return normalizedValue === undefined ? undefined : String(normalizedValue)
}

function formatFieldValue(value: string | undefined, label: string) {
  if (!value) return 'Missing record'
  if (label !== 'Settlement') return value
  const date = new Date(`${value}T00:00:00.000Z`)
  return Number.isNaN(date.valueOf())
    ? value
    : new Intl.DateTimeFormat('en-GB', {
        day: '2-digit',
        month: 'short',
        year: 'numeric',
        timeZone: 'UTC',
      }).format(date)
}

function formatTimestamp(value: string) {
  return new Intl.DateTimeFormat(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    timeZoneName: 'short',
  }).format(new Date(value))
}

function reasonDescription(
  code: string,
  exception: ExceptionRecord,
) {
  const internal = exception.internalTrade
  const external = exception.externalTrade
  if (code === 'QUANTITY_MISMATCH') {
    return `Internal quantity ${tradeValue(internal, ['quantity', 'units']) ?? 'missing'} · External quantity ${tradeValue(external, ['quantity', 'units']) ?? 'missing'}.`
  }
  if (code === 'PRICE_MISMATCH') {
    const internalCurrency = tradeValue(internal, ['currency', 'ccy'])
    const externalCurrency = tradeValue(external, ['currency', 'ccy'])
    return `Internal price ${internalCurrency ?? ''} ${tradeValue(internal, ['price', 'unit_price']) ?? 'missing'} · External price ${externalCurrency ?? ''} ${tradeValue(external, ['price', 'unit_price']) ?? 'missing'}.`
  }
  return reasonLabels[code] ?? code.replaceAll('_', ' ').toLowerCase()
}

function ExceptionQueue({
  selectedRunId,
  reasonFilter,
  onSelectException,
  onClearReason,
}: {
  selectedRunId: string
  reasonFilter: string
  onSelectException: (runId: string, exceptionId: string) => void
  onClearReason: (runId: string) => void
}) {
  const [runs, setRuns] = useState<Run[]>([])
  const [exceptions, setExceptions] = useState<ExceptionRecord[]>([])
  const [activeRunId, setActiveRunId] = useState(selectedRunId)
  const [statusFilter, setStatusFilter] = useState('ALL')
  const [loadingRuns, setLoadingRuns] = useState(true)
  const [loadingExceptions, setLoadingExceptions] = useState(false)
  const [error, setError] = useState('')
  const [reload, setReload] = useState(0)
  const [runReload, setRunReload] = useState(0)

  useEffect(() => {
    let active = true
    setLoadingRuns(true)
    getAllRuns()
      .then((items) => {
        if (!active) return
        setRuns(items)
        const nextRunId = selectedRunId && items.some((run) => run.id === selectedRunId)
          ? selectedRunId
          : items.find((run) => run.status === 'COMPLETED' && run.exceptionCount > 0)?.id ?? ''
        setActiveRunId(nextRunId)
        setError('')
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : 'Could not load reconciliation runs.')
      })
      .finally(() => {
        if (active) setLoadingRuns(false)
      })
    return () => { active = false }
  }, [selectedRunId, runReload])

  useEffect(() => {
    if (!activeRunId) {
      setExceptions([])
      return
    }
    let active = true
    setLoadingExceptions(true)
    getRunExceptions(activeRunId)
      .then((items) => {
        if (active) {
          setExceptions(items)
          setError('')
        }
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : 'Could not load run exceptions.')
      })
      .finally(() => {
        if (active) setLoadingExceptions(false)
      })
    return () => { active = false }
  }, [activeRunId, reload])

  const visibleExceptions = exceptions.filter((exception) => {
    const matchesStatus = statusFilter === 'ALL' || exception.status === statusFilter
    const matchesReason = !reasonFilter || exception.reasonCodes.includes(reasonFilter)
    return matchesStatus && matchesReason
  })
  const loading = loadingRuns || loadingExceptions

  return (
    <ApiState
      loading={loading}
      error={error}
      onRetry={() => {
        setReload((current) => current + 1)
        setRunReload((current) => current + 1)
      }}
    >
      <section className="exception-queue-panel" aria-label="Exception review queue">
        <div className="exception-queue-heading">
          <div>
            <h2>Exception review queue</h2>
            <p>Select a completed run to review its open discrepancies.</p>
          </div>
          {reasonFilter && (
            <button type="button" className="clear-reason-filter" onClick={() => onClearReason(activeRunId)}>
              Clear reason filter
            </button>
          )}
        </div>
        <div className="exception-queue-filters">
          <label>
            <span>Reconciliation run</span>
            <select value={activeRunId} onChange={(event) => setActiveRunId(event.target.value)}>
              <option value="">Select a completed run</option>
              {runs.filter((run) => run.status === 'COMPLETED').map((run) => (
                <option key={run.id} value={run.id}>
                  {run.id} · {formatTimestamp(run.completedAt ?? run.createdAt)}
                </option>
              ))}
            </select>
          </label>
          <label>
            <span>Review status</span>
            <select value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}>
              <option value="ALL">All statuses</option>
              <option value="OPEN">Open</option>
              <option value="IN_REVIEW">In review</option>
              <option value="RESOLVED">Resolved</option>
            </select>
          </label>
        </div>
        {reasonFilter && (
          <p className="active-reason-filter">
            Reason: {reasonLabels[reasonFilter] ?? reasonFilter.replaceAll('_', ' ').toLowerCase()}
          </p>
        )}
        <div className="comparison-table-scroll" role="region" aria-label="Run exceptions" tabIndex={0}>
          <table className="exception-queue-table">
            <thead>
              <tr>
                <th scope="col">Trade ID</th>
                <th scope="col">Reasons</th>
                <th scope="col">Review status</th>
                <th scope="col">Updated</th>
              </tr>
            </thead>
            <tbody>
              {visibleExceptions.map((exception) => (
                <tr key={exception.id}>
                  <td>
                    <button
                      className="exception-queue-link"
                      type="button"
                      onClick={() => onSelectException(activeRunId, exception.id)}
                    >
                      {exception.tradeId}
                    </button>
                  </td>
                  <td>{exception.reasonCodes.map((code) => reasonLabels[code] ?? code).join(', ')}</td>
                  <td><span className={`review-status ${exception.status.toLowerCase()}`}>{exception.status.replace('_', ' ')}</span></td>
                  <td>{formatTimestamp(exception.updatedAt)}</td>
                </tr>
              ))}
              {!activeRunId && (
                <tr><td className="queue-empty" colSpan={4}>No completed runs are available to review.</td></tr>
              )}
              {activeRunId && visibleExceptions.length === 0 && (
                <tr><td className="queue-empty" colSpan={4}>No exceptions match these filters.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      </section>
    </ApiState>
  )
}

function ExceptionDetail({ exceptionId }: { exceptionId: string }) {
  const [exception, setException] = useState<ExceptionRecord | null>(null)
  const [history, setHistory] = useState<ExceptionHistoryEvent[]>([])
  const [suggestions, setSuggestions] = useState<ExceptionSuggestionResponse | null>(null)
  const [draftStatus, setDraftStatus] = useState<ExceptionStatus>('OPEN')
  const [draftNote, setDraftNote] = useState('')
  const [draftResolutionReason, setDraftResolutionReason] = useState('')
  const [reopenReason, setReopenReason] = useState('')
  const [feedback, setFeedback] = useState('')
  const [error, setError] = useState('')
  const [suggestionError, setSuggestionError] = useState('')
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [reload, setReload] = useState(0)
  const [searchParams] = useSearchParams()
  const requestedRun = searchParams.get('run')

  useEffect(() => {
    let active = true
    setLoading(true)
    Promise.all([getException(exceptionId), getExceptionHistory(exceptionId)])
      .then(([loadedException, loadedHistory]) => {
        if (!active) return
        setException(loadedException)
        setHistory(loadedHistory)
        setDraftStatus(loadedException.status)
        setDraftResolutionReason(loadedException.resolutionReason ?? '')
        setDraftNote('')
        setError('')
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : 'Could not load exception details.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => { active = false }
  }, [exceptionId, reload])

  useEffect(() => {
    let active = true
    getExceptionSuggestions(exceptionId)
      .then((response) => {
        if (active) {
          setSuggestions(response)
          setSuggestionError('')
        }
      })
      .catch((reason: unknown) => {
        if (active) setSuggestionError(reason instanceof Error ? reason.message : 'Suggestions are unavailable.')
      })
    return () => { active = false }
  }, [exceptionId, reload])

  async function handleSave(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!exception) return
    setError('')
    setFeedback('')
    const statusChanged = draftStatus !== exception.status
    const note = draftNote.trim()
    const update: { status?: ExceptionStatus; note?: string; reason?: string } = {}
    if (statusChanged) update.status = draftStatus
    if (note) update.note = note

    if (statusChanged && draftStatus === 'RESOLVED') {
      if (!draftResolutionReason) {
        setError('Choose a resolution reason before resolving this exception.')
        return
      }
      if (!note) {
        setError('Add an investigation note before resolving this exception.')
        return
      }
      update.reason = draftResolutionReason
    }
    if (exception.status === 'RESOLVED' && statusChanged) {
      if (draftStatus !== 'OPEN') {
        setError('A resolved exception can only be reopened as OPEN.')
        return
      }
      if (!reopenReason.trim()) {
        setError('Enter a reason for reopening this exception.')
        return
      }
      update.reason = reopenReason.trim()
    }
    if (!statusChanged && !note) {
      setError('There are no changes to save.')
      return
    }

    setSaving(true)
    try {
      await updateException(exceptionId, update)
      const [updatedException, updatedHistory] = await Promise.all([
        getException(exceptionId),
        getExceptionHistory(exceptionId),
      ])
      setException(updatedException)
      setHistory(updatedHistory)
      setDraftStatus(updatedException.status)
      setDraftResolutionReason(updatedException.resolutionReason ?? '')
      setDraftNote('')
      setReopenReason('')
      setFeedback('Review update saved.')
    } catch (reason: unknown) {
      setError(reason instanceof Error ? reason.message : 'Could not save the exception update.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <ApiState
      loading={loading}
      error={error}
      onRetry={() => setReload((current) => current + 1)}
    >
      {exception && (
        <div className="exception-page">
          <section className="exception-summary-bar">
            <div>
              <h2>{exception.tradeId} / {exception.reasonCodes.map((code) => reasonLabels[code] ?? code).join(', ')}</h2>
              <p>{exception.runId} · Exception {exception.id}</p>
            </div>
            <span className={`review-status ${exception.status.toLowerCase()}`}>
              {exception.status.replace('_', ' ')}
            </span>
          </section>

          <div className="exception-layout">
            <section className="comparison-panel" aria-label="Compare source records">
              <h2>Compare source records</h2>
              <div className="comparison-table-scroll" role="region" aria-label="Source record comparison" tabIndex={0}>
                <table className="exception-comparison-table">
                  <thead>
                    <tr><th scope="col">Field</th><th scope="col">Internal</th><th scope="col">External</th></tr>
                  </thead>
                  <tbody>
                    {fieldRows.map(({ label, keys }) => {
                      const internalValue = tradeValue(exception.internalTrade, keys)
                      const externalValue = tradeValue(exception.externalTrade, keys)
                      const changed = !exception.internalTrade
                        || !exception.externalTrade
                        || exception.reasonCodes.includes(mismatchReasonByLabel[label] ?? '')
                      return (
                        <tr className={changed ? 'field-difference' : ''} key={label}>
                          <th scope="row">{label}</th>
                          <td>{formatFieldValue(internalValue, label)}</td>
                          <td>{formatFieldValue(externalValue, label)}</td>
                        </tr>
                      )
                    })}
                  </tbody>
                </table>
              </div>

              <div className="reason-list" aria-label="Exception reasons">
                {exception.reasonCodes.map((code) => (
                  <article className="reason-card" key={code}>
                    <h3>{reasonLabels[code] ?? code}</h3>
                    <p>{reasonDescription(code, exception)}</p>
                  </article>
                ))}
              </div>

              <section className="suggestions-panel" aria-label="Review suggestions">
                <h2>Suggested next steps</h2>
                <p className="suggestions-disclaimer">
                  Local rule-based suggestions for analyst review; no external AI service is used.
                </p>
                {suggestionError ? (
                  <p className="form-feedback error" role="alert">{suggestionError}</p>
                ) : suggestions ? (
                  <ul>
                    {suggestions.suggestions.map((suggestion) => (
                      <li key={suggestion.code}>
                        <strong>{suggestion.title}</strong>
                        <span>{suggestion.nextStep}</span>
                      </li>
                    ))}
                  </ul>
                ) : <p className="suggestions-loading" role="status">Loading suggestions…</p>}
              </section>
              <Link className="back-to-results" to={`/exceptions?run=${encodeURIComponent(requestedRun ?? exception.runId)}`}>
                ← Back to exception queue
              </Link>
            </section>

            <section className="review-panel" aria-label="Review workflow">
              <h2>Review workflow</h2>
              <form noValidate onSubmit={handleSave}>
                <label className="form-field">
                  <span>Review status</span>
                  <select
                    value={draftStatus}
                    onChange={(event) => {
                      const value = event.target.value
                      if (value === 'OPEN' || value === 'IN_REVIEW' || value === 'RESOLVED') setDraftStatus(value)
                    }}
                  >
                    {exception.status === 'RESOLVED' ? (
                      <>
                        <option value="RESOLVED">Resolved</option>
                        <option value="OPEN">Open (reopen)</option>
                      </>
                    ) : (
                      <>
                        <option value="OPEN">Open</option>
                        <option value="IN_REVIEW">In review</option>
                        <option value="RESOLVED">Resolved</option>
                      </>
                    )}
                  </select>
                </label>

                {draftStatus === 'RESOLVED' && exception.status !== 'RESOLVED' && (
                  <label className="form-field">
                    <span>Resolution reason <b aria-hidden="true">*</b></span>
                    <select
                      value={draftResolutionReason}
                      onChange={(event) => setDraftResolutionReason(event.target.value)}
                      required
                    >
                      <option value="">Select a reason</option>
                      {resolutionReasons.map((reason) => (
                        <option key={reason.value} value={reason.value}>{reason.label}</option>
                      ))}
                    </select>
                  </label>
                )}

                {exception.status === 'RESOLVED' && draftStatus === 'OPEN' && (
                  <label className="form-field">
                    <span>Reason for reopening <b aria-hidden="true">*</b></span>
                    <input
                      type="text"
                      value={reopenReason}
                      onChange={(event) => setReopenReason(event.target.value)}
                      placeholder="Explain why this exception is being reopened"
                      required
                    />
                  </label>
                )}

                <label className="form-field">
                  <span>Investigation note{draftStatus === 'RESOLVED' && <b aria-hidden="true"> *</b>}</span>
                  <textarea
                    rows={4}
                    value={draftNote}
                    onChange={(event) => setDraftNote(event.target.value)}
                    placeholder="Add a note to the investigation history..."
                    required={draftStatus === 'RESOLVED' && exception.status !== 'RESOLVED'}
                  />
                </label>

                {error && <p className="form-feedback error" role="alert">{error}</p>}
                {feedback && <p className="form-feedback success" role="status">{feedback}</p>}
                <button className="button button-primary save-review-button" type="submit" disabled={saving}>
                  {saving ? 'Saving…' : 'Save update'}
                </button>
              </form>

              <div className="activity-section">
                <h3>Activity</h3>
                {history.length === 0 ? (
                  <p className="activity-empty">No review activity has been recorded yet.</p>
                ) : (
                  <ol className="activity-list">
                    {history.map((activity) => (
                      <li key={activity.id}>
                        <time dateTime={activity.occurredAt}>{formatTimestamp(activity.occurredAt)}</time>
                        <span className="activity-actor">{activity.actor}</span>
                        {activity.eventType === 'NOTE_ADDED' ? (
                          <>
                            <p>Investigation note added.</p>
                            {activity.note && <blockquote>{activity.note}</blockquote>}
                          </>
                        ) : (
                          <p>
                            {activity.previousStatus === 'RESOLVED' && activity.newStatus === 'OPEN'
                              ? `Reopened with reason: ${activity.reason ?? 'No reason supplied'}.`
                              : `Moved from ${activity.previousStatus.replace('_', ' ')} to ${activity.newStatus.replace('_', ' ')}${activity.reason ? ` · ${resolutionReasonLabels[activity.reason] ?? activity.reason}` : ''}.`}
                          </p>
                        )}
                      </li>
                    ))}
                  </ol>
                )}
              </div>
            </section>
          </div>
        </div>
      )}
    </ApiState>
  )
}

function ExceptionReviewPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const exceptionId = searchParams.get('exception')
  const runId = searchParams.get('run') ?? ''
  const reasonFilter = searchParams.get('reason') ?? ''

  if (exceptionId) return <ExceptionDetail key={exceptionId} exceptionId={exceptionId} />

  return (
    <ExceptionQueue
      key={`${runId}-${reasonFilter}`}
      selectedRunId={runId}
      reasonFilter={reasonFilter}
      onSelectException={(selectedRunId, selectedExceptionId) => {
        setSearchParams({ run: selectedRunId, exception: selectedExceptionId })
      }}
      onClearReason={(selectedRunId) => {
        if (selectedRunId) setSearchParams({ run: selectedRunId })
        else setSearchParams({})
      }}
    />
  )
}

export default ExceptionReviewPage
