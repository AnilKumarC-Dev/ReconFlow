package io.reconflow.contracts;

public record ValidationIssue(Integer rowNumber, String field, String message) {
}
