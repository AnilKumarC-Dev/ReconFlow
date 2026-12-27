package io.reconflow.importer.application;

import java.util.List;

import io.reconflow.contracts.ValidationIssue;
import io.reconflow.importer.domain.NormalizedTradeData;

public record CsvValidationResult(
        boolean valid,
        int recordCount,
        int issueCount,
        boolean issuesTruncated,
        List<ValidationIssue> issues,
        List<NormalizedTradeData> normalizedTrades) {
}
