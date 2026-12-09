package com.rboner.finance.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.report.ReportDtos.AccountStatement;
import com.rboner.finance.report.ReportDtos.Period;
import com.rboner.finance.report.ReportDtos.PeriodBucket;
import com.rboner.finance.report.ReportDtos.StatusStatistics;
import com.rboner.finance.report.ReportDtos.SummaryReport;
import com.rboner.finance.report.ReportDtos.Totals;
import com.rboner.finance.support.IntegrationTest;
import com.rboner.finance.support.TestData;
import com.rboner.finance.support.TestData.CustomerWithLogin;
import com.rboner.finance.transaction.MoneyMovementService;
import com.rboner.finance.transaction.TransactionDtos.DepositRequest;
import com.rboner.finance.transaction.TransactionDtos.TransferRequest;
import com.rboner.finance.transaction.TransactionDtos.WithdrawalRequest;
import com.rboner.finance.transaction.TransactionType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * Builds one month of history for a fresh account: a deposit, a late evening withdrawal, a transfer just after
 * midnight Istanbul time (still the previous day in UTC) and a failed withdrawal two weeks later. The dates are in
 * 2019 because Istanbul has been on a fixed UTC+3 only since 2016; earlier winters used UTC+2.
 */
class ReportIntegrationTest extends IntegrationTest {

    private static final LocalDate MARCH_1 = LocalDate.parse("2019-03-01");
    private static final LocalDate MARCH_31 = LocalDate.parse("2019-03-31");

    @Autowired
    MoneyMovementService money;

    @Autowired
    ReportService reports;

    @MockitoSpyBean
    ReportRepository reportRepository;

    private CustomerWithLogin owner;
    private AccountResponse account;

    @BeforeEach
    void buildHistory() {
        owner = data.customer();
        CustomerWithLogin friend = data.customer();
        account = data.account(owner, CurrencyCode.TRY);
        AccountResponse friendAccount = data.account(friend, CurrencyCode.TRY);

        clock.set("2019-03-04T10:00:00+03:00");
        money.deposit(owner.user(), TestData.key(), new DepositRequest(account.id(), amount("1000.00"), null));
        clock.set("2019-03-05T23:30:00+03:00");
        money.withdraw(owner.user(), TestData.key(), new WithdrawalRequest(account.id(), amount("200.00"), null));
        clock.set("2019-03-06T00:30:00+03:00");
        money.transfer(owner.user(), TestData.key(),
                new TransferRequest(account.id(), friendAccount.accountNumber(), amount("300.00"), null));
        clock.set("2019-03-19T12:00:00+03:00");
        assertThatThrownBy(() -> money.withdraw(owner.user(), TestData.key(),
                new WithdrawalRequest(account.id(), amount("5000.00"), null)))
                .isInstanceOf(ApiException.class);
        clock.reset();
    }

    @Test
    void dailyBucketsFollowIstanbulCalendarDays() {
        var report = reports.periodic(owner.user(), account.id(), Period.DAILY, MARCH_1, MARCH_31);

        assertThat(report.buckets())
                .extracting(PeriodBucket::periodStart, bucket -> plain(bucket.totals().totalInflow()),
                        bucket -> plain(bucket.totals().totalOutflow()), bucket -> bucket.totals().failedCount())
                .containsExactly(
                        tuple(LocalDate.parse("2019-03-04"), "1000", "0", 0L),
                        tuple(LocalDate.parse("2019-03-05"), "0", "200", 0L),
                        tuple(LocalDate.parse("2019-03-06"), "0", "300", 0L),
                        tuple(LocalDate.parse("2019-03-19"), "0", "0", 1L));
    }

