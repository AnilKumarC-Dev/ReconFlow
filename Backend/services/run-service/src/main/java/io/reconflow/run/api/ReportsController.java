package io.reconflow.run.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.reconflow.contracts.PageResponse;
import io.reconflow.contracts.RunHistoryResponse;
import io.reconflow.run.application.RunWorkflowService;

@RestController
@RequestMapping("/api/reports")
public class ReportsController {

    private final RunWorkflowService runWorkflowService;

    public ReportsController(RunWorkflowService runWorkflowService) {
        this.runWorkflowService = runWorkflowService;
    }

    @GetMapping("/runs")
    public PageResponse<RunHistoryResponse> runHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return runWorkflowService.getReportHistory(page, size);
    }
}
