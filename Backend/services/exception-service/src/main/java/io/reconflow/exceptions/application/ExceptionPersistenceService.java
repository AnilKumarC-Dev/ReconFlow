package io.reconflow.exceptions.application;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.audit.AuditLogRepository;
import io.reconflow.audit.AuditLogWriter;
import io.reconflow.contracts.ExceptionSyncResponse;
import io.reconflow.contracts.MatchResultResponse;
import io.reconflow.contracts.MatchStatus;
import io.reconflow.exceptions.domain.ExceptionRunSync;
import io.reconflow.exceptions.domain.ReconciliationException;
import io.reconflow.exceptions.persistence.ExceptionRunSyncRepository;
import io.reconflow.exceptions.persistence.ReconciliationExceptionRepository;

@Service
public class ExceptionPersistenceService {

    private final ExceptionRunSyncRepository syncRepository;
    private final ReconciliationExceptionRepository exceptionRepository;
    private final AuditLogWriter auditLogWriter;

    public ExceptionPersistenceService(
            ExceptionRunSyncRepository syncRepository,
            ReconciliationExceptionRepository exceptionRepository,
            AuditLogRepository auditLogRepository) {
        this.syncRepository = syncRepository;
        this.exceptionRepository = exceptionRepository;
        this.auditLogWriter = new AuditLogWriter(auditLogRepository);
    }

    @Transactional
    public ExceptionSyncResponse store(UUID runId, List<MatchResultResponse> matchResults) {
        ExceptionRunSync existing = syncRepository.findById(runId).orElse(null);
        if (existing != null) {
            return new ExceptionSyncResponse(existing.getExceptionCount());
        }

        if (matchResults.stream().anyMatch(result -> !runId.equals(result.runId()))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "The matching service returned results for a different run.");
        }
        if (matchResults.stream().anyMatch(result -> result.status() != MatchStatus.EXCEPTION
                || result.reasonCodes() == null
                || result.reasonCodes().isEmpty())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "The matching service returned an exception without reason codes.");
        }

        Instant syncedAt = Instant.now();
        ExceptionRunSync sync = syncRepository.saveAndFlush(
                new ExceptionRunSync(runId, matchResults.size(), syncedAt));
        exceptionRepository.saveAll(matchResults.stream()
                .map(result -> new ReconciliationException(runId, result, syncedAt))
                .toList());
        auditLogWriter.record(
                "EXCEPTIONS_CREATED",
                "EXCEPTION_RUN",
                runId.toString(),
                runId,
                Map.of("exceptionCount", sync.getExceptionCount()));
        return new ExceptionSyncResponse(sync.getExceptionCount());
    }
}
