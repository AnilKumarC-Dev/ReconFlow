package io.reconflow.matching.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;

import io.reconflow.contracts.MatchStatus;
import io.reconflow.contracts.NormalizedTradeResponse;

@Component
public class TradeMatcher {

    public List<MatchOutcome> compare(
            List<NormalizedTradeResponse> internalTrades,
            List<NormalizedTradeResponse> externalTrades) {
        Map<String, NormalizedTradeResponse> internalById = indexByTradeId(internalTrades);
            indexByTradeId(externalTrades);
        List<MatchOutcome> outcomes = new ArrayList<>();

        for (NormalizedTradeResponse external : externalTrades) {
            NormalizedTradeResponse internal = internalById.remove(external.tradeId());
            if (internal == null) {
                outcomes.add(exception(
                        external.tradeId(),
                        List.of("MISSING_INTERNAL_TRADE"),
                        null,
                        external));
            } else {
                outcomes.add(comparePair(internal, external));
            }
        }

        for (NormalizedTradeResponse internal : internalById.values()) {
            outcomes.add(exception(
                    internal.tradeId(),
                    List.of("MISSING_EXTERNAL_TRADE"),
                    internal,
                    null));
        }
        return List.copyOf(outcomes);
    }

    private Map<String, NormalizedTradeResponse> indexByTradeId(List<NormalizedTradeResponse> trades) {
        Map<String, NormalizedTradeResponse> tradesById = new LinkedHashMap<>();
        for (NormalizedTradeResponse trade : trades) {
            if (tradesById.putIfAbsent(trade.tradeId(), trade) != null) {
                throw new IllegalArgumentException("The feed contains duplicate trade references.");
            }
        }
        return tradesById;
    }

    private MatchOutcome comparePair(
            NormalizedTradeResponse internal,
            NormalizedTradeResponse external) {
        List<String> reasons = new ArrayList<>();
        if (!Objects.equals(internal.instrumentId(), external.instrumentId())) {
            reasons.add("INSTRUMENT_MISMATCH");
        }
        if (!Objects.equals(internal.side(), external.side())) {
            reasons.add("SIDE_MISMATCH");
        }
        if (!Objects.equals(internal.quantity(), external.quantity())) {
            reasons.add("QUANTITY_MISMATCH");
        }
        if (internal.price().compareTo(external.price()) != 0) {
            reasons.add("PRICE_MISMATCH");
        }
        if (!Objects.equals(internal.currency(), external.currency())) {
            reasons.add("CURRENCY_MISMATCH");
        }
        if (!Objects.equals(internal.settlementDate(), external.settlementDate())) {
            reasons.add("SETTLEMENT_DATE_MISMATCH");
        }

        if (reasons.isEmpty()) {
            return new MatchOutcome(internal.tradeId(), MatchStatus.MATCHED, List.of(), internal, external);
        }
        return exception(internal.tradeId(), reasons, internal, external);
    }

    private MatchOutcome exception(
            String tradeId,
            List<String> reasonCodes,
            NormalizedTradeResponse internal,
            NormalizedTradeResponse external) {
        return new MatchOutcome(tradeId, MatchStatus.EXCEPTION, reasonCodes, internal, external);
    }
}
