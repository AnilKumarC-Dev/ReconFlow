CREATE TABLE audit_log (
    event_id UUID PRIMARY KEY,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actor VARCHAR(120) NOT NULL DEFAULT 'system',
    action VARCHAR(80) NOT NULL,
    entity_type VARCHAR(80) NOT NULL,
    entity_id VARCHAR(128) NOT NULL,
    run_id VARCHAR(64),
    correlation_id UUID,
    details JSONB NOT NULL DEFAULT '{}'::jsonb
);

CREATE INDEX audit_log_entity_time_idx
    ON audit_log (entity_type, entity_id, occurred_at DESC);

CREATE INDEX audit_log_run_time_idx
    ON audit_log (run_id, occurred_at DESC);
