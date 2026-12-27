package io.reconflow.analysis.api;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.reconflow.analysis.application.DashboardSummaryService;
import io.reconflow.analysis.application.ExceptionSuggestionService;
import io.reconflow.contracts.DashboardSummaryResponse;
import io.reconflow.contracts.ExceptionSuggestionResponse;

@RestController
@RequestMapping("/internal/analysis")
public class AnalysisInternalController {

    private final DashboardSummaryService dashboardSummaryService;
    private final ExceptionSuggestionService exceptionSuggestionService;

    public AnalysisInternalController(
            DashboardSummaryService dashboardSummaryService,
            ExceptionSuggestionService exceptionSuggestionService) {
        this.dashboardSummaryService = dashboardSummaryService;
        this.exceptionSuggestionService = exceptionSuggestionService;
    }

    @GetMapping("/dashboard")
    public DashboardSummaryResponse dashboard() {
        return dashboardSummaryService.getSummary();
    }

    @GetMapping("/exceptions/{exceptionId}/suggestions")
    public ExceptionSuggestionResponse suggestions(@PathVariable UUID exceptionId) {
        return exceptionSuggestionService.getSuggestions(exceptionId);
    }
}
