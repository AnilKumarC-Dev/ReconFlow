package io.reconflow.run.application;

import java.time.Instant;
import java.util.UUID;

import io.reconflow.run.domain.ReconciliationRun;
import io.reconflow.run.domain.RunStatus;

public record RunResponse(
        UUID id,
        RunStatus status,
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

    public static RunResponse from(ReconciliationRun run) {
        return new RunResponse(
                run.getId(),
                run.getStatus(),
                run.getCreatedAt(),
                run.getUpdatedAt(),
                run.getStartedAt(),
                run.getCompletedAt(),
                run.getRuleVersion(),
                run.getInternalFileId(),
                run.getExternalFileId(),
                run.getRecordCount(),
                run.getMatchedCount(),
                run.getExceptionCount(),
                run.getFailureReason());
    }
}
