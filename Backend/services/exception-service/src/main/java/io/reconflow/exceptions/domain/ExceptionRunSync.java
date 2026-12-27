package io.reconflow.exceptions.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "exception_run_sync")
public class ExceptionRunSync {

    @Id
    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Column(name = "exception_count", nullable = false)
    private long exceptionCount;

    @Column(name = "synced_at", nullable = false)
    private Instant syncedAt;

    protected ExceptionRunSync() {
    }

    public ExceptionRunSync(UUID runId, long exceptionCount, Instant syncedAt) {
        this.runId = runId;
        this.exceptionCount = exceptionCount;
        this.syncedAt = syncedAt;
    }

    public long getExceptionCount() {
        return exceptionCount;
    }
}
