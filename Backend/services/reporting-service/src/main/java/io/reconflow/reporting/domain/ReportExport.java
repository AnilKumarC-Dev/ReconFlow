package io.reconflow.reporting.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "report_export")
public class ReportExport {

    @Id
    @Column(name = "export_id", nullable = false)
    private UUID id;

    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    @Column(name = "record_count", nullable = false)
    private long recordCount;

    @Column(name = "content_sha256", nullable = false, length = 64)
    private String contentSha256;

    protected ReportExport() {
    }

    public ReportExport(UUID runId, Instant generatedAt, long recordCount, String contentSha256) {
        this.id = UUID.randomUUID();
        this.runId = runId;
        this.generatedAt = generatedAt;
        this.recordCount = recordCount;
        this.contentSha256 = contentSha256;
    }

    public UUID getId() {
        return id;
    }
}
