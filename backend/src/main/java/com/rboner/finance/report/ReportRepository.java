package com.rboner.finance.report;

import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.report.ReportDtos.FailureReason;
import com.rboner.finance.report.ReportDtos.Period;
import com.rboner.finance.report.ReportDtos.PeriodBucket;
import com.rboner.finance.report.ReportDtos.StatementLine;
import com.rboner.finance.report.ReportDtos.Totals;
import com.rboner.finance.report.ReportDtos.TypeStatistics;
import com.rboner.finance.transaction.EntryDirection;
import com.rboner.finance.transaction.TransactionType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Reporting reads run as single aggregate SQL statements: the database groups and sums, and only the result rows
 * travel to the application. Every query is bounded by a created_at range that matches the
 * (account, created_at) and created_at indexes.
 */
@Repository
class ReportRepository {

    private static final String TOTAL_COLUMNS = """
            t.currency,
            coalesce(sum(t.amount) filter (where t.status = 'SUCCESS' and %1$s), 0) as total_inflow,
            coalesce(sum(t.amount) filter (where t.status = 'SUCCESS' and %2$s), 0) as total_outflow,
            coalesce(sum(t.amount) filter (where t.status = 'SUCCESS' and t.type = 'TRANSFER'), 0) as transfer_volume,
            count(*) as transaction_count,
            count(*) filter (where t.status = 'SUCCESS') as success_count,
            count(*) filter (where t.status = 'FAILED') as failed_count,
            count(*) filter (where t.status = 'PENDING') as pending_count
            """;

    private final JdbcClient jdbc;

    ReportRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Totals> totals(ReportScope scope, Instant from, Instant to) {
        String sql = "select " + TOTAL_COLUMNS.formatted(scope.inflow(), scope.outflow()) + """
                from transactions t
                where %s and t.created_at >= :from and t.created_at < :to
                group by t.currency
                order by t.currency
                """.formatted(scope.filter());
        return scope.bind(jdbc.sql(sql).param("from", Timestamp.from(from)).param("to", Timestamp.from(to)))
                .query((rs, row) -> totals(rs))
                .list();
    }

    List<PeriodBucket> periodic(ReportScope scope, Period period, ZoneId zone, Instant from, Instant to) {
        String sql = "select date_trunc(:unit, t.created_at at time zone :zone)::date as period_start, "
                + TOTAL_COLUMNS.formatted(scope.inflow(), scope.outflow()) + """
                from transactions t
                where %s and t.created_at >= :from and t.created_at < :to
                group by period_start, t.currency
                order by period_start, t.currency
                """.formatted(scope.filter());
        return scope.bind(jdbc.sql(sql)
                        .param("unit", period.sqlUnit())
                        .param("zone", zone.getId())
                        .param("from", Timestamp.from(from))
                        .param("to", Timestamp.from(to)))
                .query((rs, row) -> new PeriodBucket(rs.getDate("period_start").toLocalDate(), totals(rs)))
                .list();
    }

    Optional<BigDecimal> balanceBefore(Long accountId, Instant moment) {
        return jdbc.sql("""
                        select balance_after from ledger_entries
                        where account_id = :accountId and created_at < :moment
                        order by created_at desc, id desc
                        limit 1
                        """)
                .param("accountId", accountId)
                .param("moment", Timestamp.from(moment))
                .query(BigDecimal.class)
                .optional();
    }

    LedgerTotals ledgerTotals(Long accountId, Instant from, Instant to) {
        return jdbc.sql("""
                        select coalesce(sum(amount) filter (where amount > 0), 0) as credits,
                               coalesce(-sum(amount) filter (where amount < 0), 0) as debits,
                               count(*) as entry_count
                        from ledger_entries
                        where account_id = :accountId and created_at >= :from and created_at < :to
                        """)
                .param("accountId", accountId)
                .param("from", Timestamp.from(from))
                .param("to", Timestamp.from(to))
                .query((rs, row) -> new LedgerTotals(rs.getBigDecimal("credits"), rs.getBigDecimal("debits"),
                        rs.getLong("entry_count")))
                .single();
    }

