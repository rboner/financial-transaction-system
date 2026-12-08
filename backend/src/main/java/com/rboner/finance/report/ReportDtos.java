package com.rboner.finance.report;

import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.transaction.EntryDirection;
import com.rboner.finance.transaction.TransactionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ReportDtos {

    private ReportDtos() {
    }

    public enum Period {
        DAILY("day"),
        WEEKLY("week"),
        MONTHLY("month");

        private final String sqlUnit;

        Period(String sqlUnit) {
            this.sqlUnit = sqlUnit;
        }

        String sqlUnit() {
            return sqlUnit;
        }
    }

    public record Totals(CurrencyCode currency, BigDecimal totalInflow, BigDecimal totalOutflow, BigDecimal net,
                         BigDecimal transferVolume, long transactionCount, long successCount, long failedCount,
                         long pendingCount) {
    }

    public record SummaryReport(Long accountId, LocalDate from, LocalDate to, List<Totals> totals) {
    }

    public record PeriodBucket(LocalDate periodStart, Totals totals) {
    }

    public record PeriodicReport(Long accountId, Period period, LocalDate from, LocalDate to,
                                 List<PeriodBucket> buckets) {
    }

    public record StatementLine(Instant createdAt, String referenceNo, TransactionType type,
                                EntryDirection direction, BigDecimal amount, BigDecimal balanceAfter,
                                String counterpartyAccountNumber, String description) {
    }

    public record AccountStatement(Long accountId, String accountNumber, CurrencyCode currency, LocalDate from,
                                   LocalDate to, BigDecimal openingBalance, BigDecimal totalCredits,
                                   BigDecimal totalDebits, BigDecimal closingBalance, long entryCount,
                                   long failedAttempts, int page, int size, List<StatementLine> lines) {
    }

    public record TypeStatistics(TransactionType type, long total, long success, long failed, long pending,
                                 BigDecimal successRate) {
    }

    public record FailureReason(ErrorCode code, long count) {
    }

    public record StatusStatistics(Long accountId, LocalDate from, LocalDate to, long total, long success,
                                   long failed, long pending, BigDecimal successRate, List<TypeStatistics> byType,
                                   List<FailureReason> failureReasons) {
    }
}
