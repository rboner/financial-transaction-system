package com.rboner.finance.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    @EntityGraph(attributePaths = "account")
    List<LedgerEntry> findByTransactionIdOrderByIdAsc(UUID transactionId);

    Optional<LedgerEntry> findFirstByAccountIdAndCreatedAtLessThanEqualOrderByCreatedAtDescIdDesc(Long accountId,
                                                                                                  Instant at);

    @Query("""
            select coalesce(sum(e.amount), 0) from LedgerEntry e
            where e.account.id = :accountId and e.createdAt <= :at
            """)
    BigDecimal sumAmountUntil(@Param("accountId") Long accountId, @Param("at") Instant at);
}