    long failedAttempts(Long accountId, Instant from, Instant to) {
        return jdbc.sql("""
                        select count(*) from transactions t
                        where t.source_account_id = :accountId and t.status = 'FAILED'
                          and t.created_at >= :from and t.created_at < :to
                        """)
                .param("accountId", accountId)
                .param("from", Timestamp.from(from))
                .param("to", Timestamp.from(to))
                .query(Long.class)
                .single();
    }

    List<StatementLine> statementLines(Long accountId, Instant from, Instant to, int limit, long offset) {
        return jdbc.sql("""
                        select e.created_at, t.reference_no, t.type, e.direction, e.amount, e.balance_after,
                               t.description,
                               case when other.type = 'SYSTEM' then null else other.account_number end as counterparty
                        from ledger_entries e
                        join transactions t on t.id = e.transaction_id
                        join accounts other on other.id = case when e.direction = 'DEBIT'
                                                               then t.target_account_id
                                                               else t.source_account_id end
                        where e.account_id = :accountId and e.created_at >= :from and e.created_at < :to
                        order by e.created_at, e.id
                        limit :limit offset :offset
                        """)
                .param("accountId", accountId)
                .param("from", Timestamp.from(from))
                .param("to", Timestamp.from(to))
                .param("limit", limit)
                .param("offset", offset)
                .query((rs, row) -> new StatementLine(
                        rs.getTimestamp("created_at").toInstant(),
                        rs.getString("reference_no"),
                        TransactionType.valueOf(rs.getString("type")),
                        EntryDirection.valueOf(rs.getString("direction")),
                        rs.getBigDecimal("amount"),
                        rs.getBigDecimal("balance_after"),
                        rs.getString("counterparty"),
                        rs.getString("description")))
                .list();
    }

    List<TypeStatistics> statusByType(ReportScope scope, Instant from, Instant to) {
        String sql = """
                select t.type,
                       count(*) as total,
                       count(*) filter (where t.status = 'SUCCESS') as success,
                       count(*) filter (where t.status = 'FAILED') as failed,
                       count(*) filter (where t.status = 'PENDING') as pending
                from transactions t
                where %s and t.created_at >= :from and t.created_at < :to
                group by t.type
                order by t.type
                """.formatted(scope.filter());
        return scope.bind(jdbc.sql(sql).param("from", Timestamp.from(from)).param("to", Timestamp.from(to)))
                .query((rs, row) -> {
                    long total = rs.getLong("total");
                    long success = rs.getLong("success");
                    return new TypeStatistics(TransactionType.valueOf(rs.getString("type")), total, success,
                            rs.getLong("failed"), rs.getLong("pending"), rate(success, total));
                })
                .list();
    }

    List<FailureReason> failureReasons(ReportScope scope, Instant from, Instant to) {
        String sql = """
                select t.failure_code, count(*) as failures
                from transactions t
                where %s and t.status = 'FAILED' and t.created_at >= :from and t.created_at < :to
                group by t.failure_code
                order by failures desc, t.failure_code
                """.formatted(scope.filter());
        return scope.bind(jdbc.sql(sql).param("from", Timestamp.from(from)).param("to", Timestamp.from(to)))
                .query((rs, row) -> new FailureReason(ErrorCode.valueOf(rs.getString("failure_code")),
                        rs.getLong("failures")))
                .list();
    }

    static BigDecimal rate(long part, long total) {
        if (total == 0) {
            return BigDecimal.ZERO.setScale(4);
        }
        return BigDecimal.valueOf(part).divide(BigDecimal.valueOf(total), 4, RoundingMode.HALF_UP);
    }

    private static Totals totals(ResultSet rs) throws SQLException {
        BigDecimal inflow = rs.getBigDecimal("total_inflow");
        BigDecimal outflow = rs.getBigDecimal("total_outflow");
        return new Totals(CurrencyCode.valueOf(rs.getString("currency")), inflow, outflow, inflow.subtract(outflow),
                rs.getBigDecimal("transfer_volume"), rs.getLong("transaction_count"), rs.getLong("success_count"),
                rs.getLong("failed_count"), rs.getLong("pending_count"));
    }

    record LedgerTotals(BigDecimal credits, BigDecimal debits, long entryCount) {
    }
}
