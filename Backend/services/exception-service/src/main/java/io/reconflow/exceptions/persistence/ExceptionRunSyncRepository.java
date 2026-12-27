package io.reconflow.exceptions.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import io.reconflow.exceptions.domain.ExceptionRunSync;

public interface ExceptionRunSyncRepository extends JpaRepository<ExceptionRunSync, UUID> {
}
