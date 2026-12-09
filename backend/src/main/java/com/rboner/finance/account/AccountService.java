package com.rboner.finance.account;

import com.rboner.finance.account.AccountDtos.AccountLookupResponse;
import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.account.AccountDtos.OpenAccountRequest;
import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.customer.CustomerRepository;
import com.rboner.finance.security.AccessPolicy;
import com.rboner.finance.security.CurrentUser;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    private final AccountRepository accounts;
    private final CustomerRepository customers;
    private final AccessPolicy accessPolicy;
    private final AccountAccess accountAccess;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public AccountService(AccountRepository accounts, CustomerRepository customers, AccessPolicy accessPolicy,
                          AccountAccess accountAccess, ApplicationEventPublisher events, Clock clock) {
        this.accounts = accounts;
        this.customers = customers;
        this.accessPolicy = accessPolicy;
        this.accountAccess = accountAccess;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public AccountResponse open(CurrentUser actor, Long customerId, OpenAccountRequest request) {
        accessPolicy.requireCustomerAccess(actor, customerId);
        if (!customers.existsById(customerId)) {
            throw ApiException.notFound(ErrorCode.CUSTOMER_NOT_FOUND, customerId);
        }
        String name = StringUtils.hasText(request.name()) ? request.name().trim() : request.currency() + " account";
        String accountNumber = String.valueOf(accounts.nextAccountNumber());
        Instant now = clock.instant();
        Account account = accounts.save(Account.openForCustomer(accountNumber, customerId, name, request.currency(), now));
        events.publishEvent(new AccountOpened(accountNumber, customerId, request.currency(), actor.userId(), now));
        log.info("Account {} opened for customer {} by user {}", accountNumber, customerId, actor.userId());
        return AccountResponse.from(account);
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listForCustomer(CurrentUser actor, Long customerId) {
        accessPolicy.requireCustomerAccess(actor, customerId);
        return accounts.findByCustomerIdOrderByIdAsc(customerId).stream().map(AccountResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse get(CurrentUser actor, Long accountId) {
        Account account = findAccount(accountId);
        accountAccess.requireReadable(actor, account);
        return AccountResponse.from(account);
    }

    @Transactional
    public AccountResponse changeStatus(CurrentUser actor, Long accountId, AccountStatus status) {
        accessPolicy.requireAdmin(actor);
        Account account = accounts.findByIdForUpdate(accountId)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.ACCOUNT_NOT_FOUND, accountId));
        if (account.isSystem()) {
            throw new ApiException(ErrorCode.FORBIDDEN, "System account status cannot be changed");
        }
        AccountStatus previous = account.getStatus();
        Instant now = clock.instant();
        account.changeStatus(status, now);
        if (previous != status) {
            events.publishEvent(new AccountStatusChanged(account.getAccountNumber(), previous, status, actor.userId(), now));
        }
        log.info("Account {} set to {} by user {}", account.getAccountNumber(), status, actor.userId());
        return AccountResponse.from(account);
    }

    @Transactional(readOnly = true)
    public AccountLookupResponse lookup(String accountNumber) {
        return accounts.findOwnerView(accountNumber.trim())
                .map(AccountLookupResponse::from)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.ACCOUNT_NOT_FOUND, accountNumber));
    }

    private Account findAccount(Long accountId) {
        return accounts.findById(accountId)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.ACCOUNT_NOT_FOUND, accountId));
    }
}
