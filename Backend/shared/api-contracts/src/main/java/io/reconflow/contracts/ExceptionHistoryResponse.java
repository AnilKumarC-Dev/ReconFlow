package io.reconflow.contracts;

import java.time.Instant;
import java.util.UUID;

public record ExceptionHistoryResponse(
        UUID id,
        UUID exceptionId,
        UUID runId,
        ExceptionEventType eventType,
        String actor,
        Instant occurredAt,
        ExceptionStatus previousStatus,
        ExceptionStatus newStatus,
        String note,
        String reason) {
}
