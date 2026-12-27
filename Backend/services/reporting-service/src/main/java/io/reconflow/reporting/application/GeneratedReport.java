package io.reconflow.reporting.application;

public record GeneratedReport(
        byte[] content,
        long recordCount,
        long matchedCount,
        long exceptionCount) {
}
