CREATE TABLE match_execution (
    run_id UUID PRIMARY KEY,
    internal_file_id UUID NOT NULL,
    external_file_id UUID NOT NULL,
    rule_version VARCHAR(64) NOT NULL,
    record_count BIGINT NOT NULL CHECK (record_count >= 0),
    matched_count BIGINT NOT NULL CHECK (matched_count >= 0),
    exception_count BIGINT NOT NULL CHECK (exception_count >= 0),
    completed_at TIMESTAMPTZ NOT NULL,
    CHECK (matched_count + exception_count = record_count)
);

CREATE TABLE match_result (
    result_id UUID PRIMARY KEY,
    run_id UUID NOT NULL REFERENCES match_execution (run_id) ON DELETE CASCADE,
    trade_id TEXT NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('MATCHED', 'EXCEPTION')),
    reason_codes TEXT[] NOT NULL DEFAULT ARRAY[]::TEXT[],
    internal_trade JSONB,
    external_trade JSONB,
    UNIQUE (run_id, trade_id)
);

CREATE INDEX match_result_run_status_idx
    ON match_result (run_id, status, trade_id);
