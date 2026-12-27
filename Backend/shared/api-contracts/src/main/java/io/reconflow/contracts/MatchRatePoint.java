package io.reconflow.contracts;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MatchRatePoint(
        UUID runId,
        Instant completedAt,
        long recordCount,
        long matchedCount,
        BigDecimal matchRate) {
}
