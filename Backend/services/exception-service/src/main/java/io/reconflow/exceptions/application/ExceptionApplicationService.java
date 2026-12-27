package io.reconflow.exceptions.application;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
import io.reconflow.contracts.ExceptionEventType;
import io.reconflow.contracts.ExceptionHistoryResponse;
import io.reconflow.contracts.ExceptionResponse;
import io.reconflow.contracts.ExceptionReviewRequest;
import io.reconflow.contracts.ExceptionStatus;
import io.reconflow.contracts.ExceptionSyncResponse;
import io.reconflow.contracts.ExceptionAnalyticsResponse;
import io.reconflow.contracts.ExceptionReasonCount;
import io.reconflow.contracts.MatchResultResponse;
import io.reconflow.contracts.PageResponse;
import io.reconflow.exceptions.domain.ExceptionHistoryEntry;
import io.reconflow.exceptions.domain.ExceptionRunSync;
import io.reconflow.exceptions.domain.ReconciliationException;
import io.reconflow.exceptions.integration.MatchingServiceClient;
import io.reconflow.exceptions.persistence.ExceptionHistoryRepository;
import io.reconflow.exceptions.persistence.ExceptionRunSyncRepository;
import io.reconflow.exceptions.persistence.ReconciliationExceptionRepository;

@Service
public class ExceptionApplicationService {

    private static final int MAX_PAGE_SIZE = 1_000;

    private final MatchingServiceClient matchingServiceClient;
    private final ExceptionPersistenceService exceptionPersistenceService;
    private final ExceptionReviewPolicy reviewPolicy;
    private final ExceptionRunSyncRepository syncRepository;
    private final ReconciliationExceptionRepository exceptionRepository;
    private final ExceptionHistoryRepository historyRepository;
    private final AuditLogWriter auditLogWriter;

    public ExceptionApplicationService(
            MatchingServiceClient matchingServiceClient,
            ExceptionPersistenceService exceptionPersistenceService,
            ExceptionReviewPolicy reviewPolicy,
            ExceptionRunSyncRepository syncRepository,
            ReconciliationExceptionRepository exceptionRepository,
            ExceptionHistoryRepository historyRepository,
            AuditLogRepository auditLogRepository) {
        this.matchingServiceClient = matchingServiceClient;
        this.exceptionPersistenceService = exceptionPersistenceService;
        this.reviewPolicy = reviewPolicy;
        this.syncRepository = syncRepository;
        this.exceptionRepository = exceptionRepository;
        this.historyRepository = historyRepository;
        this.auditLogWriter = new AuditLogWriter(auditLogRepository);
    }

    public ExceptionSyncResponse sync(UUID runId) {
        ExceptionRunSync existing = syncRepository.findById(runId).orElse(null);
        if (existing != null) {
            return new ExceptionSyncResponse(existing.getExceptionCount());
        }
        List<MatchResultResponse> results = matchingServiceClient.getResults(runId);
        return exceptionPersistenceService.store(runId, results);
    }

    @Transactional(readOnly = true)
    public PageResponse<ExceptionResponse> list(
            UUID runId,
            ExceptionStatus status,
            int page,
            int size) {
        validatePage(page, size);
        Page<ReconciliationException> results = status == null
                ? exceptionRepository.findAllByRunIdOrderByTradeIdAsc(runId, PageRequest.of(page, size))
                : exceptionRepository.findAllByRunIdAndStatusOrderByTradeIdAsc(
                        runId,
                        status,
                        PageRequest.of(page, size));
        return new PageResponse<>(
                results.getContent().stream().map(ReconciliationException::toResponse).toList(),
                results.getNumber(),
                results.getSize(),
                results.getTotalElements(),
                results.getTotalPages(),
                results.isFirst(),
                results.isLast());
    }

    @Transactional(readOnly = true)
    public ExceptionResponse get(UUID exceptionId) {
        return findException(exceptionId).toResponse();
    }

