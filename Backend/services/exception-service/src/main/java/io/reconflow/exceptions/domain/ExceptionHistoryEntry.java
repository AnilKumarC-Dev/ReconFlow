package io.reconflow.exceptions.domain;

import java.time.Instant;
import java.util.UUID;

import io.reconflow.contracts.ExceptionEventType;
import io.reconflow.contracts.ExceptionHistoryResponse;
import io.reconflow.contracts.ExceptionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "exception_history")
public class ExceptionHistoryEntry {

    @Id
    @Column(name = "event_id", nullable = false)
    private UUID id;

    @Column(name = "exception_id", nullable = false)
    private UUID exceptionId;

    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 24)
    private ExceptionEventType eventType;

    @Column(nullable = false, length = 120)
    private String actor;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", nullable = false, length = 16)
    private ExceptionStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 16)
    private ExceptionStatus newStatus;

    @Column(columnDefinition = "text")
    private String note;

    @Column(columnDefinition = "text")
    private String reason;

    protected ExceptionHistoryEntry() {
    }

    public ExceptionHistoryEntry(
            UUID exceptionId,
            UUID runId,
            ExceptionEventType eventType,
            ExceptionStatus previousStatus,
            ExceptionStatus newStatus,
            String note,
            String reason,
            Instant occurredAt) {
        this.id = UUID.randomUUID();
        this.exceptionId = exceptionId;
        this.runId = runId;
        this.eventType = eventType;
        this.actor = "demo-operator";
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.note = note;
        this.reason = reason;
        this.occurredAt = occurredAt;
    }

    public ExceptionHistoryResponse toResponse() {
        return new ExceptionHistoryResponse(
                id,
                exceptionId,
                runId,
                eventType,
                actor,
                occurredAt,
                previousStatus,
                newStatus,
                note,
                reason);
    }

    public UUID getId() {
        return id;
    }
}
