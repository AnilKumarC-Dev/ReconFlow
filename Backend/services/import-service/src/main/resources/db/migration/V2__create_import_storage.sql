CREATE TABLE import_file (
    file_id UUID PRIMARY KEY,
    run_id UUID NOT NULL,
    feed_type VARCHAR(8) NOT NULL CHECK (feed_type IN ('INTERNAL', 'EXTERNAL')),
    file_name VARCHAR(512) NOT NULL,
    content_sha256 VARCHAR(64) NOT NULL,
    valid BOOLEAN NOT NULL,
    record_count INTEGER NOT NULL CHECK (record_count >= 0),
    issue_count INTEGER NOT NULL CHECK (issue_count >= 0),
    issues_truncated BOOLEAN NOT NULL DEFAULT FALSE,
    issues JSONB NOT NULL DEFAULT '[]'::jsonb,
    uploaded_at TIMESTAMPTZ NOT NULL,
    is_current BOOLEAN NOT NULL DEFAULT TRUE,
    content BYTEA NOT NULL
);

CREATE UNIQUE INDEX import_file_one_current_feed_idx
    ON import_file (run_id, feed_type)
    WHERE is_current = TRUE;

CREATE INDEX import_file_run_idx
    ON import_file (run_id, uploaded_at DESC);

CREATE TABLE normalized_trade (
    trade_record_id UUID PRIMARY KEY,
    file_id UUID NOT NULL REFERENCES import_file (file_id),
    row_number INTEGER NOT NULL CHECK (row_number >= 2),
    trade_id TEXT NOT NULL,
    instrument_id TEXT NOT NULL,
    side VARCHAR(4) NOT NULL CHECK (side IN ('BUY', 'SELL')),
    quantity NUMERIC NOT NULL CHECK (quantity > 0),
    price NUMERIC NOT NULL CHECK (price > 0),
    currency VARCHAR(3) NOT NULL,
    settlement_date DATE NOT NULL,
    source_fields JSONB NOT NULL,
    UNIQUE (file_id, trade_id)
);

CREATE INDEX normalized_trade_file_row_idx
    ON normalized_trade (file_id, row_number);
