package io.reconflow.matching.persistence;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import io.reconflow.contracts.MatchResultResponse;
import io.reconflow.contracts.MatchStatus;
import io.reconflow.matching.domain.MatchOutcome;
import io.reconflow.contracts.NormalizedTradeResponse;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "match_result")
public class MatchResult {

    @Id
    @Column(name = "result_id", nullable = false)
    private UUID id;

    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Column(name = "trade_id", nullable = false)
    private String tradeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private MatchStatus status;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "reason_codes", nullable = false, columnDefinition = "text[]")
    private String[] reasonCodes;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "internal_trade", columnDefinition = "jsonb")
    private NormalizedTradeResponse internalTrade;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "external_trade", columnDefinition = "jsonb")
    private NormalizedTradeResponse externalTrade;

    protected MatchResult() {
    }

    public MatchResult(UUID runId, MatchOutcome outcome) {
        this.id = UUID.randomUUID();
        this.runId = runId;
        this.tradeId = outcome.tradeId();
        this.status = outcome.status();
        this.reasonCodes = outcome.reasonCodes().toArray(String[]::new);
        this.internalTrade = outcome.internalTrade();
        this.externalTrade = outcome.externalTrade();
    }

    public MatchResultResponse toResponse() {
        List<String> reasons = Arrays.asList(reasonCodes.clone());
        return new MatchResultResponse(id, runId, tradeId, status, reasons, internalTrade, externalTrade);
    }
}
