package io.reconflow.analysis.application;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.analysis.integration.AnalysisDataClient;
import io.reconflow.audit.AuditLogRepository;
import io.reconflow.audit.AuditLogWriter;
import io.reconflow.contracts.ExceptionResponse;
import io.reconflow.contracts.ExceptionSuggestionResponse;

@Service
public class ExceptionSuggestionService {

    private final AnalysisDataClient analysisDataClient;
    private final ExceptionSuggestionPolicy suggestionPolicy;
    private final AuditLogWriter auditLogWriter;
    public ExceptionSuggestionService(
            AnalysisDataClient analysisDataClient,
            ExceptionSuggestionPolicy suggestionPolicy,
            AuditLogRepository auditLogRepository) {
        this.analysisDataClient = analysisDataClient;
        this.suggestionPolicy = suggestionPolicy;
        this.auditLogWriter = new AuditLogWriter(auditLogRepository);
    }

    @Transactional
    public ExceptionSuggestionResponse getSuggestions(UUID exceptionId) {
        ExceptionResponse exception = analysisDataClient.getException(exceptionId);
        if (exception.id() == null
                || exception.runId() == null
                || exception.reasonCodes() == null
                || exception.reasonCodes().isEmpty()
                || exception.reasonCodes().stream().anyMatch(code -> code == null || code.isBlank())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "The exception service returned incomplete exception data.");
        }

        List<io.reconflow.contracts.ExceptionSuggestion> suggestions = suggestionPolicy.suggest(exception);
        Instant generatedAt = Instant.now();
        auditLogWriter.record(
                "EXCEPTION_SUGGESTIONS_GENERATED",
                "EXCEPTION",
                exceptionId.toString(),
                exception.runId(),
                Map.of(
                        "source", "LOCAL_RULES",
                        "reasonCodes", exception.reasonCodes(),
                        "suggestionCount", suggestions.size()));
        return new ExceptionSuggestionResponse(exceptionId, "LOCAL_RULES", generatedAt, suggestions);
    }
}
