package com.rboner.finance.transaction;

import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.config.AppProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Closes transactions left PENDING by a crash between registration and posting. Posting sets SUCCESS in the same
 * database transaction that moves the money, so a row that is still PENDING after the timeout never moved any
 * money and can safely be marked FAILED.
 */
@Component
class PendingTransactionSweeper {

    private static final Logger log = LoggerFactory.getLogger(PendingTransactionSweeper.class);
    private static final int BATCH_SIZE = 100;

    private final TransactionRepository transactions;
    private final AppProperties properties;
    private final MovementMetrics metrics;
    private final Clock clock;

    PendingTransactionSweeper(TransactionRepository transactions, AppProperties properties, MovementMetrics metrics,
                              Clock clock) {
        this.transactions = transactions;
        this.properties = properties;
        this.metrics = metrics;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.transactions.pending-sweep-interval}")
    @Transactional
    public void failStalePendingTransactions() {
        Instant now = clock.instant();
        List<FinancialTransaction> stale =
                transactions.lockStalePending(now.minus(properties.transactions().pendingTimeout()), BATCH_SIZE);
        for (FinancialTransaction tx : stale) {
            tx.markFailed(ErrorCode.PROCESSING_TIMEOUT, "Transaction did not complete in time", now);
            metrics.failed(tx.getType(), ErrorCode.PROCESSING_TIMEOUT);
            log.warn("Transaction {} was still PENDING after {} and was marked FAILED", tx.getReferenceNo(),
                    properties.transactions().pendingTimeout());
        }
    }
}