    @Test
    void weeklyBucketsStartOnMondayAndMonthlyBucketsCoverTheMonth() {
        var weekly = reports.periodic(owner.user(), account.id(), Period.WEEKLY, MARCH_1, MARCH_31);
        var monthly = reports.periodic(owner.user(), account.id(), Period.MONTHLY, MARCH_1, MARCH_31);

        assertThat(weekly.buckets()).extracting(PeriodBucket::periodStart, bucket -> bucket.totals().transactionCount())
                .containsExactly(tuple(LocalDate.parse("2019-03-04"), 3L), tuple(LocalDate.parse("2019-03-18"), 1L));
        Totals march = monthly.buckets().getFirst().totals();
        assertThat(monthly.buckets()).hasSize(1);
        assertThat(march.totalInflow()).isEqualByComparingTo("1000.00");
        assertThat(march.totalOutflow()).isEqualByComparingTo("500.00");
        assertThat(march.net()).isEqualByComparingTo("500.00");
        assertThat(march.successCount()).isEqualTo(3);
        assertThat(march.failedCount()).isEqualTo(1);
    }

    @Test
    void summaryTotalsMoneyInAndOut() {
        SummaryReport summary = reports.summary(owner.user(), account.id(), MARCH_1, MARCH_31);

        Totals totals = summary.totals().getFirst();
        assertThat(totals.currency()).isEqualTo(CurrencyCode.TRY);
        assertThat(totals.totalInflow()).isEqualByComparingTo("1000.00");
        assertThat(totals.totalOutflow()).isEqualByComparingTo("500.00");
        assertThat(totals.transferVolume()).isEqualByComparingTo("300.00");
        assertThat(totals.transactionCount()).isEqualTo(4);
    }

    @Test
    void statementOpeningBalancePlusMovementsEqualsClosingBalance() {
        AccountStatement statement = reports.statement(owner.user(), account.id(),
                LocalDate.parse("2019-03-05"), MARCH_31, 0, 50);

        assertThat(statement.openingBalance()).isEqualByComparingTo("1000.00");
        assertThat(statement.totalCredits()).isEqualTo(new BigDecimal("0.00"));
        assertThat(statement.totalDebits()).isEqualByComparingTo("500.00");
        assertThat(statement.closingBalance()).isEqualByComparingTo("500.00");
        assertThat(statement.openingBalance().add(statement.totalCredits()).subtract(statement.totalDebits()))
                .isEqualByComparingTo(statement.closingBalance());
        assertThat(statement.failedAttempts()).isEqualTo(1);
        assertThat(statement.lines()).extracting(line -> line.type())
                .containsExactly(TransactionType.WITHDRAWAL, TransactionType.TRANSFER);
    }

    @Test
    void statementReadsOneSnapshotWhenADepositCommitsBetweenItsQueries() {
        clock.set("2019-03-20T12:00:00+03:00");
        doAnswer(invocation -> {
            CompletableFuture.runAsync(() -> money.deposit(owner.user(), TestData.key(),
                    new DepositRequest(account.id(), amount("50.00"), null))).get(10, TimeUnit.SECONDS);
            return invocation.callRealMethod();
        }).when(reportRepository).ledgerTotals(any(), any(), any());

        AccountStatement statement = reports.statement(owner.user(), account.id(), MARCH_1, MARCH_31, 0, 50);

        assertThat(statement.openingBalance().add(statement.totalCredits()).subtract(statement.totalDebits()))
                .isEqualByComparingTo(statement.closingBalance());
    }

    @Test
    void statusStatisticsCountSuccessesFailuresAndReasons() {
        StatusStatistics stats = reports.statusStatistics(owner.user(), account.id(), MARCH_1, MARCH_31);

        assertThat(stats.total()).isEqualTo(4);
        assertThat(stats.success()).isEqualTo(3);
        assertThat(stats.failed()).isEqualTo(1);
        assertThat(stats.successRate()).isEqualByComparingTo("0.75");
        assertThat(stats.failureReasons()).singleElement()
                .satisfies(reason -> assertThat(reason.code()).isEqualTo(ErrorCode.INSUFFICIENT_FUNDS));
    }

