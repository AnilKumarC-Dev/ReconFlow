package io.reconflow.reporting.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import io.reconflow.reporting.domain.ReportExport;

public interface ReportExportRepository extends JpaRepository<ReportExport, UUID> {
}
