package io.reconflow.run.persistence;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.reconflow.run.domain.ReconciliationRun;
import io.reconflow.run.domain.RunStatus;

public interface RunRepository extends JpaRepository<ReconciliationRun, UUID> {

    Page<ReconciliationRun> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ReconciliationRun run
            set run.internalFileId = :fileId, run.updatedAt = :now
            where run.id = :runId and run.status = :expectedStatus
            """)
    int attachInternalFile(
            @Param("runId") UUID runId,
            @Param("fileId") UUID fileId,
            @Param("expectedStatus") RunStatus expectedStatus,
            @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ReconciliationRun run
            set run.externalFileId = :fileId, run.updatedAt = :now
            where run.id = :runId and run.status = :expectedStatus
            """)
    int attachExternalFile(
            @Param("runId") UUID runId,
            @Param("fileId") UUID fileId,
            @Param("expectedStatus") RunStatus expectedStatus,
            @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ReconciliationRun run
            set run.status = :nextStatus, run.startedAt = :startedAt, run.updatedAt = :startedAt
            where run.id = :runId and run.status = :expectedStatus
            """)
    int startIfPending(
            @Param("runId") UUID runId,
            @Param("expectedStatus") RunStatus expectedStatus,
            @Param("nextStatus") RunStatus nextStatus,
            @Param("startedAt") Instant startedAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ReconciliationRun run
            set run.status = :nextStatus,
                run.recordCount = :recordCount,
                run.matchedCount = :matchedCount,
                run.exceptionCount = :exceptionCount,
                run.completedAt = :completedAt,
                run.updatedAt = :completedAt,
                run.failureReason = null
            where run.id = :runId and run.status = :expectedStatus
            """)
    int completeIfRunning(
            @Param("runId") UUID runId,
            @Param("expectedStatus") RunStatus expectedStatus,
            @Param("nextStatus") RunStatus nextStatus,
            @Param("recordCount") long recordCount,
            @Param("matchedCount") long matchedCount,
            @Param("exceptionCount") long exceptionCount,
            @Param("completedAt") Instant completedAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ReconciliationRun run
            set run.status = :nextStatus,
                run.failureReason = :failureReason,
                run.completedAt = :completedAt,
                run.updatedAt = :completedAt
            where run.id = :runId and run.status = :expectedStatus
            """)
    int failIfRunning(
            @Param("runId") UUID runId,
            @Param("expectedStatus") RunStatus expectedStatus,
            @Param("nextStatus") RunStatus nextStatus,
            @Param("failureReason") String failureReason,
            @Param("completedAt") Instant completedAt);
}
