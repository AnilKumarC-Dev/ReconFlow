package io.reconflow.audit;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditLogWriter {

    private final AuditLogRepository repository;

    public AuditLogWriter(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(
            String action,
            String entityType,
            String entityId,
            UUID runId,
            Map<String, Object> details) {
        repository.save(new AuditLogEntry(
                UUID.randomUUID(),
                Instant.now(),
                "demo-operator",
                action,
                entityType,
                entityId,
                runId == null ? null : runId.toString(),
                null,
                Map.copyOf(details)));
    }
}
