import { useRef, useState, type DragEvent, type ChangeEvent } from 'react'
import Papa from 'papaparse'
import { useNavigate } from 'react-router-dom'
import { createRun, getRun, startRun, uploadFeed } from '../api/reconflow'
import './ImportPage.css'
import '../components/ApiState.css'

const feedDefinitions = {
  internal: {
    label: 'Internal trade feed',
    description: 'Records from your internal trading system',
    headers: ['trade_id', 'instrument_id', 'side', 'quantity', 'price', 'currency', 'settlement_date'],
  },
  external: {
    label: 'External trade feed',
    description: 'Records from the external source',
    headers: ['reference', 'symbol', 'action', 'units', 'unit_price', 'ccy', 'settle_date'],
  },
} as const

type FeedId = keyof typeof feedDefinitions
type ValidationIssue = { row?: number; field: string; message: string }
type FeedFile = {
  file: File
  status: 'checking' | 'valid' | 'invalid'
  recordCount: number
  issues: ValidationIssue[]
  issueCount?: number
  issuesTruncated?: boolean
}
type ParsedTrade = Record<string, string>

const commonFieldByHeader: Record<string, string> = {
  trade_id: 'trade_id',
  reference: 'trade_id',
  instrument_id: 'instrument_id',
  symbol: 'instrument_id',
  side: 'side',
  action: 'side',
  quantity: 'quantity',
  units: 'quantity',
  price: 'price',
  unit_price: 'price',
  currency: 'currency',
  ccy: 'currency',
  settlement_date: 'settlement_date',
  settle_date: 'settlement_date',
}

function validateRows(feed: FeedId, rows: ParsedTrade[]): ValidationIssue[] {
  const issues: ValidationIssue[] = []
  const fields = feedDefinitions[feed].headers
  const referenceHeader = fields[0]
  const firstSeen = new Map<string, number>()

  rows.forEach((row, index) => {
    const rowNumber = index + 2
    const normalized = Object.fromEntries(
      Object.entries(row).map(([field, value]) => [field, (value ?? '').trim()]),
    )

    fields.forEach((field) => {
      if (!normalized[field]) {
        issues.push({ row: rowNumber, field: commonFieldByHeader[field], message: 'Value is required.' })
      }
    })

    const reference = normalized[referenceHeader]
    if (reference) {
      const previousRow = firstSeen.get(reference)
      if (previousRow !== undefined) {
        issues.push({
          row: previousRow,
          field: 'trade_id',
          message: `Duplicate trade reference "${reference}" also appears on row ${rowNumber}.`,
        })
        issues.push({
          row: rowNumber,
          field: 'trade_id',
          message: `Duplicate trade reference "${reference}" first appeared on row ${previousRow}.`,
        })
      } else {
        firstSeen.set(reference, rowNumber)
      }
    }

    const side = normalized[fields[2]].toUpperCase()
    if (side && side !== 'BUY' && side !== 'SELL') {
      issues.push({ row: rowNumber, field: 'side', message: 'Side must be BUY or SELL.' })
    }

    const quantity = normalized[fields[3]]
    if (quantity && (!/^\d+$/.test(quantity) || !Number.isSafeInteger(Number(quantity)) || Number(quantity) <= 0)) {
      issues.push({ row: rowNumber, field: 'quantity', message: 'Quantity must be a positive whole number.' })
    }

    const price = normalized[fields[4]]
    if (
      price &&
      (!/^(?:\d+(?:\.\d*)?|\.\d+)$/.test(price) || !Number.isFinite(Number(price)) || Number(price) <= 0)
    ) {
      issues.push({ row: rowNumber, field: 'price', message: 'Price must be a positive decimal number.' })
    }

    const currency = normalized[fields[5]]
    if (currency && !/^[A-Za-z]{3}$/.test(currency)) {
      issues.push({ row: rowNumber, field: 'currency', message: 'Currency must be a three-letter code.' })
    }

    const settlementDate = normalized[fields[6]]
    if (settlementDate && !isCalendarDate(settlementDate)) {
      issues.push({
        row: rowNumber,
        field: 'settlement_date',
        message: 'Date must be a valid calendar date in YYYY-MM-DD format.',
      })
    }
  })

  return issues
}

