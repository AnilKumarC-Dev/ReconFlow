import type { ReactNode } from 'react'

type ApiStateProps = {
  error?: string | null
  loading?: boolean
  onRetry?: () => void
  children: ReactNode
}

function ApiState({ error, loading = false, onRetry, children }: ApiStateProps) {
  if (loading) {
    return <p className="api-state" role="status">Loading data…</p>
  }
  if (error) {
    return (
      <section className="api-state api-state-error" role="alert">
        <p>{error}</p>
        {onRetry && <button type="button" onClick={onRetry}>Try again</button>}
      </section>
    )
  }
  return children
}

export default ApiState
