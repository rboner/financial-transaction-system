package com.rboner.finance.transaction;

import com.rboner.finance.account.Account;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.common.money.PositiveAmount;
import com.rboner.finance.transaction.AccountDirectory.AccountsById;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class TransactionDtos {

    private TransactionDtos() {
    }

    public record DepositRequest(@NotNull Long accountId, @PositiveAmount BigDecimal amount,
                                 @Size(max = 255) String description) {
    }

    public record WithdrawalRequest(@NotNull Long accountId, @PositiveAmount BigDecimal amount,
                                    @Size(max = 255) String description) {
    }

    public record TransferRequest(@NotNull Long fromAccountId,
                                  @NotNull
                                  @Pattern(regexp = "^[0-9]{10}$", message = "{finance.validation.accountNumber}")
                                  String toAccountNumber,
                                  @PositiveAmount BigDecimal amount,
                                  @Size(max = 255) String description) {
    }

    public record TransactionResponse(UUID id, String referenceNo, TransactionType type, TransactionStatus status,
                                      BigDecimal amount, CurrencyCode currency, String sourceAccountNumber,
                                      String targetAccountNumber, String description, ErrorCode failureCode,
                                      String failureReason, Instant createdAt, Instant completedAt) {

        static TransactionResponse from(FinancialTransaction tx, AccountsById accounts) {
            return new TransactionResponse(tx.getId(), tx.getReferenceNo(), tx.getType(), tx.getStatus(),
                    tx.getAmount(), tx.getCurrency(), accounts.get(tx.getSourceAccountId()).getAccountNumber(),
                    accounts.get(tx.getTargetAccountId()).getAccountNumber(), tx.getDescription(),
                    tx.getFailureCode(), tx.getFailureReason(), tx.getCreatedAt(), tx.getCompletedAt());
        }
    }

    public record LedgerEntryResponse(String accountNumber, EntryDirection direction, BigDecimal amount,
                                      BigDecimal balanceAfter, Instant createdAt) {

        static LedgerEntryResponse from(LedgerEntry entry, AccountsById accounts) {
            return new LedgerEntryResponse(accounts.get(entry.getAccountId()).getAccountNumber(),
                    entry.getDirection(), entry.getAmount(), entry.getBalanceAfter(), entry.getCreatedAt());
        }
    }

    public record TransactionDetailResponse(TransactionResponse transaction, List<LedgerEntryResponse> entries) {
    }

    public enum FlowDirection {
        IN,
        OUT
    }

    /**
     * A transaction as seen from one account: whether money came in or went out and who the other side was.
     */
    public record AccountTransactionResponse(UUID id, String referenceNo, TransactionType type,
                                             TransactionStatus status, FlowDirection direction, BigDecimal amount,
                                             CurrencyCode currency, String counterpartyAccountNumber,
                                             String description, ErrorCode failureCode, Instant createdAt,
                                             Instant completedAt) {

        static AccountTransactionResponse from(FinancialTransaction tx, long accountId, AccountsById accounts) {
            boolean outgoing = tx.getSourceAccountId() == accountId;
            Account counterparty = accounts.get(outgoing ? tx.getTargetAccountId() : tx.getSourceAccountId());
            return new AccountTransactionResponse(tx.getId(), tx.getReferenceNo(), tx.getType(), tx.getStatus(),
                    outgoing ? FlowDirection.OUT : FlowDirection.IN, tx.getAmount(), tx.getCurrency(),
                    counterparty.isSystem() ? null : counterparty.getAccountNumber(), tx.getDescription(),
                    tx.getFailureCode(), tx.getCreatedAt(), tx.getCompletedAt());
        }
    }

    public record BalanceAtResponse(Long accountId, Instant at, BigDecimal balance) {
    }
}
