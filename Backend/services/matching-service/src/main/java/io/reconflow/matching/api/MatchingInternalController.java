package io.reconflow.matching.api;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.reconflow.contracts.MatchExecutionRequest;
import io.reconflow.contracts.MatchExecutionResponse;
import io.reconflow.contracts.MatchResultResponse;
import io.reconflow.contracts.MatchStatus;
import io.reconflow.contracts.PageResponse;
import io.reconflow.matching.application.MatchingApplicationService;

@RestController
@RequestMapping("/internal/runs/{runId}")
public class MatchingInternalController {

    private final MatchingApplicationService matchingApplicationService;

    public MatchingInternalController(MatchingApplicationService matchingApplicationService) {
        this.matchingApplicationService = matchingApplicationService;
    }

    @PostMapping("/execute")
    public MatchExecutionResponse execute(
            @PathVariable UUID runId,
            @RequestBody MatchExecutionRequest request) {
        return matchingApplicationService.execute(runId, request);
    }

    @GetMapping("/results")
    public PageResponse<MatchResultResponse> results(
            @PathVariable UUID runId,
            @RequestParam(required = false) MatchStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return matchingApplicationService.getResults(runId, status, page, size);
    }
}
