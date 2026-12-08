package com.rboner.finance.account;

import com.rboner.finance.common.money.CurrencyCode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class AccountDtos {

    private AccountDtos() {
    }

    public record OpenAccountRequest(@NotNull CurrencyCode currency, @Size(max = 100) String name) {
    }

    public record ChangeStatusRequest(@NotNull AccountStatus status) {
    }

    public record AccountResponse(Long id, String accountNumber, Long customerId, AccountType type, String name,
                                  CurrencyCode currency, BigDecimal balance, AccountStatus status,
                                  Instant createdAt, Instant updatedAt) {

        public static AccountResponse from(Account account) {
            return new AccountResponse(account.getId(), account.getAccountNumber(), account.getCustomerId(),
                    account.getType(), account.getName(), account.getCurrency(), account.getBalance(),
                    account.getStatus(), account.getCreatedAt(), account.getUpdatedAt());
        }
    }

    public record AccountLookupResponse(String accountNumber, String ownerName, CurrencyCode currency,
                                        boolean active) {

        private static final Pattern WHITESPACE = Pattern.compile("\\s+");

        static AccountLookupResponse from(AccountOwnerView view) {
            return new AccountLookupResponse(view.accountNumber(),
                    mask(view.firstName()) + " " + mask(view.lastName()),
                    view.currency(), view.status() == AccountStatus.ACTIVE);
        }

        /**
         * "Ayşe Yılmaz" becomes "Ay** Yı****": enough for the sender to recognise the recipient,
         * not enough to harvest names by guessing account numbers.
         */
        static String mask(String name) {
            return WHITESPACE.splitAsStream(name.trim())
                    .map(part -> part.length() <= 2
                            ? part.charAt(0) + "*"
                            : part.substring(0, 2) + "*".repeat(part.length() - 2))
                    .collect(Collectors.joining(" "));
        }
    }
}
