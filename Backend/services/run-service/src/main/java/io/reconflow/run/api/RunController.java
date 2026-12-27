package io.reconflow.run.api;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import io.reconflow.contracts.FeedType;
import io.reconflow.contracts.ExceptionResponse;
import io.reconflow.contracts.ExceptionStatus;
import io.reconflow.contracts.ImportFileResponse;
import io.reconflow.contracts.MatchResultResponse;
import io.reconflow.run.application.PageResponse;
import io.reconflow.run.application.RunApplicationService;
import io.reconflow.run.application.RunResponse;
import io.reconflow.run.application.RunWorkflowService;

@RestController
@RequestMapping("/api/runs")
public class RunController {

    private final RunApplicationService runApplicationService;
    private final RunWorkflowService runWorkflowService;

    public RunController(
            RunApplicationService runApplicationService,
            RunWorkflowService runWorkflowService) {
        this.runApplicationService = runApplicationService;
        this.runWorkflowService = runWorkflowService;
    }

    @PostMapping
    public ResponseEntity<RunResponse> create() {
        RunResponse run = runApplicationService.create();
        return ResponseEntity.created(URI.create("/api/runs/" + run.id())).body(run);
    }

    @GetMapping
    public PageResponse<RunResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return runApplicationService.list(page, size);
    }

    @GetMapping("/{runId}")
    public RunResponse get(@PathVariable UUID runId) {
        return runApplicationService.get(runId);
    }

    @GetMapping("/{runId}/results")
    public io.reconflow.contracts.PageResponse<MatchResultResponse> results(
            @PathVariable UUID runId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return runWorkflowService.getResults(runId, page, size);
    }

    @GetMapping("/{runId}/exceptions")
    public io.reconflow.contracts.PageResponse<ExceptionResponse> exceptions(
            @PathVariable UUID runId,
            @RequestParam(required = false) ExceptionStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return runWorkflowService.getExceptions(runId, status, page, size);
    }

    @PostMapping(path = "/{runId}/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportFileResponse> upload(
            @PathVariable UUID runId,
            @RequestParam("feedType") FeedType feedType,
            @RequestPart("file") MultipartFile file) {
        ImportFileResponse uploaded = runWorkflowService.upload(runId, feedType, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(uploaded);
    }

    @PostMapping("/{runId}/start")
    public ResponseEntity<RunResponse> start(@PathVariable UUID runId) {
        return ResponseEntity.ok(runWorkflowService.start(runId));
    }

    @GetMapping("/{runId}/report.csv")
    public ResponseEntity<byte[]> reportCsv(@PathVariable UUID runId) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"reconflow-run-" + runId + ".csv\"")
                .body(runWorkflowService.getCsvReport(runId));
    }
}
