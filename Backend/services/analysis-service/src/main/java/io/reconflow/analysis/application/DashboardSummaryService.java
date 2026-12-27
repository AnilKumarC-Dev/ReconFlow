package io.reconflow.analysis.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.analysis.integration.AnalysisDataClient;
import io.reconflow.contracts.DashboardSummaryResponse;
import io.reconflow.contracts.ExceptionAnalyticsResponse;
import io.reconflow.contracts.MatchRatePoint;
import io.reconflow.contracts.RunHistoryResponse;

@Service
public class DashboardSummaryService {

    private static final int RECENT_RUN_COUNT = 6;
    private static final String COMPLETED = "COMPLETED";

    private final AnalysisDataClient analysisDataClient;

    public DashboardSummaryService(AnalysisDataClient analysisDataClient) {
        this.analysisDataClient = analysisDataClient;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary() {
        List<RunHistoryResponse> runs = analysisDataClient.getRecentRuns();
        List<RunHistoryResponse> recentRuns = runs.stream()
                .limit(RECENT_RUN_COUNT)
                .toList();
        List<RunHistoryResponse> completedRuns = runs.stream()
                .filter(run -> COMPLETED.equals(run.status()))
                .peek(this::validateRunCounts)
                .sorted(Comparator.comparing(
                        RunHistoryResponse::completedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(RECENT_RUN_COUNT)
                .toList();
        List<MatchRatePoint> matchRates = new ArrayList<>(completedRuns.stream()
                .map(run -> new MatchRatePoint(
                        run.id(),
                        run.completedAt(),
                        run.recordCount(),
                        run.matchedCount(),
                        run.recordCount() == 0
                                ? null
                                : BigDecimal.valueOf(run.matchedCount())
                                        .multiply(BigDecimal.valueOf(100))
                                        .divide(
                                                BigDecimal.valueOf(run.recordCount()),
                                                2,
                                                RoundingMode.HALF_UP)))
                .toList());
        Collections.reverse(matchRates);

        ExceptionAnalyticsResponse exceptionAnalytics = analysisDataClient.getExceptionAnalytics();
        validateExceptionAnalytics(exceptionAnalytics);
        RunHistoryResponse latestCompletedRun = completedRuns.isEmpty() ? null : completedRuns.getFirst();
        return new DashboardSummaryResponse(
                latestCompletedRun,
                recentRuns,
                matchRates,
                exceptionAnalytics.openCount(),
                exceptionAnalytics.inReviewCount(),
                exceptionAnalytics.resolvedCount(),
                exceptionAnalytics.reasonBreakdown());
    }

    private void validateRunCounts(RunHistoryResponse run) {
        if (run.completedAt() == null
                || run.recordCount() < 0
                || run.matchedCount() < 0
                || run.exceptionCount() < 0
                || run.matchedCount() > run.recordCount()
                || run.exceptionCount() != run.recordCount() - run.matchedCount()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "The run service returned inconsistent dashboard counts.");
        }
    }

    private void validateExceptionAnalytics(ExceptionAnalyticsResponse analytics) {
        if (analytics == null
                || analytics.openCount() < 0
                || analytics.inReviewCount() < 0
                || analytics.resolvedCount() < 0
                || analytics.reasonBreakdown() == null
                || analytics.reasonBreakdown().stream().anyMatch(reason -> reason == null
                        || reason.reasonCode() == null
                        || reason.reasonCode().isBlank()
                        || reason.exceptionCount() < 1)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "The exception service returned inconsistent dashboard counts.");
        }
    }
}
