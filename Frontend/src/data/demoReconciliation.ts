export type TradeRecord = {
  tradeId: string
  instrument: string
  side: string
  quantity: string
  price: string
  currency: string
  settlementDate: string
}

export type ComparisonResult = {
  exceptionId?: string
  tradeId: string
  result: 'MATCHED' | 'EXCEPTION'
  reasons: string[]
  internal: TradeRecord | null
  external: TradeRecord | null
}

const trade = (
  tradeId: string,
  instrument: string,
  side: string,
  quantity: string,
  price: string,
  settlementDate = '2027-01-05',
): TradeRecord => ({
  tradeId,
  instrument,
  side,
  quantity,
  price,
  currency: 'INR',
  settlementDate,
})

export const demoComparisons: ComparisonResult[] = [
  {
    tradeId: 'T1001',
    result: 'MATCHED',
    reasons: [],
    internal: trade('T1001', 'ABC', 'BUY', '10', '500.00'),
    external: trade('T1001', 'ABC', 'BUY', '10', '500'),
  },
  {
    tradeId: 'T1002',
    result: 'MATCHED',
    reasons: [],
    internal: trade('T1002', 'XYZ', 'SELL', '5', '800.00'),
    external: trade('T1002', 'XYZ', 'SELL', '5', '800'),
  },
  {
    exceptionId: 'EX-301',
    tradeId: 'T1003',
    result: 'EXCEPTION',
    reasons: ['QUANTITY_MISMATCH'],
    internal: trade('T1003', 'PQR', 'BUY', '20', '100.00'),
    external: trade('T1003', 'PQR', 'BUY', '25', '100'),
  },
  {
    exceptionId: 'EX-302',
    tradeId: 'T1004',
    result: 'EXCEPTION',
    reasons: ['MISSING_EXTERNAL'],
    internal: trade('T1004', 'LMN', 'BUY', '15', '245.50'),
    external: null,
  },
  {
    exceptionId: 'EX-303',
    tradeId: 'T1005',
    result: 'EXCEPTION',
    reasons: ['PRICE_MISMATCH'],
    internal: trade('T1005', 'DEF', 'SELL', '8', '800.00'),
    external: trade('T1005', 'DEF', 'SELL', '8', '810'),
  },
  {
    exceptionId: 'EX-304',
    tradeId: 'T1006',
    result: 'EXCEPTION',
    reasons: ['INSTRUMENT_MISMATCH'],
    internal: trade('T1006', 'GHI', 'BUY', '4', '72.25'),
    external: trade('T1006', 'GHJ', 'BUY', '4', '72.25'),
  },
]

export const reasonLabels: Record<string, string> = {
  CURRENCY_MISMATCH: 'Currency mismatch',
  INSTRUMENT_MISMATCH: 'Instrument mismatch',
  MISSING_EXTERNAL: 'Missing external record',
  MISSING_INTERNAL: 'Missing internal record',
  PRICE_MISMATCH: 'Price mismatch',
  QUANTITY_MISMATCH: 'Quantity mismatch',
  SETTLEMENT_DATE_MISMATCH: 'Settlement date mismatch',
  SIDE_MISMATCH: 'Side mismatch',
}

export type ReviewStatus = 'OPEN' | 'IN_REVIEW' | 'RESOLVED'

export type ReviewActivity = {
  timestamp: string
  actor: string
  message: string
  note?: string
}

export type ExceptionReview = {
  status: ReviewStatus
  note: string
  resolutionReason: string
  activities: ReviewActivity[]
}

const demoCreatedAt = Date.now()
const demoTimestamp = (minutesAgo: number) =>
  new Date(demoCreatedAt - minutesAgo * 60_000).toISOString()

export const initialReviews: Record<string, ExceptionReview> = {
  'EX-301': {
    status: 'IN_REVIEW',
    note: 'Checking the external source record...',
    resolutionReason: '',
    activities: [
      { timestamp: demoTimestamp(15), actor: 'Ops Analyst', message: 'Exception created.' },
      {
        timestamp: demoTimestamp(10),
        actor: 'Ops Analyst',
        message: 'Moved from OPEN to IN_REVIEW.',
        note: 'Checking the external source record...',
      },
    ],
  },
  'EX-302': {
    status: 'OPEN',
    note: '',
    resolutionReason: '',
    activities: [
      { timestamp: demoTimestamp(15), actor: 'Ops Analyst', message: 'Exception created.' },
    ],
  },
  'EX-303': {
    status: 'OPEN',
    note: '',
    resolutionReason: '',
    activities: [
      { timestamp: demoTimestamp(15), actor: 'Ops Analyst', message: 'Exception created.' },
    ],
  },
  'EX-304': {
    status: 'OPEN',
    note: '',
    resolutionReason: '',
    activities: [
      { timestamp: demoTimestamp(15), actor: 'Ops Analyst', message: 'Exception created.' },
    ],
  },
}
