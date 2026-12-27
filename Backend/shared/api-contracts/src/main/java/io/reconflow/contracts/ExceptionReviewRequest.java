package io.reconflow.contracts;

public record ExceptionReviewRequest(
        ExceptionStatus status,
        String note,
        String reason) {
}
