package io.reconflow.importer.application;

import java.time.Instant;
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
import io.reconflow.contracts.FeedType;
import io.reconflow.contracts.ImportFileResponse;
import io.reconflow.contracts.NormalizedTradeResponse;
import io.reconflow.contracts.PageResponse;
import io.reconflow.importer.domain.NormalizedTradeData;
import io.reconflow.importer.persistence.ImportFile;
import io.reconflow.importer.persistence.ImportFileRepository;
import io.reconflow.importer.persistence.NormalizedTrade;
import io.reconflow.importer.persistence.NormalizedTradeRepository;

@Service
public class ImportPersistenceService {

    private final ImportFileRepository importFileRepository;
    private final NormalizedTradeRepository normalizedTradeRepository;
    private final AuditLogWriter auditLogWriter;

    public ImportPersistenceService(
            ImportFileRepository importFileRepository,
            NormalizedTradeRepository normalizedTradeRepository,
            AuditLogRepository auditLogRepository) {
        this.importFileRepository = importFileRepository;
        this.normalizedTradeRepository = normalizedTradeRepository;
        this.auditLogWriter = new AuditLogWriter(auditLogRepository);
    }

    @Transactional
    public ImportFileResponse store(
            UUID runId,
            FeedType feedType,
            String fileName,
            String contentSha256,
            byte[] content,
            CsvValidationResult validation) {
        importFileRepository.retireCurrent(runId, feedType);
        ImportFile file = importFileRepository.saveAndFlush(new ImportFile(
                runId,
                feedType,
                fileName,
                contentSha256,
                validation.valid(),
                validation.recordCount(),
                validation.issueCount(),
                validation.issuesTruncated(),
                validation.issues(),
                Instant.now(),
                content));

        if (validation.valid()) {
            List<NormalizedTrade> trades = validation.normalizedTrades().stream()
                    .map(trade -> toEntity(file.getId(), trade))
                    .toList();
            normalizedTradeRepository.saveAll(trades);
        }

        auditLogWriter.record(
                "FEED_UPLOADED",
                "IMPORT_FILE",
                file.getId().toString(),
                runId,
                Map.of(
                        "feedType", feedType.name(),
                        "contentSha256", contentSha256,
                        "valid", validation.valid(),
                        "recordCount", validation.recordCount(),
                        "issueCount", validation.issueCount()));
        return file.toResponse();
    }

    @Transactional(readOnly = true)
    public List<ImportFileResponse> getCurrentFiles(UUID runId) {
        return importFileRepository.findByRunIdAndCurrentTrueOrderByUploadedAtAsc(runId)
                .stream()
                .map(ImportFile::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<NormalizedTradeResponse> getNormalizedTrades(UUID fileId, int page, int size) {
        if (page < 0 || size < 1 || size > 1_000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be zero or greater and size must be between 1 and 1000.");
        }

        ImportFile file = importFileRepository.findById(fileId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "An import file with this ID was not found."));
        if (!file.isValid()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Normalized trades are unavailable for an invalid file.");
        }

        Page<NormalizedTrade> trades = normalizedTradeRepository.findAllByFileIdOrderByRowNumber(
                file.getId(),
                PageRequest.of(page, size));
        return new PageResponse<>(
                trades.getContent().stream().map(NormalizedTrade::toResponse).toList(),
                trades.getNumber(),
                trades.getSize(),
                trades.getTotalElements(),
                trades.getTotalPages(),
                trades.isFirst(),
                trades.isLast());
    }

    private NormalizedTrade toEntity(UUID fileId, NormalizedTradeData trade) {
        return new NormalizedTrade(
                fileId,
                trade.rowNumber(),
                trade.tradeId(),
                trade.instrumentId(),
                trade.side(),
                trade.quantity(),
                trade.price(),
                trade.currency(),
                trade.settlementDate(),
                trade.sourceFields());
    }
}
