package io.reconflow.importer.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NormalizedTradeRepository extends JpaRepository<NormalizedTrade, UUID> {

    Page<NormalizedTrade> findAllByFileIdOrderByRowNumber(UUID fileId, Pageable pageable);
}
