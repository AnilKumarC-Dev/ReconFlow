export type RunStatus = 'PENDING' | 'RUNNING' | 'COMPLETED' | 'FAILED'
export type FeedType = 'INTERNAL' | 'EXTERNAL'
export type ExceptionStatus = 'OPEN' | 'IN_REVIEW' | 'RESOLVED'
export type MatchStatus = 'MATCHED' | 'EXCEPTION'

export const reasonLabels: Record<string, string> = {
  CURRENCY_MISMATCH: 'Currency mismatch',
  INSTRUMENT_MISMATCH: 'Instrument mismatch',
  MISSING_EXTERNAL_TRADE: 'Missing external record',
  MISSING_INTERNAL_TRADE: 'Missing internal record',
  PRICE_MISMATCH: 'Price mismatch',
  QUANTITY_MISMATCH: 'Quantity mismatch',
  SETTLEMENT_DATE_MISMATCH: 'Settlement date mismatch',
  SIDE_MISMATCH: 'Side mismatch',
}

export type PageResponse<T> = {
  items: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  first: boolean
  last: boolean
}

export type Run = {
  id: string
  status: RunStatus
  createdAt: string
  updatedAt: string
  startedAt: string | null
  completedAt: string | null
  ruleVersion: string
  internalFileId: string | null
  externalFileId: string | null
  recordCount: number
  matchedCount: number
  exceptionCount: number
  failureReason: string | null
}

export type ValidationIssue = {
  rowNumber: number | null
  field: string
  message: string
}

export type ImportFile = {
  id: string
  runId: string
  feedType: FeedType
  fileName: string
  contentSha256: string
  valid: boolean
  recordCount: number
  issueCount: number
  issuesTruncated: boolean
  issues: ValidationIssue[]
  uploadedAt: string
}

export type NormalizedTrade = {
  fileId: string
  rowNumber: number
  tradeId: string
  instrumentId: string
  side: string
  quantity: string | number
  price: string | number
  currency: string
  settlementDate: string
  sourceFields: Record<string, string>
}

export type MatchResult = {
  id: string
  runId: string
  tradeId: string
  status: MatchStatus
  reasonCodes: string[]
  internalTrade: NormalizedTrade | null
  externalTrade: NormalizedTrade | null
}

export type ExceptionRecord = {
  id: string
  runId: string
  matchResultId: string
  tradeId: string
  status: ExceptionStatus
  reasonCodes: string[]
  internalTrade: NormalizedTrade | null
  externalTrade: NormalizedTrade | null
  resolutionReason: string | null
  createdAt: string
  updatedAt: string
}

export type ExceptionHistoryEvent = {
  id: string
  exceptionId: string
  runId: string
  eventType: 'STATUS_CHANGED' | 'NOTE_ADDED'
  actor: string
  occurredAt: string
  previousStatus: ExceptionStatus
  newStatus: ExceptionStatus
  note: string | null
  reason: string | null
}

export type ExceptionSuggestion = {
  code: string
  title: string
  nextStep: string
}

export type ExceptionSuggestionResponse = {
  exceptionId: string
  source: string
  generatedAt: string
  suggestions: ExceptionSuggestion[]
}

export type ExceptionReasonCount = {
  reasonCode: string
  exceptionCount: number
}

export type MatchRatePoint = {
  runId: string
  completedAt: string | null
  recordCount: number
  matchedCount: number
  matchRate: number | null
}

export type DashboardSummary = {
  latestCompletedRun: Run | null
  recentRuns: Run[]
  matchRates: MatchRatePoint[]
  openReviewCount: number
  inReviewCount: number
  resolvedReviewCount: number
  exceptionBreakdown: ExceptionReasonCount[]
}

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/$/, '')

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  let response: Response
  try {
    response = await fetch(`${apiBaseUrl}${path}`, init)
  } catch {
    throw new Error('Cannot reach the ReconFlow API. Check that the backend services are running.')
  }

  if (!response.ok) {
    let detail: string | undefined
    try {
      const body: unknown = await response.json()
      if (body && typeof body === 'object' && 'detail' in body && typeof body.detail === 'string') {
        detail = body.detail
      } else if (body && typeof body === 'object' && 'message' in body && typeof body.message === 'string') {
        detail = body.message
      }
    } catch {
      detail = undefined
    }
    throw new Error(detail ?? `Request failed (${response.status} ${response.statusText}).`)
  }

  return response.json() as Promise<T>
}

