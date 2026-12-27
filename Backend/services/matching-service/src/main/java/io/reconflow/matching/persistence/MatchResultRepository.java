package io.reconflow.matching.persistence;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import io.reconflow.contracts.MatchStatus;

public interface MatchResultRepository extends JpaRepository<MatchResult, UUID> {

    Page<MatchResult> findAllByRunIdOrderByTradeIdAsc(UUID runId, Pageable pageable);

    Page<MatchResult> findAllByRunIdAndStatusOrderByTradeIdAsc(
            UUID runId,
            MatchStatus status,
            Pageable pageable);
}
