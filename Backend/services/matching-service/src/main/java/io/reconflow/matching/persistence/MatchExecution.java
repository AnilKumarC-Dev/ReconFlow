package io.reconflow.matching.persistence;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "match_execution")
public class MatchExecution {

    @Id
    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Column(name = "internal_file_id", nullable = false)
    private UUID internalFileId;

    @Column(name = "external_file_id", nullable = false)
    private UUID externalFileId;

    @Column(name = "rule_version", nullable = false, length = 64)
    private String ruleVersion;

    @Column(name = "record_count", nullable = false)
    private long recordCount;

    @Column(name = "matched_count", nullable = false)
    private long matchedCount;

    @Column(name = "exception_count", nullable = false)
    private long exceptionCount;

    @Column(name = "completed_at", nullable = false)
    private Instant completedAt;

    protected MatchExecution() {
    }

    public MatchExecution(
            UUID runId,
            UUID internalFileId,
            UUID externalFileId,
            String ruleVersion,
            long recordCount,
            long matchedCount,
            long exceptionCount,
            Instant completedAt) {
        this.runId = runId;
        this.internalFileId = internalFileId;
        this.externalFileId = externalFileId;
        this.ruleVersion = ruleVersion;
        this.recordCount = recordCount;
        this.matchedCount = matchedCount;
        this.exceptionCount = exceptionCount;
        this.completedAt = completedAt;
    }

    public UUID getInternalFileId() {
        return internalFileId;
    }

    public UUID getExternalFileId() {
        return externalFileId;
    }

    public String getRuleVersion() {
        return ruleVersion;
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
}
