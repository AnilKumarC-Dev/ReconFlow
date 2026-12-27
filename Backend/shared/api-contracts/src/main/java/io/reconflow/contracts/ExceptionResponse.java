package io.reconflow.contracts;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ExceptionResponse(
        UUID id,
        UUID runId,
        UUID matchResultId,
        String tradeId,
        ExceptionStatus status,
        List<String> reasonCodes,
        NormalizedTradeResponse internalTrade,
        NormalizedTradeResponse externalTrade,
        String resolutionReason,
        Instant createdAt,
        Instant updatedAt) {
}
