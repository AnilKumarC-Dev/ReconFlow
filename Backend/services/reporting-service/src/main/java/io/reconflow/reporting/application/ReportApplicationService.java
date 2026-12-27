package io.reconflow.reporting.application;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.contracts.ExceptionResponse;
import io.reconflow.contracts.MatchResultResponse;
import io.reconflow.contracts.PageResponse;
import io.reconflow.contracts.RunHistoryResponse;
import io.reconflow.reporting.integration.RunServiceClient;

@Service
public class ReportApplicationService {

    private final RunServiceClient runServiceClient;
    private final ReportCsvGenerator reportCsvGenerator;
    private final ReportPersistenceService reportPersistenceService;

    public ReportApplicationService(
            RunServiceClient runServiceClient,
            ReportCsvGenerator reportCsvGenerator,
            ReportPersistenceService reportPersistenceService) {
        this.runServiceClient = runServiceClient;
        this.reportCsvGenerator = reportCsvGenerator;
        this.reportPersistenceService = reportPersistenceService;
    }

    public PageResponse<RunHistoryResponse> runHistory(int page, int size) {
        return runServiceClient.getRunHistory(page, size);
    }

    public GeneratedReport exportCsv(UUID runId) {
        RunHistoryResponse run = runServiceClient.getRun(runId);
        if (!"COMPLETED".equals(run.status())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Reports are available only for completed runs.");
        }

        List<MatchResultResponse> results = runServiceClient.getResults(runId);
        List<ExceptionResponse> exceptions = runServiceClient.getExceptions(runId);
        if (run.recordCount() < 0
                || run.matchedCount() < 0
                || run.exceptionCount() < 0
                || run.matchedCount() > run.recordCount()
                || run.exceptionCount() != run.recordCount() - run.matchedCount()
                || run.recordCount() != results.size()
                || run.exceptionCount() != exceptions.size()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "The run service returned inconsistent report totals.");
        }

        GeneratedReport report = reportCsvGenerator.generate(runId, results, exceptions);
        if (report.recordCount() != run.recordCount()
                || report.matchedCount() != run.matchedCount()
                || report.exceptionCount() != run.exceptionCount()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "The report rows do not match the completed run totals.");
        }
        reportPersistenceService.recordExport(runId, report.recordCount(), sha256(report.content()));
        return report;
    }

    private String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available in this Java runtime.", exception);
        }
    }
}
