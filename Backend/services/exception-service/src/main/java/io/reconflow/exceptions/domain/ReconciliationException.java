package io.reconflow.exceptions.domain;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import io.reconflow.contracts.ExceptionResponse;
import io.reconflow.contracts.ExceptionStatus;
import io.reconflow.contracts.MatchResultResponse;
import io.reconflow.contracts.NormalizedTradeResponse;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "reconciliation_exception")
public class ReconciliationException {

    @Id
    @Column(name = "exception_id", nullable = false)
    private UUID id;

    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Column(name = "match_result_id", nullable = false, unique = true)
    private UUID matchResultId;

    @Column(name = "trade_id", nullable = false)
    private String tradeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ExceptionStatus status;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "reason_codes", nullable = false, columnDefinition = "text[]")
    private String[] reasonCodes;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "internal_trade", columnDefinition = "jsonb")
    private NormalizedTradeResponse internalTrade;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "external_trade", columnDefinition = "jsonb")
    private NormalizedTradeResponse externalTrade;

    @Column(name = "resolution_reason", columnDefinition = "text")
    private String resolutionReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected ReconciliationException() {
    }

    public ReconciliationException(UUID runId, MatchResultResponse result, Instant now) {
        this.id = UUID.randomUUID();
        this.runId = runId;
        this.matchResultId = result.id();
        this.tradeId = result.tradeId();
        this.status = ExceptionStatus.OPEN;
        this.reasonCodes = result.reasonCodes().toArray(String[]::new);
        this.internalTrade = result.internalTrade();
        this.externalTrade = result.externalTrade();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateReview(ExceptionStatus nextStatus, String nextResolutionReason, Instant now) {
        this.status = nextStatus;
        this.resolutionReason = nextResolutionReason;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getRunId() {
        return runId;
    }

    public String getTradeId() {
        return tradeId;
    }

    public ExceptionStatus getStatus() {
        return status;
    }

    public String getResolutionReason() {
        return resolutionReason;
    }

    public ExceptionResponse toResponse() {
        List<String> reasons = List.copyOf(Arrays.asList(reasonCodes.clone()));
        return new ExceptionResponse(
                id,
                runId,
                matchResultId,
                tradeId,
                status,
                reasons,
                internalTrade,
                externalTrade,
                resolutionReason,
                createdAt,
                updatedAt);
    }
}
