package io.reconflow.analysis.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.analysis.integration.AnalysisDataClient;
import io.reconflow.contracts.ExceptionAnalyticsResponse;
import io.reconflow.contracts.ExceptionReasonCount;
import io.reconflow.contracts.RunHistoryResponse;

@ExtendWith(MockitoExtension.class)
class DashboardSummaryServiceTest {

    @Mock
    private AnalysisDataClient analysisDataClient;

    @InjectMocks
    private DashboardSummaryService dashboardSummaryService;

    @Test
    void buildsLatestRunRecentRunsRatesAndReviewBreakdown() {
        RunHistoryResponse newestCompleted = run("COMPLETED", 10, 8, 2, "2026-12-24T09:00:00Z");
        RunHistoryResponse pending = run("RUNNING", 0, 0, 0, null);
        RunHistoryResponse olderCompleted = run("COMPLETED", 0, 0, 0, "2026-12-23T09:00:00Z");
        when(analysisDataClient.getRecentRuns()).thenReturn(List.of(newestCompleted, pending, olderCompleted));
        when(analysisDataClient.getExceptionAnalytics()).thenReturn(new ExceptionAnalyticsResponse(
                1,
                1,
                1,
                List.of(new ExceptionReasonCount("QUANTITY_MISMATCH", 2))));

        var summary = dashboardSummaryService.getSummary();

        assertEquals(newestCompleted, summary.latestCompletedRun());
        assertEquals(3, summary.recentRuns().size());
        assertEquals(2, summary.matchRates().size());
        assertNull(summary.matchRates().getFirst().matchRate());
        assertEquals(
                0,
                summary.matchRates().getLast().matchRate().compareTo(new java.math.BigDecimal("80.00")));
        assertEquals(1, summary.openReviewCount());
        assertEquals(1, summary.inReviewCount());
        assertEquals(1, summary.resolvedReviewCount());
        assertEquals("QUANTITY_MISMATCH", summary.exceptionBreakdown().getFirst().reasonCode());
    }

    @Test
    void rejectsCompletedRunTotalsThatCannotReconcile() {
        when(analysisDataClient.getRecentRuns())
                .thenReturn(List.of(run("COMPLETED", 10, 8, 1, "2026-12-24T09:00:00Z")));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> dashboardSummaryService.getSummary());

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
    }

    @Test
    void rejectsNegativeReviewAnalytics() {
        when(analysisDataClient.getRecentRuns()).thenReturn(List.of());
        when(analysisDataClient.getExceptionAnalytics()).thenReturn(new ExceptionAnalyticsResponse(
                -1,
                0,
                0,
                List.of()));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> dashboardSummaryService.getSummary());

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
    }

    private RunHistoryResponse run(
            String status,
            long recordCount,
            long matchedCount,
            long exceptionCount,
            String completedAt) {
        Instant completed = completedAt == null ? null : Instant.parse(completedAt);
        return new RunHistoryResponse(
                UUID.randomUUID(),
                status,
                Instant.parse("2026-12-24T08:00:00Z"),
                completed == null ? Instant.parse("2026-12-24T08:00:00Z") : completed,
                null,
                completed,
                "exact-v1",
                UUID.randomUUID(),
                UUID.randomUUID(),
                recordCount,
                matchedCount,
                exceptionCount,
                null);
    }
}
