import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { downloadRunReport, getReportRuns, type Run } from '../api/reconflow'
import ApiState from '../components/ApiState'
import './ReportsPage.css'
import '../components/ApiState.css'

type ExportRecord = {
  fileName: string
  runId: string
  generatedAt: string
}

function ReportsPage() {
  const [searchParams] = useSearchParams()
  const runFromQuery = searchParams.get('run')
  const [runs, setRuns] = useState<Run[]>([])
  const [selectedRunId, setSelectedRunId] = useState('')
  const [exports, setExports] = useState<ExportRecord[]>([])
  const [feedback, setFeedback] = useState('')
  const [loadError, setLoadError] = useState('')
  const [exportError, setExportError] = useState('')
  const [loading, setLoading] = useState(true)
  const [exporting, setExporting] = useState(false)
  const [reload, setReload] = useState(0)
  const completedRuns = runs.filter((run) => run.status === 'COMPLETED')

  useEffect(() => {
    let active = true
    setLoading(true)
    getReportRuns()
      .then((items) => {
        if (!active) return
        const completed = items.filter((run) => run.status === 'COMPLETED')
        setRuns(items)
        setSelectedRunId(
          completed.some((run) => run.id === runFromQuery)
            ? runFromQuery!
            : completed[0]?.id ?? '',
        )
        setLoadError('')
      })
      .catch((reason: unknown) => {
        if (active) setLoadError(reason instanceof Error ? reason.message : 'Could not load report runs.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => { active = false }
  }, [runFromQuery, reload])

  async function exportRun(runId: string) {
    setExportError('')
    setFeedback('')
    setExporting(true)
    try {
      const { blob, fileName } = await downloadRunReport(runId)
      const url = URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = fileName
      document.body.append(link)
      link.click()
      link.remove()
      window.setTimeout(() => URL.revokeObjectURL(url), 1000)
      const generatedAt = new Date().toISOString()
      setExports((current) => [
        { fileName, runId, generatedAt },
        ...current.filter((item) => item.runId !== runId),
      ])
      setFeedback(`${fileName} downloaded. The export was recorded by the reporting service.`)
    } catch (reason: unknown) {
      setExportError(reason instanceof Error ? reason.message : 'Could not export this report.')
    } finally {
      setExporting(false)
    }
  }

  return (
    <ApiState
      loading={loading}
      error={loadError}
      onRetry={() => setReload((current) => current + 1)}
    >
      <div className="reports-page">
        <section className="report-generator" aria-label="Generate CSV report">
          <h2>Generate CSV report</h2>
          <p>Select a completed run to export its comparisons, original source fields, and current review status.</p>
          <div className="report-form-row">
            <label>
              <span>Reconciliation run</span>
              <select
                value={selectedRunId}
                onChange={(event) => setSelectedRunId(event.target.value)}
                disabled={completedRuns.length === 0}
              >
                {completedRuns.length === 0 && <option value="">No completed runs available</option>}
                {completedRuns.map((run) => (
                  <option key={run.id} value={run.id}>
                    {run.id} · {new Date(run.completedAt ?? run.createdAt).toLocaleString()}
                  </option>
                ))}
              </select>
            </label>
            <button
              className="button button-primary"
              type="button"
              disabled={!selectedRunId || exporting}
              onClick={() => void exportRun(selectedRunId)}
            >
              {exporting ? 'Exporting…' : 'Export CSV'}
            </button>
          </div>
          {feedback && <p className="report-feedback" role="status">{feedback}</p>}
          {exportError && <p className="form-feedback error" role="alert">{exportError}</p>}
        </section>

        <section className="exports-panel" aria-label="Recent exports">
          <h2>Recent exports this session</h2>
          <div className="exports-table-scroll" role="region" aria-label="Recent report exports" tabIndex={0}>
            <table className="exports-table">
              <thead>
                <tr>
                  <th scope="col">Report</th>
                  <th scope="col">Run ID</th>
                  <th scope="col">Generated</th>
                  <th scope="col">Format</th>
                </tr>
              </thead>
              <tbody>
                {exports.map((item) => (
                  <tr key={`${item.runId}-${item.generatedAt}`}>
                    <td>
                      <button
                        className="export-file-link"
                        type="button"
                        disabled={exporting}
                        onClick={() => void exportRun(item.runId)}
                      >
                        {item.fileName}
                      </button>
                    </td>
                    <td>{item.runId}</td>
                    <td>{new Date(item.generatedAt).toLocaleString()}</td>
                    <td>CSV</td>
                  </tr>
                ))}
                {exports.length === 0 && (
                  <tr><td className="exports-empty" colSpan={4}>No reports have been exported in this session.</td></tr>
                )}
              </tbody>
            </table>
          </div>
        </section>
      </div>
    </ApiState>
  )
}

export default ReportsPage
