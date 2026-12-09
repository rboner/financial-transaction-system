package com.rboner.finance.report;

import com.rboner.finance.account.Account;
import com.rboner.finance.account.AccountAccess;
import com.rboner.finance.account.AccountRepository;
import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.web.PageRequests;
import com.rboner.finance.config.AppProperties;
import com.rboner.finance.report.ReportDtos.AccountStatement;
import com.rboner.finance.report.ReportDtos.Period;
import com.rboner.finance.report.ReportDtos.PeriodicReport;
import com.rboner.finance.report.ReportDtos.StatusStatistics;
import com.rboner.finance.report.ReportDtos.SummaryReport;
import com.rboner.finance.report.ReportDtos.TypeStatistics;
import com.rboner.finance.security.AccessPolicy;
import com.rboner.finance.security.CurrentUser;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class ReportService {

    private static final long MAX_RANGE_DAYS = 731;

    private final ReportRepository reports;
    private final AccountRepository accounts;
    private final AccountAccess accountAccess;
    private final AccessPolicy accessPolicy;
    private final ZoneId zone;

    ReportService(ReportRepository reports, AccountRepository accounts, AccountAccess accountAccess,
                         AccessPolicy accessPolicy, AppProperties properties) {
        this.reports = reports;
        this.accounts = accounts;
        this.accountAccess = accountAccess;
        this.accessPolicy = accessPolicy;
        this.zone = properties.reporting().timeZone();
    }

    public SummaryReport summary(CurrentUser user, Long accountId, LocalDate from, LocalDate to) {
        ReportScope scope = authorizedScope(user, accountId);
        validateRange(from, to);
        return new SummaryReport(accountId, from, to, reports.totals(scope, start(from), endExclusive(to)));
    }

    public PeriodicReport periodic(CurrentUser user, Long accountId, Period period, LocalDate from, LocalDate to) {
        ReportScope scope = authorizedScope(user, accountId);
        validateRange(from, to);
        return new PeriodicReport(accountId, period, from, to,
                reports.periodic(scope, period, zone, start(from), endExclusive(to)));
    }

    public AccountStatement statement(CurrentUser user, Long accountId, LocalDate from, LocalDate to, int page,
                                      int size) {
        Account account = readableAccount(user, accountId);
        if (account.isSystem()) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "Statements are available for customer accounts");
        }
        validateRange(from, to);
        if (page < 0 || size < 1 || size > PageRequests.MAX_PAGE_SIZE) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED,
                    "page must be zero or positive and size between 1 and " + PageRequests.MAX_PAGE_SIZE);
        }
        Instant start = start(from);
        Instant end = endExclusive(to);
        BigDecimal opening = reports.balanceBefore(accountId, start).orElse(BigDecimal.ZERO.setScale(2));
        BigDecimal closing = reports.balanceBefore(accountId, end).orElse(BigDecimal.ZERO.setScale(2));
        ReportRepository.LedgerTotals totals = reports.ledgerTotals(accountId, start, end);
        return new AccountStatement(accountId, account.getAccountNumber(), account.getCurrency(), from, to, opening,
                totals.credits(), totals.debits(), closing, totals.entryCount(),
                reports.failedAttempts(new ReportScope.SingleAccount(accountId), start, end), page, size,
                reports.statementLines(accountId, start, end, size, (long) page * size));
    }

    public StatusStatistics statusStatistics(CurrentUser user, Long accountId, LocalDate from, LocalDate to) {
        ReportScope scope = authorizedScope(user, accountId);
        validateRange(from, to);
        Instant start = start(from);
        Instant end = endExclusive(to);
        List<TypeStatistics> byType = reports.statusByType(scope, start, end);
        long total = byType.stream().mapToLong(TypeStatistics::total).sum();
        long success = byType.stream().mapToLong(TypeStatistics::success).sum();
        long failed = byType.stream().mapToLong(TypeStatistics::failed).sum();
        long pending = byType.stream().mapToLong(TypeStatistics::pending).sum();
        return new StatusStatistics(accountId, from, to, total, success, failed, pending,
                ReportRepository.rate(success, total), byType, reports.failureReasons(scope, start, end));
    }

    /**
     * Customers can only report on their own accounts; institution-wide reports are for admins.
     */
    private ReportScope authorizedScope(CurrentUser user, Long accountId) {
        if (accountId == null) {
            accessPolicy.requireAdmin(user);
            return new ReportScope.Institution();
        }
        readableAccount(user, accountId);
        return new ReportScope.SingleAccount(accountId);
    }

    private Account readableAccount(CurrentUser user, Long accountId) {
        Account account = accounts.findById(accountId)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.ACCOUNT_NOT_FOUND, accountId));
        accountAccess.requireReadable(user, account);
        return account;
    }

    private static void validateRange(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "from must not be after to");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "date range must not exceed " + MAX_RANGE_DAYS + " days");
        }
    }

    private Instant start(LocalDate date) {
        return date.atStartOfDay(zone).toInstant();
    }

    private Instant endExclusive(LocalDate date) {
        return date.plusDays(1).atStartOfDay(zone).toInstant();
    }
}