async function getAllPages<T>(path: string, pageSize = 1000): Promise<T[]> {
  const items: T[] = []
  let page = 0
  let expectedTotal: number | undefined

  for (let requestCount = 0; requestCount < 10_000; requestCount += 1) {
    const separator = path.includes('?') ? '&' : '?'
    const response = await request<PageResponse<T>>(
      `${path}${separator}page=${page}&size=${pageSize}`,
    )
    if (response.page !== page || !Array.isArray(response.items)) {
      throw new Error('The API returned an invalid page of data.')
    }
    if (expectedTotal === undefined) expectedTotal = response.totalElements
    if (response.totalElements !== expectedTotal) {
      throw new Error('The API returned inconsistent pagination totals.')
    }
    items.push(...response.items)
    if (items.length > expectedTotal) throw new Error('The API returned duplicate page data.')
    if (response.last) {
      if (items.length !== expectedTotal) throw new Error('The API returned an incomplete list.')
      return items
    }
    if (response.items.length === 0 || page + 1 >= response.totalPages) {
      throw new Error('The API returned an incomplete page.')
    }
    page += 1
  }
  throw new Error('The API returned too many pages to load.')
}

export function createRun() {
  return request<Run>('/api/runs', { method: 'POST' })
}

export function uploadFeed(runId: string, feedType: FeedType, file: File) {
  const body = new FormData()
  body.append('file', file)
  return request<ImportFile>(`/api/runs/${encodeURIComponent(runId)}/files?feedType=${feedType}`, {
    method: 'POST',
    body,
  })
}

export function startRun(runId: string) {
  return request<Run>(`/api/runs/${encodeURIComponent(runId)}/start`, { method: 'POST' })
}

export function getRun(runId: string) {
  return request<Run>(`/api/runs/${encodeURIComponent(runId)}`)
}

export function getDashboard() {
  return request<DashboardSummary>('/api/dashboard')
}

export function getAllRuns() {
  return getAllPages<Run>('/api/runs', 100)
}

export function getRunResults(runId: string) {
  return getAllPages<MatchResult>(`/api/runs/${encodeURIComponent(runId)}/results`)
}

export function getRunExceptions(runId: string) {
  return getAllPages<ExceptionRecord>(`/api/runs/${encodeURIComponent(runId)}/exceptions`)
}

export function getException(exceptionId: string) {
  return request<ExceptionRecord>(`/api/exceptions/${encodeURIComponent(exceptionId)}`)
}

export function getExceptionHistory(exceptionId: string) {
  return getAllPages<ExceptionHistoryEvent>(
    `/api/exceptions/${encodeURIComponent(exceptionId)}/history`,
  )
}

export function updateException(
  exceptionId: string,
  update: { status?: ExceptionStatus; note?: string; reason?: string },
) {
  return request<ExceptionRecord>(`/api/exceptions/${encodeURIComponent(exceptionId)}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(update),
  })
}

export function getExceptionSuggestions(exceptionId: string) {
  return request<ExceptionSuggestionResponse>(
    `/api/exceptions/${encodeURIComponent(exceptionId)}/suggestions`,
  )
}

export function getReportRuns() {
  return getAllPages<Run>('/api/reports/runs', 100)
}

export async function downloadRunReport(runId: string) {
  const response = await fetch(
    `${apiBaseUrl}/api/runs/${encodeURIComponent(runId)}/report.csv`,
  )
  if (!response.ok) {
    let detail: string | undefined
    try {
      const body: unknown = await response.json()
      if (body && typeof body === 'object' && 'detail' in body && typeof body.detail === 'string') {
        detail = body.detail
      }
    } catch {
      detail = undefined
    }
    throw new Error(detail ?? `Report download failed (${response.status} ${response.statusText}).`)
  }
  const disposition = response.headers.get('Content-Disposition')
  const fileName = disposition?.match(/filename="([^"]+)"/)?.[1] ?? `reconflow-run-${runId}.csv`
  return { blob: await response.blob(), fileName }
}
