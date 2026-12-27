package io.reconflow.reporting.application;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.reconflow.audit.AuditLogRepository;
import io.reconflow.audit.AuditLogWriter;
import io.reconflow.reporting.domain.ReportExport;
import io.reconflow.reporting.persistence.ReportExportRepository;

@Service
public class ReportPersistenceService {

    private final ReportExportRepository reportExportRepository;
    private final AuditLogWriter auditLogWriter;

    public ReportPersistenceService(
            ReportExportRepository reportExportRepository,
            AuditLogRepository auditLogRepository) {
        this.reportExportRepository = reportExportRepository;
        this.auditLogWriter = new AuditLogWriter(auditLogRepository);
    }

    @Transactional
    public void recordExport(UUID runId, long recordCount, String contentSha256) {
        Instant generatedAt = Instant.now();
        ReportExport export = reportExportRepository.save(
                new ReportExport(runId, generatedAt, recordCount, contentSha256));
        auditLogWriter.record(
                "REPORT_EXPORTED",
                "REPORT_EXPORT",
                export.getId().toString(),
                runId,
                Map.of(
                        "recordCount", recordCount,
                        "contentSha256", contentSha256));
    }
}
