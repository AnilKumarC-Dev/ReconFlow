package io.reconflow.importer.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.reconflow.contracts.FeedType;

public interface ImportFileRepository extends JpaRepository<ImportFile, UUID> {

    List<ImportFile> findByRunIdAndCurrentTrueOrderByUploadedAtAsc(UUID runId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ImportFile file
            set file.current = false
            where file.runId = :runId and file.feedType = :feedType and file.current = true
            """)
    int retireCurrent(
            @Param("runId") UUID runId,
            @Param("feedType") FeedType feedType);
}