function isCalendarDate(value: string) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false
  const date = new Date(`${value}T00:00:00.000Z`)
  return !Number.isNaN(date.valueOf()) && date.toISOString().slice(0, 10) === value
}

function formatBytes(bytes: number) {
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`
}

function ImportPage() {
  const navigate = useNavigate()
  const [feeds, setFeeds] = useState<Record<FeedId, FeedFile | null>>({
    internal: null,
    external: null,
  })
  const [notice, setNotice] = useState('')
  const [runId, setRunId] = useState<string | null>(null)
  const [starting, setStarting] = useState(false)
  const [error, setError] = useState('')
  const parseTokens = useRef<Record<FeedId, number>>({ internal: 0, external: 0 })

  const canStart = feeds.internal?.status === 'valid' && feeds.external?.status === 'valid'
  const hasFiles = Boolean(feeds.internal || feeds.external)
  const currentStep = canStart ? 3 : hasFiles ? 2 : 1

  function parseFile(feed: FeedId, file: File) {
    const token = ++parseTokens.current[feed]
    setRunId(null)
    setNotice('')
    setError('')
    setFeeds((current) => ({
      ...current,
      [feed]: { file, status: 'checking', recordCount: 0, issues: [] },
    }))

    if (!file.name.toLowerCase().endsWith('.csv')) {
      setFeeds((current) => ({
        ...current,
        [feed]: {
          file,
          status: 'invalid',
          recordCount: 0,
          issues: [{ field: 'file', message: 'Choose a CSV file.' }],
        },
      }))
      return
    }

    if (file.size === 0) {
      setFeeds((current) => ({
        ...current,
        [feed]: {
          file,
          status: 'invalid',
          recordCount: 0,
          issues: [{ field: 'file', message: 'The file is empty.' }],
        },
      }))
      return
    }

    Papa.parse<ParsedTrade>(file, {
      header: true,
      skipEmptyLines: 'greedy',
      transformHeader: (header) => header.trim(),
      complete: (result) => {
        if (parseTokens.current[feed] !== token) return

        const issues: ValidationIssue[] = []
        const parsedHeaders = result.meta.fields ?? []
        const missingHeaders = feedDefinitions[feed].headers.filter((header) => !parsedHeaders.includes(header))

        missingHeaders.forEach((header) => {
          issues.push({ field: header, message: `Required column "${header}" is missing.` })
        })
        result.errors.forEach((error) => {
          issues.push({
            row: typeof error.row === 'number' ? error.row + 2 : undefined,
            field: 'CSV',
            message: error.message,
          })
        })

        if (result.data.length === 0) {
          issues.push({ field: 'file', message: 'The file contains no trade records.' })
        }

        if (missingHeaders.length === 0) {
          issues.push(...validateRows(feed, result.data))
        }

        setFeeds((current) => ({
          ...current,
          [feed]: {
            file,
            status: issues.length === 0 ? 'valid' : 'invalid',
            recordCount: result.data.length,
            issues,
          },
        }))
      },
    })
  }

  function handleFileChange(feed: FeedId, event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    if (file) parseFile(feed, file)
    event.target.value = ''
  }

  function handleDrop(feed: FeedId, event: DragEvent<HTMLLabelElement>) {
    event.preventDefault()
    const file = event.dataTransfer.files[0]
    if (file) parseFile(feed, file)
  }

  function removeFile(feed: FeedId) {
    parseTokens.current[feed] += 1
    setRunId(null)
    setFeeds((current) => ({ ...current, [feed]: null }))
    setNotice('')
  }

  function displayServerValidation(feed: FeedId, response: Awaited<ReturnType<typeof uploadFeed>>) {
    setFeeds((current) => {
      const selected = current[feed]
      if (!selected) return current
      return {
        ...current,
        [feed]: {
          ...selected,
          status: response.valid ? 'valid' : 'invalid',
          recordCount: response.recordCount,
          issueCount: response.issueCount,
          issuesTruncated: response.issuesTruncated,
          issues: response.issues.map((issue) => ({
            row: issue.rowNumber ?? undefined,
            field: issue.field,
            message: issue.message,
          })),
        },
      }
    })
  }

  async function handleStartRun() {
    if (!canStart) return
    setStarting(true)
    setError('')
    setNotice('Creating the run and validating both feeds on the server…')
    let matchingStarted = false
    try {
      let activeRunId = runId
      if (activeRunId) {
        const existingRun = await getRun(activeRunId)
        if (existingRun.status === 'COMPLETED') {
          navigate(`/reconciliation?run=${encodeURIComponent(existingRun.id)}`)
          return
        }
        if (existingRun.status === 'RUNNING') {
          setNotice(`Run ${existingRun.id} is still processing. Check run history for updates.`)
          return
        }
        if (existingRun.status === 'FAILED') {
          setNotice('The previous run failed. Creating a new run attempt…')
          activeRunId = null
          setRunId(null)
        }
      }
      if (!activeRunId) {
        const run = await createRun()
        activeRunId = run.id
        setRunId(run.id)
      }

      const internal = feeds.internal
      const external = feeds.external
      if (!internal || !external) return
      const uploadedInternal = await uploadFeed(activeRunId, 'INTERNAL', internal.file)
      displayServerValidation('internal', uploadedInternal)
      const uploadedExternal = await uploadFeed(activeRunId, 'EXTERNAL', external.file)
      displayServerValidation('external', uploadedExternal)

      if (!uploadedInternal.valid || !uploadedExternal.valid) {
        setRunId(null)
        setNotice('Server validation found issues. Correct the feed(s) and start again.')
        return
      }

      setNotice('Both feeds passed server validation. Matching is in progress…')
      matchingStarted = true
      const run = await startRun(activeRunId)
      if (run.status === 'COMPLETED') {
        navigate(`/reconciliation?run=${encodeURIComponent(run.id)}`)
        return
      }
      if (run.status === 'FAILED') {
        setRunId(null)
        setError(run.failureReason ?? 'The reconciliation run failed.')
        setNotice('')
        return
      }
      setNotice(`Run ${run.id} is ${run.status.toLowerCase()}. Check run history for updates.`)
    } catch (reason: unknown) {
      if (!matchingStarted) setRunId(null)
      setError(reason instanceof Error ? reason.message : 'Could not start the reconciliation run.')
      setNotice('')
    } finally {
      setStarting(false)
    }
  }

  return (
    <div className="import-page">
      <ol className="import-stepper" aria-label="Import workflow">
        {['Upload files', 'Validate feeds', 'Start run'].map((step, index) => {
          const number = index + 1
          const isComplete = number < currentStep
          const isActive = number === currentStep
          return (
            <li
              className={`import-step${isActive ? ' active' : ''}${isComplete ? ' complete' : ''}`}
              key={step}
              aria-current={isActive ? 'step' : undefined}
            >
              <span className="step-number">{isComplete ? '✓' : number}</span>
              <span>{step}</span>
            </li>
          )
        })}
      </ol>

      <section className="feed-grid" aria-label="Upload trade feeds">
        {(Object.keys(feedDefinitions) as FeedId[]).map((feed) => {
          const definition = feedDefinitions[feed]
          const selected = feeds[feed]

          return (
            <article className="feed-card" key={feed}>
              <div className="feed-card-heading">
                <h2>{definition.label}</h2>
                <p>{definition.description}</p>
              </div>
              <label
                className={`upload-zone${selected?.status === 'checking' ? ' checking' : ''}`}
                onDragOver={(event) => event.preventDefault()}
                onDrop={(event) => handleDrop(feed, event)}
              >
                <input
                  type="file"
                  accept=".csv,text/csv"
                  aria-label={`Choose ${feed} CSV file`}
                  onChange={(event) => handleFileChange(feed, event)}
                  disabled={starting}
                />
                <span className="upload-icon" aria-hidden="true">
                  <svg viewBox="0 0 24 24" fill="none">
                    <path d="M12 16V4m0 0L7 9m5-5 5 5" />
                    <path d="M5 14v5h14v-5" />
                  </svg>
                </span>
                <strong>{selected?.status === 'checking' ? 'Validating CSV...' : 'Choose CSV file'}</strong>
                <span>or drag and drop a file here</span>
              </label>

              {selected && (
                <div className={`selected-file ${selected.status}`} aria-live="polite">
                  <div className="file-symbol" aria-hidden="true">CSV</div>
                  <div className="file-details">
                    <strong>{selected.file.name}</strong>
                    <span>
                      {selected.status === 'checking'
                        ? 'Checking file...'
                        : `${numberLabel(selected.recordCount)} rows · ${formatBytes(selected.file.size)}`}
                    </span>
                  </div>
                  {selected.status !== 'checking' && (
                    <span className={`file-status ${selected.status}`}>
                      {selected.status === 'valid' ? 'Ready' : 'Invalid'}
                    </span>
                  )}
                  <button
                    className="remove-file"
                    type="button"
                    aria-label={`Remove ${feed} file`}
                    onClick={() => removeFile(feed)}
                    disabled={starting}
                  >
                    ×
                  </button>
                </div>
              )}

              {selected?.issues.length ? (
                <ul
                  className="feed-errors"
                  aria-label={`${definition.label} validation errors`}
                  role="alert"
                >
                  {selected.issues.slice(0, 8).map((issue, index) => (
                    <li key={`${issue.row ?? 'file'}-${issue.field}-${index}`}>
                      {issue.row ? `Row ${issue.row} · ` : ''}
                      <strong>{issue.field}</strong>: {issue.message}
                    </li>
                  ))}
                  {selected.issues.length > 8 && (
                    <li>
                      {selected.issuesTruncated
                        ? `Showing the first ${selected.issues.length} of ${selected.issueCount} issue(s).`
                        : `And ${(selected.issueCount ?? selected.issues.length) - 8} more issue(s).`}
                    </li>
                  )}
                </ul>
              ) : null}
            </article>
          )
        })}
      </section>

      <section className="validation-panel" aria-live="polite">
        <div className="validation-copy">
          <h2>Validation summary</h2>
          {canStart ? (
            <>
              <span className="validation-state valid">Both files pre-validated</span>
              <p>
                {numberLabel(feeds.internal?.recordCount ?? 0)} internal and{' '}
                {numberLabel(feeds.external?.recordCount ?? 0)} external rows are ready for final server validation.
              </p>
            </>
          ) : (
            <>
              <span className={`validation-state${hasFiles ? ' pending' : ''}`}>
                {hasFiles ? 'Review feed status' : 'Feeds required'}
              </span>
              <p>
                {hasFiles
                  ? 'Both feeds must pass validation before a run can start.'
                  : 'Upload both CSV feeds to validate the required fields and trade references.'}
              </p>
            </>
          )}
          {notice && <p className="start-notice" role="status">{notice}</p>}
          {error && <p className="start-error" role="alert">{error}</p>}
        </div>
        <button className="button button-primary start-run-button" type="button" disabled={!canStart || starting} onClick={handleStartRun}>
          {starting ? 'Starting…' : 'Start run'} <span aria-hidden="true">→</span>
        </button>
      </section>
    </div>
  )
}

function numberLabel(value: number) {
  return new Intl.NumberFormat('en-IN').format(value)
}

export default ImportPage
