package io.reconflow.importer.application;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import io.reconflow.contracts.FeedType;
import io.reconflow.contracts.ImportFileResponse;
import io.reconflow.contracts.NormalizedTradeResponse;
import io.reconflow.contracts.PageResponse;

@Service
public class ImportWorkflowService {

    private final CsvTradeValidator validator;
    private final ImportPersistenceService persistenceService;

    public ImportWorkflowService(CsvTradeValidator validator, ImportPersistenceService persistenceService) {
        this.validator = validator;
        this.persistenceService = persistenceService;
    }

    public ImportFileResponse upload(UUID runId, FeedType feedType, String fileName, byte[] content) {
        if (fileName == null || fileName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded file must have a filename.");
        }
        if (fileName.length() > 512) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The filename must not exceed 512 characters.");
        }

        CsvValidationResult validation = validator.validate(feedType, fileName, content);
        return persistenceService.store(
                runId,
                feedType,
                fileName,
                sha256(content),
                content,
                validation);
    }

    public java.util.List<ImportFileResponse> getCurrentFiles(UUID runId) {
        return persistenceService.getCurrentFiles(runId);
    }

    public PageResponse<NormalizedTradeResponse> getNormalizedTrades(UUID fileId, int page, int size) {
        return persistenceService.getNormalizedTrades(fileId, page, size);
    }

    private String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime.", exception);
        }
    }
}
