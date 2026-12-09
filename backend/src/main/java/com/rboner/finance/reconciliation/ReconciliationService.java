package com.rboner.finance.reconciliation;

import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.config.AppProperties;
import com.rboner.finance.reconciliation.ReconciliationReport.BalanceMismatch;
import com.rboner.finance.reconciliation.ReconciliationReport.CurrencyPosition;
import com.rboner.finance.reconciliation.ReconciliationReport.UnbalancedTransaction;
import com.rboner.finance.reconciliation.ReconciliationReport.UnexpectedPosting;
import com.rboner.finance.transaction.TransactionStatus;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Checks that the derived data still agrees with the ledger. The checks scan whole tables: the nightly job and the
 * admin endpoint run them, each query bounded by statement_timeout. At larger scale they belong on a read replica.
 */
@Service
class ReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationService.class);

    private final JdbcClient jdbc;
    private final AppProperties properties;
    private final Clock clock;

    ReconciliationService(JdbcClient jdbc, AppProperties properties, Clock clock) {
        this.jdbc = jdbc;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * REPEATABLE READ gives every query the same snapshot, so a transfer committing midway cannot show up in one
     * check and not in another.
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReconciliationReport run() {
        Instant now = clock.instant();
        List<BalanceMismatch> balanceMismatches = balanceMismatches();
        List<UnbalancedTransaction> unbalanced = unbalancedTransactions();
        List<UnexpectedPosting> unexpected = unexpectedPostings();
        List<CurrencyPosition> positions = currencyPositions();
        long stalePending = stalePending(now.minus(properties.transactions().pendingTimeout()));
        boolean consistent = balanceMismatches.isEmpty() && unbalanced.isEmpty() && unexpected.isEmpty()
                && positions.stream().allMatch(CurrencyPosition::balanced);
        return new ReconciliationReport(now, consistent, balanceMismatches, unbalanced, unexpected, positions,
                stalePending);
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "${app.reporting.time-zone}")
    public void nightlyCheck() {
        ReconciliationReport report = run();
        if (report.consistent()) {
            log.info("Nightly reconciliation passed");
        } else {
            log.error("Nightly reconciliation found inconsistencies: {}", report);
        }
    }

    private List<BalanceMismatch> balanceMismatches() {
        return jdbc.sql("""
                        select a.id, a.account_number, a.balance, coalesce(sum(e.amount), 0) as ledger_balance
                        from accounts a
                        left join ledger_entries e on e.account_id = a.id
                        where a.type = 'CUSTOMER'
                        group by a.id, a.account_number, a.balance
                        having a.balance <> coalesce(sum(e.amount), 0)
                        order by a.id
                        """)
                .query((rs, row) -> new BalanceMismatch(rs.getLong("id"), rs.getString("account_number"),
                        rs.getBigDecimal("balance"), rs.getBigDecimal("ledger_balance")))
                .list();
    }

    private List<UnbalancedTransaction> unbalancedTransactions() {
        return jdbc.sql("""
                        select t.id, t.reference_no, count(e.id) as entry_count,
                               coalesce(sum(e.amount), 0) as entry_sum
                        from transactions t
                        left join ledger_entries e on e.transaction_id = t.id
                        where t.status = 'SUCCESS'
                        group by t.id, t.reference_no
                        having count(e.id) <> 2 or coalesce(sum(e.amount), 0) <> 0
                        """)
                .query((rs, row) -> new UnbalancedTransaction(rs.getObject("id", UUID.class),
                        rs.getString("reference_no"), rs.getLong("entry_count"), rs.getBigDecimal("entry_sum")))
                .list();
    }

    private List<UnexpectedPosting> unexpectedPostings() {
        return jdbc.sql("""
                        select distinct t.id, t.reference_no, t.status
                        from transactions t
                        join ledger_entries e on e.transaction_id = t.id
                        where t.status <> 'SUCCESS'
                        """)
                .query((rs, row) -> new UnexpectedPosting(rs.getObject("id", UUID.class),
                        rs.getString("reference_no"), TransactionStatus.valueOf(rs.getString("status"))))
                .list();
    }

    private List<CurrencyPosition> currencyPositions() {
        return jdbc.sql("""
                        select a.currency,
                               coalesce(sum(e.amount) filter (where a.type = 'CUSTOMER'), 0) as customer_balances,
                               coalesce(sum(e.amount) filter (where a.type = 'SYSTEM'), 0) as cash_balance,
                               coalesce(sum(e.amount), 0) as ledger_sum
                        from accounts a
                        left join ledger_entries e on e.account_id = a.id
                        group by a.currency
                        order by a.currency
                        """)
                .query((rs, row) -> new CurrencyPosition(CurrencyCode.valueOf(rs.getString("currency")),
                        rs.getBigDecimal("customer_balances"), rs.getBigDecimal("cash_balance"),
                        rs.getBigDecimal("ledger_sum")))
                .list();
    }

    private long stalePending(Instant cutoff) {
        return jdbc.sql("select count(*) from transactions where status = 'PENDING' and created_at < :cutoff")
                .param("cutoff", Timestamp.from(cutoff))
                .query(Long.class)
                .single();
    }
}
