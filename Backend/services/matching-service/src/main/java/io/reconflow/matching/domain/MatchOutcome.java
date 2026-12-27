package io.reconflow.matching.domain;

import java.util.List;

import io.reconflow.contracts.MatchStatus;
import io.reconflow.contracts.NormalizedTradeResponse;

public record MatchOutcome(
        String tradeId,
        MatchStatus status,
        List<String> reasonCodes,
        NormalizedTradeResponse internalTrade,
        NormalizedTradeResponse externalTrade) {
}
