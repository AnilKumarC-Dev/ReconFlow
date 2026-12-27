package io.reconflow.run.application;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.contracts.FeedType;
import io.reconflow.contracts.ExceptionHistoryResponse;
import io.reconflow.contracts.ExceptionResponse;
import io.reconflow.contracts.ExceptionReviewRequest;
import io.reconflow.contracts.ExceptionStatus;
import io.reconflow.contracts.ExceptionSyncResponse;
import io.reconflow.contracts.DashboardSummaryResponse;
import io.reconflow.contracts.ExceptionSuggestionResponse;
import io.reconflow.contracts.ImportFileResponse;
import io.reconflow.contracts.MatchExecutionRequest;
import io.reconflow.contracts.MatchExecutionResponse;
import io.reconflow.contracts.MatchResultResponse;
import io.reconflow.contracts.PageResponse;
import io.reconflow.contracts.RunHistoryResponse;
import io.reconflow.run.domain.RunStatus;
import io.reconflow.run.integration.ImportServiceClient;
import io.reconflow.run.integration.ExceptionServiceClient;
import io.reconflow.run.integration.MatchingServiceClient;
import io.reconflow.run.integration.ReportingServiceClient;
import io.reconflow.run.integration.AnalysisServiceClient;

@Service
public class RunWorkflowService {

    private final RunApplicationService runApplicationService;
    private final ImportServiceClient importServiceClient;
    private final MatchingServiceClient matchingServiceClient;
    private final ExceptionServiceClient exceptionServiceClient;
    private final ReportingServiceClient reportingServiceClient;
    private final AnalysisServiceClient analysisServiceClient;

    public RunWorkflowService(
            RunApplicationService runApplicationService,
            ImportServiceClient importServiceClient,
            MatchingServiceClient matchingServiceClient,
            ExceptionServiceClient exceptionServiceClient,
            ReportingServiceClient reportingServiceClient,
            AnalysisServiceClient analysisServiceClient) {
        this.runApplicationService = runApplicationService;
        this.importServiceClient = importServiceClient;
        this.matchingServiceClient = matchingServiceClient;
        this.exceptionServiceClient = exceptionServiceClient;
        this.reportingServiceClient = reportingServiceClient;
        this.analysisServiceClient = analysisServiceClient;
    }

    public ImportFileResponse upload(UUID runId, FeedType feedType, MultipartFile file) {
        runApplicationService.requirePending(runId);
        if (file.getOriginalFilename() == null || file.getOriginalFilename().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded file must have a filename.");
        }

        ImportFileResponse uploaded = importServiceClient.upload(runId, feedType, file);
        if (!runId.equals(uploaded.runId()) || feedType != uploaded.feedType()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "The import service returned a feed response for a different run or feed.");
        }
        runApplicationService.attachFile(runId, uploaded);
        return uploaded;
    }

    public RunResponse start(UUID runId) {
        RunResponse run = runApplicationService.get(runId);
        if (run.status() != RunStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a PENDING run can be started.");
        }
        if (run.internalFileId() == null || run.externalFileId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Upload both INTERNAL and EXTERNAL feeds before starting the run.");
        }

        List<ImportFileResponse> files = importServiceClient.getCurrentFiles(runId);
        ImportFileResponse internal = findFeed(files, FeedType.INTERNAL);
        ImportFileResponse external = findFeed(files, FeedType.EXTERNAL);
        RunResponse running = runApplicationService.start(runId, internal, external);
        MatchExecutionResponse results;
        try {
            results = matchingServiceClient.execute(
                    runId,
                    new MatchExecutionRequest(
                            running.internalFileId(),
                            running.externalFileId(),
                            running.ruleVersion()));
            ExceptionSyncResponse synchronizedExceptions = exceptionServiceClient.sync(runId);
            if (synchronizedExceptions.exceptionCount() != results.exceptionCount()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "The exception service returned an inconsistent exception count.");
            }
        } catch (ResponseStatusException exception) {
            String reason = exception.getReason();
            if (reason == null || reason.isBlank()) {
                reason = "Run processing failed with HTTP " + exception.getStatusCode().value() + ".";
            }
            return runApplicationService.fail(runId, reason);
        }
        return runApplicationService.complete(runId, results);
    }

    public PageResponse<MatchResultResponse> getResults(
            UUID runId,
            int page,
            int size) {
        if (page < 0 || size < 1 || size > 1_000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be zero or greater and size must be between 1 and 1000.");
        }
        RunResponse run = runApplicationService.get(runId);
        if (run.status() != RunStatus.COMPLETED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Results are available only after a run completes successfully.");
        }
        return matchingServiceClient.getResults(runId, page, size);
    }

    public PageResponse<ExceptionResponse> getExceptions(
            UUID runId,
            ExceptionStatus status,
            int page,
            int size) {
        if (page < 0 || size < 1 || size > 1_000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be zero or greater and size must be between 1 and 1000.");
        }
        RunResponse run = runApplicationService.get(runId);
        if (run.status() != RunStatus.COMPLETED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Exceptions are available only after a run completes successfully.");
        }
        return exceptionServiceClient.getRunExceptions(runId, status, page, size);
    }

    public ExceptionResponse getException(UUID exceptionId) {
        return exceptionServiceClient.getException(exceptionId);
    }

    public ExceptionResponse updateException(UUID exceptionId, ExceptionReviewRequest request) {
        return exceptionServiceClient.updateException(exceptionId, request);
    }

    public PageResponse<ExceptionHistoryResponse> getExceptionHistory(
            UUID exceptionId,
            int page,
            int size) {
        if (page < 0 || size < 1 || size > 1_000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be zero or greater and size must be between 1 and 1000.");
        }
        return exceptionServiceClient.getHistory(exceptionId, page, size);
    }

    public PageResponse<RunHistoryResponse> getReportHistory(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be zero or greater and size must be between 1 and 100.");
        }
        return reportingServiceClient.getRunHistory(page, size);
    }

    public byte[] getCsvReport(UUID runId) {
        return reportingServiceClient.getCsv(runId);
    }

    public DashboardSummaryResponse getDashboard() {
        return analysisServiceClient.getDashboard();
    }

    public ExceptionSuggestionResponse getExceptionSuggestions(UUID exceptionId) {
        return analysisServiceClient.getSuggestions(exceptionId);
    }

    private ImportFileResponse findFeed(List<ImportFileResponse> files, FeedType feedType) {
        return files.stream()
                .filter(file -> file.feedType() == feedType)
                .findFirst()
                .orElse(null);
    }
}
