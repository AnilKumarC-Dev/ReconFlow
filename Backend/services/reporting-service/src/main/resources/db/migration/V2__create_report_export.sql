CREATE TABLE report_export (
    export_id UUID PRIMARY KEY,
    run_id UUID NOT NULL,
    generated_at TIMESTAMPTZ NOT NULL,
    record_count BIGINT NOT NULL CHECK (record_count >= 0),
    content_sha256 VARCHAR(64) NOT NULL CHECK (length(content_sha256) = 64)
);

CREATE INDEX report_export_run_time_idx
    ON report_export (run_id, generated_at DESC);
