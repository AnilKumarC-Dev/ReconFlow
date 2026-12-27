package io.reconflow.contracts;

public record ExceptionReasonCount(
        String reasonCode,
        long exceptionCount) {
}
