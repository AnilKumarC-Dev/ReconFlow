package io.reconflow.contracts;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ImportFileResponse(
        UUID id,
        UUID runId,
        FeedType feedType,
        String fileName,
        String contentSha256,
        boolean valid,
        int recordCount,
        int issueCount,
        boolean issuesTruncated,
        List<ValidationIssue> issues,
        Instant uploadedAt) {
}
