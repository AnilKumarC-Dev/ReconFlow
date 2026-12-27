package io.reconflow.exceptions.persistence;

import java.util.UUID;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import io.reconflow.contracts.ExceptionStatus;
import io.reconflow.exceptions.domain.ReconciliationException;

public interface ReconciliationExceptionRepository extends JpaRepository<ReconciliationException, UUID> {

    long countByStatus(ExceptionStatus status);

    @Query(
            value = """
                    SELECT reason_code AS "reasonCode", COUNT(*) AS "exceptionCount"
                    FROM reconciliation_exception exception_record
                    CROSS JOIN LATERAL unnest(exception_record.reason_codes) AS reasons(reason_code)
                    GROUP BY reasons.reason_code
                    ORDER BY COUNT(*) DESC, reasons.reason_code
                    """,
            nativeQuery = true)
    List<ReasonCountProjection> countByReasonCode();

    Page<ReconciliationException> findAllByRunIdOrderByTradeIdAsc(UUID runId, Pageable pageable);

    Page<ReconciliationException> findAllByRunIdAndStatusOrderByTradeIdAsc(
            UUID runId,
            ExceptionStatus status,
            Pageable pageable);

    interface ReasonCountProjection {

        String getReasonCode();

        long getExceptionCount();
    }
}
