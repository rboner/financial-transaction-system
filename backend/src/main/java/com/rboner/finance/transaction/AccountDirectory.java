package com.rboner.finance.transaction;

import com.rboner.finance.account.Account;
import com.rboner.finance.account.AccountRepository;
import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * Transactions and ledger entries reference accounts by id, as aggregates should. When a response needs account
 * numbers or owners, this loads every account a page refers to in one query instead of one lazy load per row.
 */
@Component
class AccountDirectory {

    private final AccountRepository accounts;

    AccountDirectory(AccountRepository accounts) {
        this.accounts = accounts;
    }

    AccountsById forTransactions(Collection<FinancialTransaction> transactions) {
        return of(transactions.stream()
                .flatMap(tx -> Stream.of(tx.getSourceAccountId(), tx.getTargetAccountId()))
                .collect(Collectors.toSet()));
    }

    AccountsById of(Collection<Long> accountIds) {
        if (accountIds.isEmpty()) {
            return new AccountsById(Map.of());
        }
        return new AccountsById(accounts.findAllById(accountIds).stream()
                .collect(Collectors.toUnmodifiableMap(Account::getId, Function.identity())));
    }

    record AccountsById(Map<Long, Account> byId) {

        Account get(long accountId) {
            Account account = byId.get(accountId);
            if (account == null) {
                throw new IllegalStateException("Account " + accountId + " was not loaded");
            }
            return account;
        }
    }
}
