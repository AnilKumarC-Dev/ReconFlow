package io.reconflow.matching.application;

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
import io.reconflow.contracts.MatchExecutionResponse;
import io.reconflow.matching.domain.MatchOutcome;
import io.reconflow.matching.persistence.MatchExecution;
import io.reconflow.matching.persistence.MatchExecutionRepository;
import io.reconflow.matching.persistence.MatchResult;
import io.reconflow.matching.persistence.MatchResultRepository;

@Service
public class MatchPersistenceService {

    private final MatchExecutionRepository executionRepository;
    private final MatchResultRepository resultRepository;
    private final AuditLogWriter auditLogWriter;

    public MatchPersistenceService(
            MatchExecutionRepository executionRepository,
            MatchResultRepository resultRepository,
            AuditLogRepository auditLogRepository) {
        this.executionRepository = executionRepository;
        this.resultRepository = resultRepository;
        this.auditLogWriter = new AuditLogWriter(auditLogRepository);
    }

    @Transactional
    public MatchExecutionResponse store(
            UUID runId,
            UUID internalFileId,
            UUID externalFileId,
            String ruleVersion,
            List<MatchOutcome> outcomes) {
        MatchExecution existing = executionRepository.findById(runId).orElse(null);
        if (existing != null) {
            return existingResponse(existing, internalFileId, externalFileId, ruleVersion);
        }

        long matchedCount = outcomes.stream()
                .filter(outcome -> outcome.reasonCodes().isEmpty())
                .count();
        long exceptionCount = outcomes.size() - matchedCount;
        MatchExecution execution = executionRepository.saveAndFlush(new MatchExecution(
                runId,
                internalFileId,
                externalFileId,
                ruleVersion,
                outcomes.size(),
                matchedCount,
                exceptionCount,
                Instant.now()));
        resultRepository.saveAll(outcomes.stream()
                .map(outcome -> new MatchResult(runId, outcome))
                .toList());
        auditLogWriter.record(
                "MATCHING_COMPLETED",
                "MATCH_EXECUTION",
                runId.toString(),
                runId,
                Map.of(
                        "internalFileId", internalFileId.toString(),
                        "externalFileId", externalFileId.toString(),
                        "ruleVersion", ruleVersion,
                        "recordCount", execution.getRecordCount(),
                        "matchedCount", execution.getMatchedCount(),
                        "exceptionCount", execution.getExceptionCount()));
        return response(execution);
    }

    private MatchExecutionResponse existingResponse(
            MatchExecution existing,
            UUID internalFileId,
            UUID externalFileId,
            String ruleVersion) {
        if (!existing.getInternalFileId().equals(internalFileId)
                || !existing.getExternalFileId().equals(externalFileId)
                || !existing.getRuleVersion().equals(ruleVersion)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A matching execution already exists for different inputs or rules.");
        }
        return response(existing);
    }

    private MatchExecutionResponse response(MatchExecution execution) {
        return new MatchExecutionResponse(
                execution.getRecordCount(),
                execution.getMatchedCount(),
                execution.getExceptionCount());
    }
}
