package com.rboner.finance.transaction;

import com.rboner.finance.common.time.BusinessCalendar;
import com.rboner.finance.common.web.PageRequests;
import com.rboner.finance.common.web.PageResponse;
import com.rboner.finance.security.CurrentUser;
import com.rboner.finance.transaction.MoneyMovementService.MovementOutcome;
import com.rboner.finance.transaction.TransactionDtos.AccountTransactionResponse;
import com.rboner.finance.transaction.TransactionDtos.BalanceAtResponse;
import com.rboner.finance.transaction.TransactionDtos.DepositRequest;
import com.rboner.finance.transaction.TransactionDtos.TransactionDetailResponse;
import com.rboner.finance.transaction.TransactionDtos.TransactionResponse;
import com.rboner.finance.transaction.TransactionDtos.TransferRequest;
import com.rboner.finance.transaction.TransactionDtos.WithdrawalRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Transactions")
class TransactionController {

    static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    private static final String KEY_PATTERN = "^[A-Za-z0-9_-]{8,100}$";
    private static final String KEY_MESSAGE = "{finance.validation.idempotencyKey}";
    private static final Map<String, String> SORTABLE = Map.of("createdAt", "createdAt", "amount", "amount");

    private final MoneyMovementService moneyMovementService;
    private final TransactionQueryService queryService;
    private final BusinessCalendar calendar;

    TransactionController(MoneyMovementService moneyMovementService, TransactionQueryService queryService,
                                 BusinessCalendar calendar) {
        this.moneyMovementService = moneyMovementService;
        this.queryService = queryService;
        this.calendar = calendar;
    }

    @PostMapping("/transactions/deposits")
    @Operation(summary = "Deposit money into an account")
    public ResponseEntity<TransactionResponse> deposit(
            CurrentUser user,
            @Parameter(description = "Client generated unique key, e.g. a UUID")
            @RequestHeader(IDEMPOTENCY_KEY) @Pattern(regexp = KEY_PATTERN, message = KEY_MESSAGE) String idempotencyKey,
            @Valid @RequestBody DepositRequest request) {
        return respond(moneyMovementService.deposit(user, idempotencyKey, request));
    }

    @PostMapping("/transactions/withdrawals")
    @Operation(summary = "Withdraw money from an account")
    public ResponseEntity<TransactionResponse> withdraw(
            CurrentUser user,
            @RequestHeader(IDEMPOTENCY_KEY) @Pattern(regexp = KEY_PATTERN, message = KEY_MESSAGE) String idempotencyKey,
            @Valid @RequestBody WithdrawalRequest request) {
        return respond(moneyMovementService.withdraw(user, idempotencyKey, request));
    }

    @PostMapping("/transactions/transfers")
    @Operation(summary = "Transfer money to another account by account number")
    public ResponseEntity<TransactionResponse> transfer(
            CurrentUser user,
            @RequestHeader(IDEMPOTENCY_KEY) @Pattern(regexp = KEY_PATTERN, message = KEY_MESSAGE) String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {
        return respond(moneyMovementService.transfer(user, idempotencyKey, request));
    }

    @GetMapping("/transactions/{transactionId}")
    @Operation(summary = "Transaction details with its ledger entries")
    public TransactionDetailResponse detail(CurrentUser user, @PathVariable UUID transactionId) {
        return queryService.detail(user, transactionId);
    }

    @GetMapping("/accounts/{accountId}/transactions")
    @Operation(summary = "Transaction history of an account with filters, paging and sorting")
    public PageResponse<AccountTransactionResponse> accountHistory(
            CurrentUser user, @PathVariable Long accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) @Digits(integer = 17, fraction = 2) BigDecimal minAmount,
            @RequestParam(required = false) @Digits(integer = 17, fraction = 2) BigDecimal maxAmount,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sort,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction) {
        TransactionSearchCriteria criteria = criteria(null, from, to, type, status, minAmount, maxAmount);
        return queryService.accountHistory(user, accountId, criteria, pageable(page, size, sort, direction));
    }

    @GetMapping("/transactions")
    @Operation(summary = "Search all transactions (admin)")
    public PageResponse<TransactionResponse> search(
            CurrentUser user,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) @Digits(integer = 17, fraction = 2) BigDecimal minAmount,
            @RequestParam(required = false) @Digits(integer = 17, fraction = 2) BigDecimal maxAmount,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sort,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction) {
        TransactionSearchCriteria criteria = criteria(accountId, from, to, type, status, minAmount, maxAmount);
        return queryService.search(user, criteria, pageable(page, size, sort, direction));
    }

    @GetMapping("/accounts/{accountId}/balance-at")
    @Operation(summary = "Account balance at a past moment, rebuilt from the ledger")
    public BalanceAtResponse balanceAt(CurrentUser user, @PathVariable Long accountId,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant at) {
        return queryService.balanceAt(user, accountId, calendar.requireSupported(at));
    }

    private static ResponseEntity<TransactionResponse> respond(MovementOutcome outcome) {
        if (outcome.replayed()) {
            return ResponseEntity.ok().header("Idempotent-Replayed", "true").body(outcome.transaction());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(outcome.transaction());
    }

    private TransactionSearchCriteria criteria(Long accountId, LocalDate from, LocalDate to, TransactionType type,
                                               TransactionStatus status, BigDecimal minAmount,
                                               BigDecimal maxAmount) {
        Instant fromInstant = from == null ? null : calendar.startOf(from);
        Instant toInstant = to == null ? null : calendar.endExclusive(to);
        return new TransactionSearchCriteria(accountId, fromInstant, toInstant, type, status, minAmount, maxAmount);
    }

    private static Pageable pageable(int page, int size, String sort, Sort.Direction direction) {
        return PageRequests.of(page, size, sort, direction, SORTABLE);
    }
}
