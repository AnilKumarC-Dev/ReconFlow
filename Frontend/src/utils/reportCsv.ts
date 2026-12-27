import { demoComparisons, type ExceptionReview } from '../data/demoReconciliation.ts'

function csvCell(value: string) {
  const safeValue = /^\s*[=+\-@]/.test(value) ? `'${value}` : value
  return `"${safeValue.replaceAll('"', '""')}"`
}

export function createReportCsv(
  runId: string,
  reviews: Record<string, ExceptionReview>,
  generatedAt: string,
) {
  const rows = [
    ['run_id', 'trade_id', 'comparison_result', 'reason_codes', 'review_status', 'resolution_note', 'generated_at'],
    ...demoComparisons.map((result) => {
      const review = result.exceptionId ? reviews[result.exceptionId] : undefined
      return [
        runId,
        result.tradeId,
        result.result,
        result.reasons.join('|'),
        result.result === 'MATCHED' ? '' : review?.status ?? 'OPEN',
        result.result === 'EXCEPTION' && review?.status === 'RESOLVED' ? review.note : '',
        generatedAt,
      ]
    }),
  ]

  return `\uFEFF${rows.map((row) => row.map(csvCell).join(',')).join('\r\n')}\r\n`
}
