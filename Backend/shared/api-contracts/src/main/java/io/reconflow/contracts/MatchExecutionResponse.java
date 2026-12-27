package io.reconflow.contracts;

public record MatchExecutionResponse(
        long recordCount,
        long matchedCount,
        long exceptionCount) {
}
