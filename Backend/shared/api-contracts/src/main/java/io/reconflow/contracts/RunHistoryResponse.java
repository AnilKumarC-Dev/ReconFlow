package io.reconflow.contracts;

import java.time.Instant;
import java.util.UUID;

public record RunHistoryResponse(
        UUID id,
        String status,
        Instant createdAt,
        Instant updatedAt,
        Instant startedAt,
        Instant completedAt,
        String ruleVersion,
        UUID internalFileId,
        UUID externalFileId,
        long recordCount,
        long matchedCount,
        long exceptionCount,
        String failureReason) {
}
