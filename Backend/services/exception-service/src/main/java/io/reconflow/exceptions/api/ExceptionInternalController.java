package io.reconflow.exceptions.api;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.reconflow.contracts.ExceptionHistoryResponse;
import io.reconflow.contracts.ExceptionResponse;
import io.reconflow.contracts.ExceptionReviewRequest;
import io.reconflow.contracts.ExceptionStatus;
import io.reconflow.contracts.ExceptionSyncResponse;
import io.reconflow.contracts.ExceptionAnalyticsResponse;
import io.reconflow.contracts.PageResponse;
import io.reconflow.exceptions.application.ExceptionApplicationService;

@RestController
@RequestMapping("/internal")
public class ExceptionInternalController {

    private final ExceptionApplicationService exceptionApplicationService;

    public ExceptionInternalController(ExceptionApplicationService exceptionApplicationService) {
        this.exceptionApplicationService = exceptionApplicationService;
    }

    @PostMapping("/runs/{runId}/exceptions/sync")
    public ExceptionSyncResponse sync(@PathVariable UUID runId) {
        return exceptionApplicationService.sync(runId);
    }

    @GetMapping("/analytics")
    public ExceptionAnalyticsResponse analytics() {
        return exceptionApplicationService.analytics();
    }

    @GetMapping("/runs/{runId}/exceptions")
    public PageResponse<ExceptionResponse> list(
            @PathVariable UUID runId,
            @RequestParam(required = false) ExceptionStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return exceptionApplicationService.list(runId, status, page, size);
    }

    @GetMapping("/exceptions/{exceptionId}")
    public ExceptionResponse get(@PathVariable UUID exceptionId) {
        return exceptionApplicationService.get(exceptionId);
    }

    @PatchMapping("/exceptions/{exceptionId}")
    public ExceptionResponse update(
            @PathVariable UUID exceptionId,
            @RequestBody ExceptionReviewRequest request) {
        return exceptionApplicationService.update(exceptionId, request);
    }

    @GetMapping("/exceptions/{exceptionId}/history")
    public PageResponse<ExceptionHistoryResponse> history(
            @PathVariable UUID exceptionId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return exceptionApplicationService.history(exceptionId, page, size);
    }
}
