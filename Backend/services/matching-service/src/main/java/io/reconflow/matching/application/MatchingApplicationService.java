package io.reconflow.matching.application;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.contracts.MatchExecutionRequest;
import io.reconflow.contracts.MatchExecutionResponse;
import io.reconflow.contracts.MatchResultResponse;
import io.reconflow.contracts.MatchStatus;
import io.reconflow.contracts.NormalizedTradeResponse;
import io.reconflow.contracts.PageResponse;
import io.reconflow.matching.domain.MatchOutcome;
import io.reconflow.matching.domain.TradeMatcher;
import io.reconflow.matching.integration.ImportServiceClient;
import io.reconflow.matching.persistence.MatchExecution;
import io.reconflow.matching.persistence.MatchExecutionRepository;
import io.reconflow.matching.persistence.MatchResult;
import io.reconflow.matching.persistence.MatchResultRepository;

@Service
public class MatchingApplicationService {

    private static final String SUPPORTED_RULE_VERSION = "exact-v1";
    private static final int MAX_PAGE_SIZE = 1_000;

    private final ImportServiceClient importServiceClient;
    private final TradeMatcher tradeMatcher;
    private final MatchPersistenceService matchPersistenceService;
    private final MatchExecutionRepository executionRepository;
    private final MatchResultRepository resultRepository;

    public MatchingApplicationService(
            ImportServiceClient importServiceClient,
            TradeMatcher tradeMatcher,
            MatchPersistenceService matchPersistenceService,
            MatchExecutionRepository executionRepository,
            MatchResultRepository resultRepository) {
        this.importServiceClient = importServiceClient;
        this.tradeMatcher = tradeMatcher;
        this.matchPersistenceService = matchPersistenceService;
        this.executionRepository = executionRepository;
        this.resultRepository = resultRepository;
    }

    public MatchExecutionResponse execute(UUID runId, MatchExecutionRequest request) {
        if (request == null
                || request.internalFileId() == null
                || request.externalFileId() == null
                || request.ruleVersion() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Matching input is incomplete.");
        }
        if (!SUPPORTED_RULE_VERSION.equals(request.ruleVersion())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The matching rule version is not supported.");
        }

        MatchExecution existing = executionRepository.findById(runId).orElse(null);
        if (existing != null) {
            if (!existing.getInternalFileId().equals(request.internalFileId())
                    || !existing.getExternalFileId().equals(request.externalFileId())
                    || !existing.getRuleVersion().equals(request.ruleVersion())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "A matching execution already exists for different input files.");
            }
            return new MatchExecutionResponse(
                    existing.getRecordCount(),
                    existing.getMatchedCount(),
                    existing.getExceptionCount());
        }

        List<NormalizedTradeResponse> internalTrades = importServiceClient.getTrades(request.internalFileId());
        List<NormalizedTradeResponse> externalTrades = importServiceClient.getTrades(request.externalFileId());
        validateFileReferences(internalTrades, request.internalFileId());
        validateFileReferences(externalTrades, request.externalFileId());
        List<MatchOutcome> outcomes = tradeMatcher.compare(internalTrades, externalTrades);
        return matchPersistenceService.store(
                runId,
                request.internalFileId(),
                request.externalFileId(),
                request.ruleVersion(),
                outcomes);
    }

    @Transactional(readOnly = true)
    public PageResponse<MatchResultResponse> getResults(
            UUID runId,
            MatchStatus status,
            int page,
            int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be zero or greater and size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        if (!executionRepository.existsById(runId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Matching results were not found.");
        }

        PageRequest pageRequest = PageRequest.of(page, size);
        Page<MatchResult> results = status == null
                ? resultRepository.findAllByRunIdOrderByTradeIdAsc(runId, pageRequest)
                : resultRepository.findAllByRunIdAndStatusOrderByTradeIdAsc(runId, status, pageRequest);
        return new PageResponse<>(
                results.getContent().stream().map(MatchResult::toResponse).toList(),
                results.getNumber(),
                results.getSize(),
                results.getTotalElements(),
                results.getTotalPages(),
                results.isFirst(),
                results.isLast());
    }

    private void validateFileReferences(List<NormalizedTradeResponse> trades, UUID expectedFileId) {
        if (trades.stream().anyMatch(trade -> !expectedFileId.equals(trade.fileId()))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "The import service returned trades from a different file.");
        }
    }
}
