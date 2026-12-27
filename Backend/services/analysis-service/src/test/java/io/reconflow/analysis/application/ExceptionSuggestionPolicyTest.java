package io.reconflow.analysis.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.reconflow.contracts.ExceptionResponse;
import io.reconflow.contracts.ExceptionStatus;

class ExceptionSuggestionPolicyTest {

    private final ExceptionSuggestionPolicy policy = new ExceptionSuggestionPolicy();

    @Test
    void createsLocalActionsForEachReasonWithoutSendingTradeData() {
        ExceptionResponse exception = new ExceptionResponse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "TRADE-1",
                ExceptionStatus.OPEN,
                List.of("QUANTITY_MISMATCH", "PRICE_MISMATCH", "MISSING_EXTERNAL_TRADE"),
                null,
                null,
                null,
                Instant.now(),
                Instant.now());

        var suggestions = policy.suggest(exception);

        assertEquals(3, suggestions.size());
        assertEquals("CHECK_PARTIAL_FILLS", suggestions.getFirst().code());
        assertEquals("VERIFY_EXECUTION_PRICE", suggestions.get(1).code());
        assertEquals("CHECK_EXTERNAL_FEED", suggestions.getLast().code());
    }

    @Test
    void providesSafeFallbackForAnUnrecognizedReason() {
        ExceptionResponse exception = new ExceptionResponse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "TRADE-1",
                ExceptionStatus.OPEN,
                List.of("FUTURE_REASON"),
                null,
                null,
                null,
                Instant.now(),
                Instant.now());

        var suggestions = policy.suggest(exception);

        assertEquals("REVIEW_SOURCE_RECORDS", suggestions.getFirst().code());
    }
}
