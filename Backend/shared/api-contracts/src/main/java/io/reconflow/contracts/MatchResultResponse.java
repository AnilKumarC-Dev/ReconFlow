package io.reconflow.contracts;

import java.util.List;
import java.util.UUID;

public record MatchResultResponse(
        UUID id,
        UUID runId,
        String tradeId,
        MatchStatus status,
        List<String> reasonCodes,
        NormalizedTradeResponse internalTrade,
        NormalizedTradeResponse externalTrade) {
}
