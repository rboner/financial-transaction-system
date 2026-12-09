package com.rboner.finance.reconciliation;

import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.transaction.TransactionStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReconciliationReport(Instant checkedAt, boolean consistent, List<BalanceMismatch> balanceMismatches,
                                   List<UnbalancedTransaction> unbalancedTransactions,
                                   List<UnexpectedPosting> unexpectedPostings,
                                   List<CurrencyPosition> currencyPositions, long stalePendingTransactions) {

    /**
     * The stored balance of a customer account differs from the sum of its ledger entries.
     */
    public record BalanceMismatch(Long accountId, String accountNumber, BigDecimal storedBalance,
                                  BigDecimal ledgerBalance) {
    }

    /**
     * A successful transaction without exactly two entries that net to zero.
     */
    public record UnbalancedTransaction(UUID transactionId, String referenceNo, long entryCount,
                                        BigDecimal entrySum) {
    }

    /**
     * A transaction that is not SUCCESS but still has ledger entries.
     */
    public record UnexpectedPosting(UUID transactionId, String referenceNo, TransactionStatus status) {
    }

    /**
     * Customer money held per currency. The system cash account mirrors it, so their sum must be zero.
     */
    public record CurrencyPosition(CurrencyCode currency, BigDecimal customerBalances, BigDecimal cashAccountBalance,
                                   BigDecimal ledgerSum) {

        public boolean balanced() {
            return ledgerSum.signum() == 0;
        }
    }
}
