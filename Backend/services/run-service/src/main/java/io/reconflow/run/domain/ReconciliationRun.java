package io.reconflow.run.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "reconciliation_run")
public class ReconciliationRun {

    @Id
    @Column(name = "run_id", nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RunStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "rule_version", nullable = false, length = 64)
    private String ruleVersion;

    @Column(name = "internal_file_id")
    private UUID internalFileId;

    @Column(name = "external_file_id")
    private UUID externalFileId;

    @Column(name = "record_count", nullable = false)
    private long recordCount;

    @Column(name = "matched_count", nullable = false)
    private long matchedCount;

    @Column(name = "exception_count", nullable = false)
    private long exceptionCount;

    @Column(name = "failure_reason", columnDefinition = "text")
    private String failureReason;

    protected ReconciliationRun() {
    }

    public static ReconciliationRun pending(Instant now) {
        ReconciliationRun run = new ReconciliationRun();
        run.id = UUID.randomUUID();
        run.status = RunStatus.PENDING;
        run.createdAt = now;
        run.updatedAt = now;
        run.ruleVersion = "exact-v1";
        return run;
    }

    public UUID getId() {
        return id;
    }

    public RunStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public String getRuleVersion() {
        return ruleVersion;
    }

    public UUID getInternalFileId() {
        return internalFileId;
    }

    public UUID getExternalFileId() {
        return externalFileId;
    }

    public long getRecordCount() {
        return recordCount;
    }

    public long getMatchedCount() {
        return matchedCount;
    }

    public long getExceptionCount() {
        return exceptionCount;
    }

    public String getFailureReason() {
        return failureReason;
    }
}
