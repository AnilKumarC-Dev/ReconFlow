package io.reconflow.exceptions.application;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.contracts.ExceptionReviewRequest;
import io.reconflow.contracts.ExceptionStatus;

@Component
public class ExceptionReviewPolicy {

    private static final int MAX_NOTE_LENGTH = 4_000;
    private static final int MAX_REASON_LENGTH = 1_000;

    public ReviewDecision evaluate(ExceptionStatus currentStatus, ExceptionReviewRequest request) {
        if (request == null) {
            throw badRequest("An exception review update is required.");
        }

        String note = normalize(request.note());
        String reason = normalize(request.reason());
        if (note != null && note.length() > MAX_NOTE_LENGTH) {
            throw badRequest("Notes must not exceed " + MAX_NOTE_LENGTH + " characters.");
        }
        if (reason != null && reason.length() > MAX_REASON_LENGTH) {
            throw badRequest("Reasons must not exceed " + MAX_REASON_LENGTH + " characters.");
        }
        if (request.status() == null && note == null) {
            throw badRequest("Provide a status change or a non-empty note.");
        }
        if (request.status() == null && reason != null) {
            throw badRequest("A reason can only be supplied with a status change.");
        }

        boolean statusChanged = request.status() != null && request.status() != currentStatus;
        if (!statusChanged && note == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The exception has no changes to apply.");
        }
        if (!statusChanged && reason != null) {
            throw badRequest("A reason can only be supplied with a status change.");
        }

        if (statusChanged && currentStatus == ExceptionStatus.RESOLVED && request.status() != ExceptionStatus.OPEN) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A resolved exception can only be reopened as OPEN.");
        }
        if (statusChanged
                && (request.status() == ExceptionStatus.RESOLVED
                        || currentStatus == ExceptionStatus.RESOLVED)
                && reason == null) {
            throw badRequest("A reason is required to resolve or reopen an exception.");
        }

        ExceptionStatus nextStatus = statusChanged ? request.status() : currentStatus;
        String nextResolutionReason = statusChanged
                ? (nextStatus == ExceptionStatus.RESOLVED ? reason : null)
                : null;
        return new ReviewDecision(statusChanged, nextStatus, note, reason, nextResolutionReason);
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.strip();
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    public record ReviewDecision(
            boolean statusChanged,
            ExceptionStatus nextStatus,
            String note,
            String reason,
            String nextResolutionReason) {
    }
}