    @Test
    void statementCountsFailedAttemptsOnBothSidesLikeStatusStatistics() {
        CustomerWithLogin recipient = data.customer();
        CustomerWithLogin sender = data.customer();
        AccountResponse recipientAccount = data.account(recipient, CurrencyCode.TRY);
        AccountResponse emptyAccount = data.account(sender, CurrencyCode.TRY);
        LocalDate day = LocalDate.parse("2019-04-10");
        clock.set("2019-04-10T12:00:00+03:00");
        assertThatThrownBy(() -> money.deposit(recipient.user(), TestData.key(),
                new DepositRequest(recipientAccount.id(), amount("1000000.01"), null)))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> money.transfer(sender.user(), TestData.key(),
                new TransferRequest(emptyAccount.id(), recipientAccount.accountNumber(), amount("10.00"), null)))
                .isInstanceOf(ApiException.class);
        clock.reset();

        AccountStatement statement = reports.statement(recipient.user(), recipientAccount.id(), day, day, 0, 50);
        StatusStatistics stats = reports.statusStatistics(recipient.user(), recipientAccount.id(), day, day);

        assertThat(statement.failedAttempts()).isEqualTo(2);
        assertThat(statement.failedAttempts()).isEqualTo(stats.failed());
    }

    @Test
    void customersCannotReportOnOtherAccountsOrOnTheWholeInstitution() {
        CustomerWithLogin stranger = data.customer();

        assertForbidden(() -> reports.summary(stranger.user(), account.id(), MARCH_1, MARCH_31));
        assertForbidden(() -> reports.summary(stranger.user(), null, MARCH_1, MARCH_31));
        assertForbidden(() -> reports.periodic(stranger.user(), account.id(), Period.MONTHLY, MARCH_1, MARCH_31));
        assertForbidden(() -> reports.periodic(stranger.user(), null, Period.MONTHLY, MARCH_1, MARCH_31));
        assertForbidden(() -> reports.statusStatistics(stranger.user(), account.id(), MARCH_1, MARCH_31));
        assertForbidden(() -> reports.statusStatistics(stranger.user(), null, MARCH_1, MARCH_31));
        assertForbidden(() -> reports.statement(stranger.user(), account.id(), MARCH_1, MARCH_31, 0, 50));
    }

    @Test
    void reversedOrTooLongRangesAndCashAccountStatementsAreRejected() {
        Long cash = jdbc.sql("select id from accounts where type = 'SYSTEM' and currency = 'TRY'")
                .query(Long.class).single();

        assertRejected(ErrorCode.VALIDATION_FAILED,
                () -> reports.summary(owner.user(), account.id(), MARCH_31, MARCH_1));
        assertThatCode(() -> reports.summary(owner.user(), account.id(), MARCH_1, MARCH_1.plusDays(731)))
                .doesNotThrowAnyException();
        assertRejected(ErrorCode.VALIDATION_FAILED,
                () -> reports.summary(owner.user(), account.id(), MARCH_1, MARCH_1.plusDays(732)));
        assertRejected(ErrorCode.VALIDATION_FAILED,
                () -> reports.statement(data.admin(), cash, MARCH_1, MARCH_31, 0, 50));
    }

    @Test
    void institutionWideSummaryIsSplitByCurrency() {
        CustomerWithLogin customer = data.customer();
        AccountResponse lira = data.account(customer, CurrencyCode.TRY);
        AccountResponse euro = data.account(customer, CurrencyCode.EUR);
        clock.set("1999-07-14T12:00:00+03:00");
        money.deposit(customer.user(), TestData.key(), new DepositRequest(lira.id(), amount("70.00"), null));
        money.deposit(customer.user(), TestData.key(), new DepositRequest(euro.id(), amount("30.00"), null));
        clock.reset();

        SummaryReport summary = reports.summary(data.admin(), null, LocalDate.parse("1999-07-14"),
                LocalDate.parse("1999-07-14"));

        assertThat(summary.totals()).extracting(Totals::currency, totals -> plain(totals.totalInflow()))
                .containsExactly(tuple(CurrencyCode.EUR, "30"), tuple(CurrencyCode.TRY, "70"));
    }

    private static void assertForbidden(ThrowingCallable report) {
        assertRejected(ErrorCode.FORBIDDEN, report);
    }

    private static void assertRejected(ErrorCode code, ThrowingCallable report) {
        assertThatThrownBy(report)
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.code()).isEqualTo(code));
    }

    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private static BigDecimal amount(String value) {
        return new BigDecimal(value);
    }
}
