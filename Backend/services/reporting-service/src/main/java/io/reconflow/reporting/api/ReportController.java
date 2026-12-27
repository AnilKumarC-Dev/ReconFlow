package io.reconflow.reporting.api;

import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.reconflow.contracts.PageResponse;
import io.reconflow.contracts.RunHistoryResponse;
import io.reconflow.reporting.application.GeneratedReport;
import io.reconflow.reporting.application.ReportApplicationService;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportApplicationService reportApplicationService;

    public ReportController(ReportApplicationService reportApplicationService) {
        this.reportApplicationService = reportApplicationService;
    }

    @GetMapping("/runs")
    public PageResponse<RunHistoryResponse> runHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return reportApplicationService.runHistory(page, size);
    }

    @GetMapping(path = "/runs/{runId}/report.csv", produces = "text/csv")
    public ResponseEntity<byte[]> exportCsv(@PathVariable UUID runId) {
        GeneratedReport report = reportApplicationService.exportCsv(runId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"reconflow-run-" + runId + ".csv\"")
                .body(report.content());
    }
}
