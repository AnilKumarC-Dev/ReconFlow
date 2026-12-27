package io.reconflow.run.api;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.reconflow.contracts.ExceptionHistoryResponse;
import io.reconflow.contracts.ExceptionResponse;
import io.reconflow.contracts.ExceptionReviewRequest;
import io.reconflow.contracts.ExceptionSuggestionResponse;
import io.reconflow.contracts.PageResponse;
import io.reconflow.run.application.RunWorkflowService;

@RestController
@RequestMapping("/api/exceptions")
public class ExceptionController {

    private final RunWorkflowService runWorkflowService;

    public ExceptionController(RunWorkflowService runWorkflowService) {
        this.runWorkflowService = runWorkflowService;
    }

    @GetMapping("/{exceptionId}")
    public ExceptionResponse get(@PathVariable UUID exceptionId) {
        return runWorkflowService.getException(exceptionId);
    }

    @PatchMapping("/{exceptionId}")
    public ExceptionResponse update(
            @PathVariable UUID exceptionId,
            @RequestBody ExceptionReviewRequest request) {
        return runWorkflowService.updateException(exceptionId, request);
    }

    @GetMapping("/{exceptionId}/history")
    public PageResponse<ExceptionHistoryResponse> history(
            @PathVariable UUID exceptionId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return runWorkflowService.getExceptionHistory(exceptionId, page, size);
    }

    @GetMapping("/{exceptionId}/suggestions")
    public ExceptionSuggestionResponse suggestions(@PathVariable UUID exceptionId) {
        return runWorkflowService.getExceptionSuggestions(exceptionId);
    }
}
