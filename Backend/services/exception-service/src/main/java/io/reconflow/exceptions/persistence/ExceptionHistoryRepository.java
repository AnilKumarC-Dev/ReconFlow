package io.reconflow.exceptions.persistence;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import io.reconflow.exceptions.domain.ExceptionHistoryEntry;

public interface ExceptionHistoryRepository extends JpaRepository<ExceptionHistoryEntry, UUID> {

    Page<ExceptionHistoryEntry> findAllByExceptionIdOrderByOccurredAtAscIdAsc(UUID exceptionId, Pageable pageable);
}
