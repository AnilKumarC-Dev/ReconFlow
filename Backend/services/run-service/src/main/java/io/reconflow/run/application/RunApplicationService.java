package io.reconflow.run.application;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.audit.AuditLogRepository;
import io.reconflow.audit.AuditLogWriter;
import io.reconflow.contracts.FeedType;
import io.reconflow.contracts.ImportFileResponse;
import io.reconflow.contracts.MatchExecutionResponse;
import io.reconflow.run.domain.ReconciliationRun;
import io.reconflow.run.domain.RunStatus;
import io.reconflow.run.persistence.RunRepository;

@Service
public class RunApplicationService {

    private static final int MAX_PAGE_SIZE = 100;

    private final RunRepository runRepository;
    private final AuditLogWriter auditLogWriter;

    public RunApplicationService(RunRepository runRepository, AuditLogRepository auditLogRepository) {
        this.runRepository = runRepository;
        this.auditLogWriter = new AuditLogWriter(auditLogRepository);
    }

    @Transactional
    public RunResponse create() {
        ReconciliationRun run = runRepository.save(ReconciliationRun.pending(Instant.now()));
        auditLogWriter.record(
                "RUN_CREATED",
                "RUN",
                run.getId().toString(),
                run.getId(),
                Map.of("status", run.getStatus().name(), "ruleVersion", run.getRuleVersion()));
        return RunResponse.from(run);
    }

    @Transactional(readOnly = true)
    public PageResponse<RunResponse> list(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be zero or greater and size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }

        Page<RunResponse> result = runRepository
                .findAllByOrderByCreatedAtDesc(PageRequest.of(page, size))
                .map(RunResponse::from);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public RunResponse get(UUID runId) {
        return RunResponse.from(findRun(runId));
    }

    @Transactional(readOnly = true)
    public void requirePending(UUID runId) {
        ReconciliationRun run = findRun(runId);
        if (run.getStatus() != RunStatus.PENDING) {
            throw conflict("Files can only be uploaded while the run is PENDING.");
        }
    }

    @Transactional
    public RunResponse attachFile(UUID runId, ImportFileResponse file) {
        ReconciliationRun run = findRun(runId);
        if (run.getStatus() != RunStatus.PENDING) {
            throw conflict("Files can only be uploaded while the run is PENDING.");
        }

        int updated = switch (file.feedType()) {
            case INTERNAL -> runRepository.attachInternalFile(runId, file.id(), RunStatus.PENDING, Instant.now());
            case EXTERNAL -> runRepository.attachExternalFile(runId, file.id(), RunStatus.PENDING, Instant.now());
        };
        if (updated != 1) {
            throw conflict("The run started while the feed was uploading. Create a new run to upload files.");
        }

        auditLogWriter.record(
                "FEED_ATTACHED",
                "RUN",
                runId.toString(),
                runId,
                Map.of(
                        "feedType", file.feedType().name(),
                        "fileId", file.id().toString(),
                        "valid", file.valid(),
                        "recordCount", file.recordCount()));
        return RunResponse.from(findRun(runId));
    }

    @Transactional
    public RunResponse start(UUID runId, ImportFileResponse internal, ImportFileResponse external) {
        ReconciliationRun run = findRun(runId);
        if (run.getStatus() != RunStatus.PENDING) {
            throw conflict("Only a PENDING run can be started.");
        }
        if (run.getInternalFileId() == null || run.getExternalFileId() == null) {
            throw conflict("Upload both INTERNAL and EXTERNAL feeds before starting the run.");
        }

        boolean correctFiles = internal != null
                && external != null
                && internal.feedType() == FeedType.INTERNAL
                && external.feedType() == FeedType.EXTERNAL
                && internal.id().equals(run.getInternalFileId())
                && external.id().equals(run.getExternalFileId());
        if (!correctFiles) {
            throw conflict("The current uploaded feeds do not match this run. Re-upload both feeds before starting.");
        }
        if (!internal.valid() || !external.valid()) {
            throw conflict("Both feeds must pass server-side validation before starting the run.");
        }

        Instant startedAt = Instant.now();
        int updated = runRepository.startIfPending(
                runId,
                RunStatus.PENDING,
                RunStatus.RUNNING,
                startedAt);
        if (updated != 1) {
            throw conflict("This run has already been started.");
        }

        auditLogWriter.record(
                "RUN_STARTED",
                "RUN",
                runId.toString(),
                runId,
                Map.of("ruleVersion", run.getRuleVersion()));
        return RunResponse.from(findRun(runId));
    }

    @Transactional
    public RunResponse complete(UUID runId, MatchExecutionResponse results) {
        if (results.recordCount() < 0
                || results.matchedCount() < 0
                || results.exceptionCount() < 0
                || results.matchedCount() > results.recordCount()
                || results.exceptionCount() != results.recordCount() - results.matchedCount()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "The matching service returned inconsistent result counts.");
        }

        Instant completedAt = Instant.now();
        int updated = runRepository.completeIfRunning(
                runId,
                RunStatus.RUNNING,
                RunStatus.COMPLETED,
                results.recordCount(),
                results.matchedCount(),
                results.exceptionCount(),
                completedAt);
        if (updated != 1) {
            throw conflict("Only a RUNNING run can be completed.");
        }

        auditLogWriter.record(
                "RUN_COMPLETED",
                "RUN",
                runId.toString(),
                runId,
                Map.of(
                        "recordCount", results.recordCount(),
                        "matchedCount", results.matchedCount(),
                        "exceptionCount", results.exceptionCount()));
        return RunResponse.from(findRun(runId));
    }

    @Transactional
    public RunResponse fail(UUID runId, String failureReason) {
        if (failureReason == null || failureReason.isBlank()) {
            throw new IllegalArgumentException("A failure reason is required.");
        }
        String storedReason = failureReason.length() > 1_000
                ? failureReason.substring(0, 1_000)
                : failureReason;
        Instant completedAt = Instant.now();
        int updated = runRepository.failIfRunning(
                runId,
                RunStatus.RUNNING,
                RunStatus.FAILED,
                storedReason,
                completedAt);
        if (updated != 1) {
            throw conflict("Only a RUNNING run can be marked FAILED.");
        }

        auditLogWriter.record(
                "RUN_FAILED",
                "RUN",
                runId.toString(),
                runId,
                Map.of("failureReason", storedReason));
        return RunResponse.from(findRun(runId));
    }

    private ReconciliationRun findRun(UUID runId) {
        return runRepository.findById(runId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Run was not found."));
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
