package io.reconflow.run.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.reconflow.contracts.DashboardSummaryResponse;
import io.reconflow.run.application.RunWorkflowService;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final RunWorkflowService runWorkflowService;

    public DashboardController(RunWorkflowService runWorkflowService) {
        this.runWorkflowService = runWorkflowService;
    }

    @GetMapping
    public DashboardSummaryResponse summary() {
        return runWorkflowService.getDashboard();
    }
}
