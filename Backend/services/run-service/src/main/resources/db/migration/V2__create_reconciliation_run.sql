CREATE TABLE reconciliation_run (
    run_id UUID PRIMARY KEY,
    status VARCHAR(16) NOT NULL CHECK (status IN ('PENDING', 'RUNNING', 'COMPLETED', 'FAILED')),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    rule_version VARCHAR(64) NOT NULL,
    internal_file_id UUID,
    external_file_id UUID,
    record_count BIGINT NOT NULL DEFAULT 0 CHECK (record_count >= 0),
    matched_count BIGINT NOT NULL DEFAULT 0 CHECK (matched_count >= 0),
    exception_count BIGINT NOT NULL DEFAULT 0 CHECK (exception_count >= 0),
    failure_reason TEXT,
    CHECK (matched_count + exception_count <= record_count)
);

CREATE INDEX reconciliation_run_created_idx
    ON reconciliation_run (created_at DESC, run_id);
