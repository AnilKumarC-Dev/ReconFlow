import { useEffect, useMemo, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import {
  getRun,
  getRunExceptions,
  getRunResults,
  reasonLabels,
  type ExceptionRecord,
  type MatchResult,
  type NormalizedTrade,
  type Run,
} from '../api/reconflow'
import ApiState from '../components/ApiState'
import './ResultsPage.css'
import '../components/ApiState.css'

const pageSize = 5

function tradeField(trade: NormalizedTrade | null, ...keys: string[]) {
  if (!trade) return ''
  for (const key of keys) {
    const value = trade.sourceFields?.[key]
    if (value !== undefined && value !== '') return value
  }
  return ''
}

function formatDate(value: string | null) {
  if (!value) return '—'
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(new Date(value))
}

function ResultsPage() {
  const [searchParams] = useSearchParams()
  const runId = searchParams.get('run') ?? ''
  const [run, setRun] = useState<Run | null>(null)
  const [results, setResults] = useState<MatchResult[]>([])
  const [exceptions, setExceptions] = useState<ExceptionRecord[]>([])
  const [search, setSearch] = useState('')
  const [resultFilter, setResultFilter] = useState('ALL')
  const [reasonFilter, setReasonFilter] = useState('ALL')
  const [page, setPage] = useState(1)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [reload, setReload] = useState(0)

  useEffect(() => {
    if (!runId) {
      setRun(null)
      setResults([])
      setExceptions([])
      setLoading(false)
      setError('')
      return
    }

    let active = true
    setLoading(true)
    getRun(runId)
      .then(async (loadedRun) => {
        if (loadedRun.status !== 'COMPLETED') {
          return { loadedRun, loadedResults: [], loadedExceptions: [] }
        }
        const [loadedResults, loadedExceptions] = await Promise.all([
          getRunResults(runId),
          getRunExceptions(runId),
        ])
        return { loadedRun, loadedResults, loadedExceptions }
      })
      .then(({ loadedRun, loadedResults, loadedExceptions }) => {
        if (!active) return
        setRun(loadedRun)
        setResults(loadedResults)
        setExceptions(loadedExceptions)
        setError('')
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : 'Could not load run results.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => { active = false }
  }, [runId, reload])

  const filteredResults = useMemo(() => {
    const query = search.trim().toLowerCase()
    return results.filter((result) => {
      const record = result.internalTrade ?? result.externalTrade
      const instrument = record
        ? tradeField(record, 'instrument_id', 'symbol', 'instrumentId')
        : ''
      const matchesSearch =
        !query ||
        result.tradeId.toLowerCase().includes(query) ||
        instrument.toLowerCase().includes(query)
      const matchesResult = resultFilter === 'ALL' || result.status === resultFilter
      const matchesReason = reasonFilter === 'ALL' || result.reasonCodes.includes(reasonFilter)
      return matchesSearch && matchesResult && matchesReason
    })
  }, [reasonFilter, resultFilter, results, search])

  const pageCount = Math.max(1, Math.ceil(filteredResults.length / pageSize))
  const currentPage = Math.min(page, pageCount)
  const start = (currentPage - 1) * pageSize
  const visibleResults = filteredResults.slice(start, start + pageSize)
  const exceptionIdByMatchId = new Map(exceptions.map((exception) => [exception.matchResultId, exception.id]))

  if (!runId) {
    return (
      <section className="api-state" aria-label="No run selected">
        Select a completed run from <Link to="/history">run history</Link> to inspect its results.
      </section>
    )
  }

  return (
    <ApiState
      loading={loading}
      error={error}
      onRetry={() => setReload((current) => current + 1)}
    >
      {run && (
        <div className="results-page">
          <section className="run-summary-bar">
            <div>
              <h2>{run.id}</h2>
              <p>{formatDate(run.startedAt ?? run.createdAt)} · Matching rules {run.ruleVersion}</p>
            </div>
            <span className={`run-status ${run.status.toLowerCase()}`}>{run.status}</span>
            {run.status === 'COMPLETED' && (
              <Link className="button button-outline" to={`/reports?run=${encodeURIComponent(run.id)}`}>
                Export CSV
              </Link>
            )}
          </section>

          {run.status !== 'COMPLETED' ? (
            <section className="api-state">
              {run.status === 'FAILED'
                ? `This run failed: ${run.failureReason ?? 'No failure details are available.'}`
                : `Results will be available when this run completes. Current status: ${run.status}.`}
            </section>
          ) : (
            <section className="results-panel" aria-label="Trade comparisons">
              <div className="results-panel-heading">
                <h2>Trade comparisons ({numberFormat.format(results.length)})</h2>
                <div className="results-filters">
                  <label className="search-field">
                    <span className="sr-only">Search trade reference</span>
                    <input
                      type="search"
                      placeholder="Search trade reference or instrument..."
                      value={search}
                      onChange={(event) => {
                        setSearch(event.target.value)
                        setPage(1)
                      }}
                    />
                  </label>
                  <label>
                    <span className="sr-only">Filter by result</span>
                    <select
                      value={resultFilter}
                      onChange={(event) => {
                        setResultFilter(event.target.value)
                        setPage(1)
                      }}
                    >
                      <option value="ALL">All results</option>
                      <option value="MATCHED">Matched</option>
                      <option value="EXCEPTION">Exception</option>
                    </select>
                  </label>
                  <label>
                    <span className="sr-only">Filter by reason</span>
                    <select
                      value={reasonFilter}
                      onChange={(event) => {
                        setReasonFilter(event.target.value)
                        setPage(1)
                      }}
                    >
                      <option value="ALL">All reasons</option>
                      {Object.entries(reasonLabels).map(([code, label]) => (
                        <option key={code} value={code}>{label}</option>
                      ))}
                    </select>
                  </label>
                </div>
              </div>

              <div className="results-table-scroll" role="region" aria-label="Trade comparison results" tabIndex={0}>
                <table className="results-table">
                  <thead>
                    <tr>
                      <th scope="col">Trade ID</th>
                      <th scope="col">Instrument</th>
                      <th scope="col">Side</th>
                      <th scope="col">Quantity</th>
                      <th scope="col">Result</th>
                    </tr>
                  </thead>
                  <tbody>
                    {visibleResults.map((result) => {
                      const internal = result.internalTrade
                      const external = result.externalTrade
                      const record = internal ?? external
                      const exceptionId = exceptionIdByMatchId.get(result.id)
                      const quantity = internal
                        ? tradeField(internal, 'quantity', 'units')
                        : tradeField(external, 'quantity', 'units')
                      const externalQuantity = tradeField(external, 'quantity', 'units')
                      const tradeLabel = result.status === 'EXCEPTION' && exceptionId ? (
                        <Link
                          className="result-trade-link"
                          to={`/exceptions?exception=${encodeURIComponent(exceptionId)}`}
                        >
                          {result.tradeId}
                        </Link>
                      ) : result.tradeId

                      return (
                        <tr key={result.id}>
                          <td>{tradeLabel}</td>
                          <td>{record ? tradeField(record, 'instrument_id', 'symbol') || record.instrumentId : '—'}</td>
                          <td>{record?.side ?? '—'}</td>
                          <td>
                            {quantity || '—'}
                            {internal && external && quantity !== externalQuantity && (
                              <span className="quantity-comparison"> / {externalQuantity}</span>
                            )}
                          </td>
                          <td>
                            <span className={`comparison-status ${result.status.toLowerCase()}`}>
                              {result.status === 'MATCHED' ? 'Matched' : 'Exception'}
                            </span>
                          </td>
                        </tr>
                      )
                    })}
                    {visibleResults.length === 0 && (
                      <tr><td className="empty-results" colSpan={5}>No results match the selected filters.</td></tr>
                    )}
                  </tbody>
                </table>
              </div>

              <div className="results-pagination" aria-live="polite">
                <span>
                  {filteredResults.length === 0
                    ? 'Showing 0 results'
                    : `Showing ${start + 1}–${Math.min(start + pageSize, filteredResults.length)} of ${filteredResults.length} results`}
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
            </section>
          )}
        </div>
      )}
    </ApiState>
  )
}

const numberFormat = new Intl.NumberFormat('en-IN')

export default ResultsPage
