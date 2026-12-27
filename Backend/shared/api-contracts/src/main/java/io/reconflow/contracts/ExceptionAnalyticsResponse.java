package io.reconflow.contracts;

import java.util.List;

public record ExceptionAnalyticsResponse(
        long openCount,
        long inReviewCount,
        long resolvedCount,
        List<ExceptionReasonCount> reasonBreakdown) {
}
