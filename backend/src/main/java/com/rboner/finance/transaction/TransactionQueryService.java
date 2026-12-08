package com.rboner.finance.transaction;

import com.rboner.finance.account.Account;
import com.rboner.finance.account.AccountAccess;
import com.rboner.finance.account.AccountRepository;
import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.web.PageResponse;
import com.rboner.finance.security.AccessPolicy;
import com.rboner.finance.security.CurrentUser;
import com.rboner.finance.transaction.TransactionDtos.AccountTransactionResponse;
import com.rboner.finance.transaction.TransactionDtos.BalanceAtResponse;
import com.rboner.finance.transaction.TransactionDtos.LedgerEntryResponse;
import com.rboner.finance.transaction.TransactionDtos.TransactionDetailResponse;
import com.rboner.finance.transaction.TransactionDtos.TransactionResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TransactionQueryService {

    private final TransactionRepository transactions;
    private final LedgerEntryRepository ledgerEntries;
    private final AccountRepository accounts;
    private final AccountAccess accountAccess;
    private final AccessPolicy accessPolicy;

    public TransactionQueryService(TransactionRepository transactions, LedgerEntryRepository ledgerEntries,
                                   AccountRepository accounts, AccountAccess accountAccess,
                                   AccessPolicy accessPolicy) {
        this.transactions = transactions;
        this.ledgerEntries = ledgerEntries;
        this.accounts = accounts;
        this.accountAccess = accountAccess;
        this.accessPolicy = accessPolicy;
    }

    public TransactionDetailResponse detail(CurrentUser user, UUID transactionId) {
        FinancialTransaction tx = transactions.findWithAccounts(transactionId)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.TRANSACTION_NOT_FOUND, transactionId));
        if (!user.isAdmin() && !user.owns(tx.getSourceAccount().getCustomerId())
                && !user.owns(tx.getTargetAccount().getCustomerId())) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        List<LedgerEntryResponse> entries = ledgerEntries.findByTransactionIdOrderByIdAsc(transactionId).stream()
                .filter(entry -> user.isAdmin() || user.owns(entry.getAccount().getCustomerId()))
                .map(LedgerEntryResponse::from)
                .toList();
        return new TransactionDetailResponse(TransactionResponse.from(tx), entries);
    }

    public PageResponse<AccountTransactionResponse> accountHistory(CurrentUser user, Long accountId,
                                                                   TransactionSearchCriteria criteria,
                                                                   Pageable pageable) {
        Account account = findAccount(accountId);
        accountAccess.requireReadable(user, account);
        return PageResponse.of(
                transactions.findAll(criteria.forAccount(accountId).toSpecification(), pageable),
                tx -> AccountTransactionResponse.from(tx, accountId));
    }

    public PageResponse<TransactionResponse> search(CurrentUser user, TransactionSearchCriteria criteria,
                                                    Pageable pageable) {
        accessPolicy.requireAdmin(user);
        return PageResponse.of(transactions.findAll(criteria.toSpecification(), pageable),
                TransactionResponse::from);
    }

    /**
     * Balance at any past moment, rebuilt from the append-only ledger rather than from the mutable balance column.
     */
    public BalanceAtResponse balanceAt(CurrentUser user, Long accountId, Instant at) {
        Account account = findAccount(accountId);
        accountAccess.requireReadable(user, account);
        BigDecimal balance = account.isSystem()
                ? ledgerEntries.sumAmountUntil(accountId, at)
                : ledgerEntries.findFirstByAccountIdAndCreatedAtLessThanEqualOrderByCreatedAtDescIdDesc(accountId, at)
                        .map(LedgerEntry::getBalanceAfter)
                        .orElse(BigDecimal.ZERO.setScale(2));
        return new BalanceAtResponse(accountId, at, balance);
    }

    private Account findAccount(Long accountId) {
        return accounts.findById(accountId)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.ACCOUNT_NOT_FOUND, accountId));
    }
}
