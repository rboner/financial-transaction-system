package com.rboner.finance.transaction;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface TransactionRepository extends JpaRepository<FinancialTransaction, UUID>,
        JpaSpecificationExecutor<FinancialTransaction> {

    Optional<FinancialTransaction> findByInitiatedByAndIdempotencyKey(Long initiatedBy, String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from FinancialTransaction t where t.id = :id")
    Optional<FinancialTransaction> findByIdForUpdate(@Param("id") UUID id);

    @Query(value = "select nextval('transaction_reference_seq')", nativeQuery = true)
    long nextReferenceSequence();

    /**
     * Stale PENDING rows that no other worker holds. SKIP LOCKED lets a poster that is still running keep its row.
     */
    @Query(value = """
            select * from transactions
            where status = 'PENDING' and created_at < :cutoff
            order by created_at
            limit :batchSize
            for update skip locked
            """, nativeQuery = true)
    List<FinancialTransaction> lockStalePending(@Param("cutoff") Instant cutoff, @Param("batchSize") int batchSize);
}
