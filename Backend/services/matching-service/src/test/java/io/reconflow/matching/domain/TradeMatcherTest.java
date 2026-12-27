package io.reconflow.matching.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.reconflow.contracts.MatchStatus;
import io.reconflow.contracts.NormalizedTradeResponse;

class TradeMatcherTest {

    private final TradeMatcher matcher = new TradeMatcher();

    @Test
    void matchesTheSampleTradesAndCountsOneQuantityException() {
        List<NormalizedTradeResponse> internal = List.of(
                trade("T1001", "ABC", "BUY", 10, "500.00", "INR"),
                trade("T1002", "XYZ", "SELL", 5, "800.00", "INR"),
                trade("T1003", "PQR", "BUY", 20, "100.00", "INR"));
        List<NormalizedTradeResponse> external = List.of(
                trade("T1001", "ABC", "BUY", 10, "500", "INR"),
                trade("T1002", "XYZ", "SELL", 5, "800", "INR"),
                trade("T1003", "PQR", "BUY", 22, "100", "INR"));

        List<MatchOutcome> outcomes = matcher.compare(internal, external);

        assertEquals(3, outcomes.size());
        assertEquals(2, outcomes.stream().filter(result -> result.status() == MatchStatus.MATCHED).count());
        assertEquals(1, outcomes.stream().filter(result -> result.status() == MatchStatus.EXCEPTION).count());
        assertEquals(List.of("QUANTITY_MISMATCH"), outcomes.get(2).reasonCodes());
    }

    @Test
    void recordsEveryIndependentMismatchReason() {
        NormalizedTradeResponse internal = trade("T1", "ABC", "BUY", 10, "500", "INR");
        NormalizedTradeResponse external = trade(
                "T1",
                "XYZ",
                "SELL",
                12,
                "510",
                "USD",
                LocalDate.of(2027, 1, 6));

        MatchOutcome outcome = matcher.compare(List.of(internal), List.of(external)).getFirst();

        assertEquals(MatchStatus.EXCEPTION, outcome.status());
        assertEquals(
                List.of(
                        "INSTRUMENT_MISMATCH",
                        "SIDE_MISMATCH",
                        "QUANTITY_MISMATCH",
                        "PRICE_MISMATCH",
                        "CURRENCY_MISMATCH",
                        "SETTLEMENT_DATE_MISMATCH"),
                outcome.reasonCodes());
    }

    @Test
    void comparesCurrencyEvenWhenNumericPricesMatch() {
        NormalizedTradeResponse internal = trade("T1", "ABC", "BUY", 10, "500.00", "INR");
        NormalizedTradeResponse external = trade("T1", "ABC", "BUY", 10, "500", "USD");

        MatchOutcome outcome = matcher.compare(List.of(internal), List.of(external)).getFirst();

        assertEquals(List.of("CURRENCY_MISMATCH"), outcome.reasonCodes());
    }

    @Test
    void treatsDifferentIdsAsTwoMissingTradeExceptions() {
        NormalizedTradeResponse internal = trade("INTERNAL-1", "ABC", "BUY", 10, "500", "INR");
        NormalizedTradeResponse external = trade("EXTERNAL-1", "ABC", "BUY", 10, "500", "INR");

        List<MatchOutcome> outcomes = matcher.compare(List.of(internal), List.of(external));

        assertEquals(List.of("MISSING_INTERNAL_TRADE"), outcomes.getFirst().reasonCodes());
        assertEquals(List.of("MISSING_EXTERNAL_TRADE"), outcomes.get(1).reasonCodes());
    }

    @Test
    void rejectsDuplicateTradeReferencesWithinOneFeed() {
        NormalizedTradeResponse first = trade("T1", "ABC", "BUY", 10, "500", "INR");
        NormalizedTradeResponse duplicate = trade("T1", "XYZ", "SELL", 2, "200", "USD");

        assertThrows(
                IllegalArgumentException.class,
                () -> matcher.compare(List.of(first, duplicate), List.of()));
    }

    private NormalizedTradeResponse trade(
            String tradeId,
            String instrumentId,
            String side,
            long quantity,
            String price,
            String currency) {
        return trade(
                tradeId,
                instrumentId,
                side,
                quantity,
                price,
                currency,
                LocalDate.of(2027, 1, 5));
    }

    private NormalizedTradeResponse trade(
            String tradeId,
            String instrumentId,
            String side,
            long quantity,
            String price,
            String currency,
            LocalDate settlementDate) {
        return new NormalizedTradeResponse(
                UUID.randomUUID(),
                2,
                tradeId,
                instrumentId,
                side,
                BigInteger.valueOf(quantity),
                new BigDecimal(price),
                currency,
                settlementDate,
                Map.of("trade_id", tradeId));
    }
}
