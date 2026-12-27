package io.reconflow.exceptions.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.contracts.ExceptionReviewRequest;
import io.reconflow.contracts.ExceptionStatus;

class ExceptionReviewPolicyTest {

    private final ExceptionReviewPolicy policy = new ExceptionReviewPolicy();

    @Test
    void requiresAReasonToResolveAndReopen() {
        ResponseStatusException resolve = assertThrows(
                ResponseStatusException.class,
                () -> policy.evaluate(
                        ExceptionStatus.OPEN,
                        new ExceptionReviewRequest(ExceptionStatus.RESOLVED, null, null)));
        ResponseStatusException reopen = assertThrows(
                ResponseStatusException.class,
                () -> policy.evaluate(
                        ExceptionStatus.RESOLVED,
                        new ExceptionReviewRequest(ExceptionStatus.OPEN, null, null)));

        assertEquals(HttpStatus.BAD_REQUEST, resolve.getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, reopen.getStatusCode());

        ExceptionReviewPolicy.ReviewDecision decision = policy.evaluate(
                ExceptionStatus.OPEN,
                new ExceptionReviewRequest(ExceptionStatus.RESOLVED, null, "Reconciled with the broker."));
        assertEquals("Reconciled with the broker.", decision.nextResolutionReason());
    }

    @Test
    void allowsResolvedExceptionsToReopenOnlyAsOpenWithAReason() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> policy.evaluate(
                        ExceptionStatus.RESOLVED,
                        new ExceptionReviewRequest(ExceptionStatus.IN_REVIEW, null, "Reopen")));

        ExceptionReviewPolicy.ReviewDecision decision = policy.evaluate(
                ExceptionStatus.RESOLVED,
                new ExceptionReviewRequest(ExceptionStatus.OPEN, null, "Investigate further"));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(ExceptionStatus.OPEN, decision.nextStatus());
        assertEquals("Investigate further", decision.reason());
    }

    @Test
    void acceptsNotesWithoutChangingStatusAndRejectsEmptyUpdates() {
        ExceptionReviewPolicy.ReviewDecision decision = policy.evaluate(
                ExceptionStatus.IN_REVIEW,
                new ExceptionReviewRequest(null, "  Checked the settlement file.  ", null));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> policy.evaluate(
                        ExceptionStatus.OPEN,
                        new ExceptionReviewRequest(null, "   ", null)));

        assertFalse(decision.statusChanged());
        assertEquals(ExceptionStatus.IN_REVIEW, decision.nextStatus());
        assertEquals("Checked the settlement file.", decision.note());
        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }
}
