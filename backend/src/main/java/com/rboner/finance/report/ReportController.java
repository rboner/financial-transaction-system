package com.rboner.finance.report;

import com.rboner.finance.config.AppProperties;
import com.rboner.finance.report.ReportDtos.AccountStatement;
import com.rboner.finance.report.ReportDtos.Period;
import com.rboner.finance.report.ReportDtos.PeriodicReport;
import com.rboner.finance.report.ReportDtos.StatusStatistics;
import com.rboner.finance.report.ReportDtos.SummaryReport;
import com.rboner.finance.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Dates are calendar days in the reporting time zone; both ends are inclusive. Without dates a report covers the
 * last 30 days. Omit accountId for institution-wide figures (admin only).
 */
@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Reports")
public class ReportController {

    private static final int DEFAULT_DAYS = 30;

    private final ReportService reportService;
    private final Clock clock;
    private final ZoneId zone;

    public ReportController(ReportService reportService, Clock clock, AppProperties properties) {
        this.reportService = reportService;
        this.clock = clock;
        this.zone = properties.reporting().timeZone();
    }

    @GetMapping("/summary")
    @Operation(summary = "Total money in and out, per currency")
    public SummaryReport summary(CurrentUser user, @RequestParam(required = false) Long accountId,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate end = endOrToday(to);
        return reportService.summary(user, accountId, startOrDefault(from, end), end);
    }

    @GetMapping("/periodic")
    @Operation(summary = "Daily, weekly or monthly transaction report")
    public PeriodicReport periodic(CurrentUser user, @RequestParam(defaultValue = "DAILY") Period period,
                                   @RequestParam(required = false) Long accountId,
                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate end = endOrToday(to);
        return reportService.periodic(user, accountId, period, startOrDefault(from, end), end);
    }

    @GetMapping("/accounts/{accountId}/statement")
    @Operation(summary = "Account statement: opening and closing balance, totals and ledger lines")
    public AccountStatement statement(CurrentUser user, @PathVariable Long accountId,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "50") int size) {
        LocalDate end = endOrToday(to);
        return reportService.statement(user, accountId, startOrDefault(from, end), end, page, size);
    }

    @GetMapping("/status-statistics")
    @Operation(summary = "Successful and failed transaction statistics")
    public StatusStatistics statusStatistics(CurrentUser user, @RequestParam(required = false) Long accountId,
                                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate end = endOrToday(to);
        return reportService.statusStatistics(user, accountId, startOrDefault(from, end), end);
    }

    private LocalDate endOrToday(LocalDate to) {
        return to != null ? to : LocalDate.now(clock.withZone(zone));
    }

    private static LocalDate startOrDefault(LocalDate from, LocalDate end) {
        return from != null ? from : end.minusDays(DEFAULT_DAYS - 1);
    }
}
