import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getDashboard, type DashboardSummary, type MatchRatePoint } from '../api/reconflow'
import ApiState from '../components/ApiState'
import './DashboardPage.css'
import '../components/ApiState.css'

const numberFormat = new Intl.NumberFormat('en-IN')

const reasonLabels: Record<string, string> = {
  CURRENCY_MISMATCH: 'Currency mismatch',
  INSTRUMENT_MISMATCH: 'Instrument mismatch',
  MISSING_EXTERNAL_TRADE: 'Missing external',
  MISSING_INTERNAL_TRADE: 'Missing internal',
  PRICE_MISMATCH: 'Price mismatch',
  QUANTITY_MISMATCH: 'Quantity mismatch',
  SETTLEMENT_DATE_MISMATCH: 'Settlement date mismatch',
  SIDE_MISMATCH: 'Side mismatch',
}

function formatDate(value: string | null) {
  if (!value) return '—'
  return new Intl.DateTimeFormat(undefined, {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(value))
}

function MatchRateChart({ points }: { points: MatchRatePoint[] }) {
  const chartPoints = points.filter((point) => point.matchRate !== null)
  if (chartPoints.length === 0) {
    return <p className="chart-empty">Completed runs with trades will appear here.</p>
  }

  const rates = chartPoints.map((point) => point.matchRate ?? 0)
  const lowerBound = Math.max(0, Math.floor(Math.min(...rates) - 1))
  const upperBound = Math.min(100, Math.ceil(Math.max(...rates) + 1))
  const span = Math.max(2, upperBound - lowerBound)
  const plotPoints = chartPoints.map((point, index) => {
    const x = chartPoints.length === 1 ? 304 : 52 + (505 * index) / (chartPoints.length - 1)
    const y = 138 - ((point.matchRate! - lowerBound) / span) * 108
    return { x, y, label: `${point.matchRate?.toFixed(2)}%` }
  })
  const line = plotPoints.map(({ x, y }) => `${x},${y}`).join(' ')
  const ticks = [0, 1, 2, 3].map((index) => upperBound - (span * index) / 3)

  return (
    <svg
      className="match-chart"
      role="img"
      aria-label={`Match rates over ${chartPoints.length} recent completed runs: ${rates.map((rate) => `${rate.toFixed(2)}%`).join(', ')}.`}
      viewBox="0 0 600 150"
      preserveAspectRatio="none"
    >
      {ticks.map((rate, index) => {
        const y = 30 + index * 36
        return (
          <g key={`${rate}-${index}`}>
            <text x="0" y={y + 3} className="chart-axis-label">{rate.toFixed(1)}%</text>
            <line x1="42" y1={y} x2="592" y2={y} className="chart-gridline" />
          </g>
        )
      })}
      {plotPoints.length > 1 && <polyline points={line} className="chart-line" />}
      {plotPoints.map(({ x, y, label }, index) => (
        <circle key={`${label}-${index}`} cx={x} cy={y} r="3.5" className="chart-point" />
      ))}
    </svg>
  )
}

function DashboardContent({ dashboard }: { dashboard: DashboardSummary }) {
  const latest = dashboard.latestCompletedRun
  const latestRate = latest && latest.recordCount > 0
    ? ((latest.matchedCount / latest.recordCount) * 100).toFixed(2)
    : null
  const maxReasonCount = Math.max(1, ...dashboard.exceptionBreakdown.map((reason) => reason.exceptionCount))

  return (
    <div className="dashboard-page">
      <section className="metric-grid" aria-label="Latest reconciliation summary">
        <article className="metric-card">
          <h2>Trades compared</h2>
          <strong>{numberFormat.format(latest?.recordCount ?? 0)}</strong>
          <span className="metric-note">{latest ? 'Latest completed run' : 'No completed runs yet'}</span>
        </article>
        <article className="metric-card">
          <h2>Matched</h2>
          <strong>{numberFormat.format(latest?.matchedCount ?? 0)}</strong>
          <span className="metric-note metric-note-positive">
            {latestRate === null ? 'No match rate' : `${latestRate}% match rate`}
          </span>
        </article>
        <article className="metric-card">
          <h2>Exceptions</h2>
          <strong>{numberFormat.format(latest?.exceptionCount ?? 0)}</strong>
          <span className="metric-note metric-note-alert">
            {latest ? `${dashboard.exceptionBreakdown.length} reason types` : 'Latest completed run'}
          </span>
        </article>
        <article className="metric-card">
          <h2>Open reviews</h2>
          <strong>{numberFormat.format(dashboard.openReviewCount + dashboard.inReviewCount)}</strong>
          <span className="metric-note">
            {numberFormat.format(dashboard.resolvedReviewCount)} resolved
          </span>
        </article>
      </section>

      <section className="dashboard-insights" aria-label="Reconciliation analytics">
        <article className="panel match-panel">
          <div className="panel-heading">
            <h2>Match rate over recent runs</h2>
            <p>Percentage of distinct trade references</p>
          </div>
          <MatchRateChart points={dashboard.matchRates} />
        </article>

        <article className="panel breakdown-panel">
          <div className="panel-heading">
            <h2>Exception breakdown</h2>
          </div>
          <div className="breakdown-list">
            {dashboard.exceptionBreakdown.length === 0 ? (
              <p className="chart-empty">No exceptions recorded yet.</p>
            ) : dashboard.exceptionBreakdown.map((item) => {
              const label = reasonLabels[item.reasonCode] ?? item.reasonCode.replaceAll('_', ' ').toLowerCase()
              return (
                <Link
                  className="breakdown-item"
                  key={item.reasonCode}
                  to={`/exceptions?reason=${encodeURIComponent(item.reasonCode)}`}
                  aria-label={`${label}: ${item.exceptionCount} exceptions`}
                >
                  <span className="breakdown-topline">
                    <span>{label}</span>
                    <strong>{numberFormat.format(item.exceptionCount)}</strong>
                  </span>
                  <span className="breakdown-track" aria-hidden="true">
                    <span style={{ width: `${(item.exceptionCount / maxReasonCount) * 100}%` }} />
                  </span>
                </Link>
              )
            })}
          </div>
        </article>
      </section>

      <section className="panel recent-runs-panel">
        <div className="panel-heading">
          <h2>Recent runs</h2>
        </div>
        <div className="table-scroll" role="region" aria-label="Recent reconciliation runs" tabIndex={0}>
          <table className="dashboard-table">
            <thead>
              <tr>
                <th scope="col">Run ID</th>
                <th scope="col">Started</th>
                <th scope="col">Trades</th>
                <th scope="col">Match rate</th>
                <th scope="col">Status</th>
              </tr>
            </thead>
            <tbody>
              {dashboard.recentRuns.map((run) => {
                const rate = run.recordCount > 0
                  ? `${((run.matchedCount / run.recordCount) * 100).toFixed(2)}%`
                  : null
                return (
                  <tr key={run.id}>
                    <td>
                      <Link className="run-link" to={`/reconciliation?run=${encodeURIComponent(run.id)}`}>
                        {run.id}
                      </Link>
                    </td>
                    <td>{formatDate(run.startedAt ?? run.createdAt)}</td>
                    <td>{numberFormat.format(run.recordCount)}</td>
                    <td>{run.status === 'COMPLETED' ? rate ?? '—' : '—'}</td>
                    <td>
                      <span className={`run-status ${run.status.toLowerCase()}`}>{run.status}</span>
                    </td>
                  </tr>
                )
              })}
              {dashboard.recentRuns.length === 0 && (
                <tr><td className="empty-dashboard" colSpan={5}>No reconciliation runs yet.</td></tr>
              )}
            </tbody>
          </table>
        </div>
        <Link className="view-history-link" to="/history">
          View all runs <span aria-hidden="true">→</span>
        </Link>
      </section>
    </div>
  )
}

function DashboardPage() {
  const [dashboard, setDashboard] = useState<DashboardSummary | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [reload, setReload] = useState(0)

  useEffect(() => {
    let active = true
    setLoading(true)
    getDashboard()
      .then((data) => {
        if (active) {
          setDashboard(data)
          setError('')
        }
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : 'Could not load dashboard data.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => { active = false }
  }, [reload])

  return (
    <ApiState
      loading={loading}
      error={error}
      onRetry={() => setReload((current) => current + 1)}
    >
      {dashboard && <DashboardContent dashboard={dashboard} />}
    </ApiState>
  )
}

export default DashboardPage
