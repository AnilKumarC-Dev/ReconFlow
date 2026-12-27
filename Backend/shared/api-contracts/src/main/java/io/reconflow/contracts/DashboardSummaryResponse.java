package io.reconflow.contracts;

import java.util.List;

public record DashboardSummaryResponse(
        RunHistoryResponse latestCompletedRun,
        List<RunHistoryResponse> recentRuns,
        List<MatchRatePoint> matchRates,
        long openReviewCount,
        long inReviewCount,
        long resolvedReviewCount,
        List<ExceptionReasonCount> exceptionBreakdown) {
}
