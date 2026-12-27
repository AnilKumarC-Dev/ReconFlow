CREATE TABLE exception_run_sync (
    run_id UUID PRIMARY KEY,
    exception_count BIGINT NOT NULL CHECK (exception_count >= 0),
    synced_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE reconciliation_exception (
    exception_id UUID PRIMARY KEY,
    run_id UUID NOT NULL REFERENCES exception_run_sync (run_id),
    match_result_id UUID NOT NULL UNIQUE,
    trade_id TEXT NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('OPEN', 'IN_REVIEW', 'RESOLVED')),
    reason_codes TEXT[] NOT NULL,
    internal_trade JSONB,
    external_trade JSONB,
    resolution_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX reconciliation_exception_run_status_trade_idx
    ON reconciliation_exception (run_id, status, trade_id);

CREATE TABLE exception_history (
    event_id UUID PRIMARY KEY,
    exception_id UUID NOT NULL REFERENCES reconciliation_exception (exception_id),
    run_id UUID NOT NULL,
    event_type VARCHAR(24) NOT NULL CHECK (event_type IN ('STATUS_CHANGED', 'NOTE_ADDED')),
    actor VARCHAR(120) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    previous_status VARCHAR(16) NOT NULL CHECK (previous_status IN ('OPEN', 'IN_REVIEW', 'RESOLVED')),
    new_status VARCHAR(16) NOT NULL CHECK (new_status IN ('OPEN', 'IN_REVIEW', 'RESOLVED')),
    note TEXT,
    reason TEXT
);

CREATE INDEX exception_history_exception_time_idx
    ON exception_history (exception_id, occurred_at, event_id);