    @Transactional(readOnly = true)
    public ExceptionAnalyticsResponse analytics() {
        List<ExceptionReasonCount> breakdown = exceptionRepository.countByReasonCode().stream()
                .map(reason -> new ExceptionReasonCount(reason.getReasonCode(), reason.getExceptionCount()))
                .toList();
        return new ExceptionAnalyticsResponse(
                exceptionRepository.countByStatus(ExceptionStatus.OPEN),
                exceptionRepository.countByStatus(ExceptionStatus.IN_REVIEW),
                exceptionRepository.countByStatus(ExceptionStatus.RESOLVED),
                breakdown);
    }

    @Transactional(readOnly = true)
    public PageResponse<ExceptionHistoryResponse> history(UUID exceptionId, int page, int size) {
        validatePage(page, size);
        findException(exceptionId);
        Page<ExceptionHistoryEntry> events = historyRepository.findAllByExceptionIdOrderByOccurredAtAscIdAsc(
                exceptionId,
                PageRequest.of(page, size));
        return new PageResponse<>(
                events.getContent().stream().map(ExceptionHistoryEntry::toResponse).toList(),
                events.getNumber(),
                events.getSize(),
                events.getTotalElements(),
                events.getTotalPages(),
                events.isFirst(),
                events.isLast());
    }

    @Transactional
    public ExceptionResponse update(UUID exceptionId, ExceptionReviewRequest request) {
        ReconciliationException exception = findException(exceptionId);
        ExceptionReviewPolicy.ReviewDecision decision = reviewPolicy.evaluate(exception.getStatus(), request);
        ExceptionStatus previousStatus = exception.getStatus();
        ExceptionStatus nextStatus = decision.nextStatus();
        Instant now = Instant.now();
        String resolutionReason = decision.nextResolutionReason();
        if (!decision.statusChanged()) {
            resolutionReason = exception.getResolutionReason();
        }
        exception.updateReview(nextStatus, resolutionReason, now);
        exceptionRepository.save(exception);

        List<ExceptionHistoryEntry> events = new ArrayList<>();
        if (decision.statusChanged()) {
            ExceptionHistoryEntry statusEvent = new ExceptionHistoryEntry(
                    exception.getId(),
                    exception.getRunId(),
                    ExceptionEventType.STATUS_CHANGED,
                    previousStatus,
                    nextStatus,
                    null,
                    decision.reason(),
                    now);
            events.add(statusEvent);
            Map<String, Object> details = new HashMap<>();
            details.put("previousStatus", previousStatus.name());
            details.put("newStatus", nextStatus.name());
            details.put("eventId", statusEvent.getId().toString());
            if (decision.reason() != null) {
                details.put("reason", decision.reason());
            }
            auditLogWriter.record(
                    "EXCEPTION_STATUS_CHANGED",
                    "EXCEPTION",
                    exception.getId().toString(),
                    exception.getRunId(),
                    details);
        }
        if (decision.note() != null) {
            ExceptionHistoryEntry noteEvent = new ExceptionHistoryEntry(
                    exception.getId(),
                    exception.getRunId(),
                    ExceptionEventType.NOTE_ADDED,
                    nextStatus,
                    nextStatus,
                    decision.note(),
                    null,
                    now.plusNanos(decision.statusChanged() ? 1 : 0));
            events.add(noteEvent);
            auditLogWriter.record(
                    "EXCEPTION_NOTE_ADDED",
                    "EXCEPTION",
                    exception.getId().toString(),
                    exception.getRunId(),
                    Map.of(
                            "eventId", noteEvent.getId().toString(),
                            "noteLength", decision.note().length()));
        }
        historyRepository.saveAll(events);
        return exception.toResponse();
    }

    private ReconciliationException findException(UUID exceptionId) {
        return exceptionRepository.findById(exceptionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Exception was not found."));
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be zero or greater and size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
    }
}
