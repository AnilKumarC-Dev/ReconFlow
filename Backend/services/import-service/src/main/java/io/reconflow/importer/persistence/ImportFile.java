package io.reconflow.importer.persistence;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import io.reconflow.contracts.FeedType;
import io.reconflow.contracts.ImportFileResponse;
import io.reconflow.contracts.ValidationIssue;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "import_file")
public class ImportFile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "file_id", nullable = false)
    private UUID id;

    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Enumerated(EnumType.STRING)
    @Column(name = "feed_type", nullable = false, length = 8)
    private FeedType feedType;

    @Column(name = "file_name", nullable = false, length = 512)
    private String fileName;

    @Column(name = "content_sha256", nullable = false, length = 64)
    private String contentSha256;

    @Column(nullable = false)
    private boolean valid;

    @Column(name = "record_count", nullable = false)
    private int recordCount;

    @Column(name = "issue_count", nullable = false)
    private int issueCount;

    @Column(name = "issues_truncated", nullable = false)
    private boolean issuesTruncated;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<ValidationIssue> issues;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;

    @Column(name = "is_current", nullable = false)
    private boolean current;

    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] content;

    protected ImportFile() {
    }

    public ImportFile(
            UUID runId,
            FeedType feedType,
            String fileName,
            String contentSha256,
            boolean valid,
            int recordCount,
            int issueCount,
            boolean issuesTruncated,
            List<ValidationIssue> issues,
            Instant uploadedAt,
            byte[] content) {
        this.runId = runId;
        this.feedType = feedType;
        this.fileName = fileName;
        this.contentSha256 = contentSha256;
        this.valid = valid;
        this.recordCount = recordCount;
        this.issueCount = issueCount;
        this.issuesTruncated = issuesTruncated;
        this.issues = issues;
        this.uploadedAt = uploadedAt;
        this.current = true;
        this.content = content;
    }

    public ImportFileResponse toResponse() {
        return new ImportFileResponse(
                id,
                runId,
                feedType,
                fileName,
                contentSha256,
                valid,
                recordCount,
                issueCount,
                issuesTruncated,
                issues,
                uploadedAt);
    }

    public UUID getId() {
        return id;
    }

    public UUID getRunId() {
        return runId;
    }

    public FeedType getFeedType() {
        return feedType;
    }

    public boolean isValid() {
        return valid;
    }

    public boolean isCurrent() {
        return current;
    }

    public void setCurrent(boolean current) {
        this.current = current;
    }
}
