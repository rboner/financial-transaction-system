package com.rboner.finance.support;

import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.account.AccountDtos.OpenAccountRequest;
import com.rboner.finance.account.AccountService;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.customer.CustomerDtos.CreateCustomerRequest;
import com.rboner.finance.customer.CustomerDtos.CustomerResponse;
import com.rboner.finance.customer.CustomerService;
import com.rboner.finance.security.AppUser;
import com.rboner.finance.security.AppUserRepository;
import com.rboner.finance.security.CurrentUser;
import com.rboner.finance.transaction.MoneyMovementService;
import com.rboner.finance.transaction.TransactionDtos.DepositRequest;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.boot.test.context.TestComponent;

@TestComponent
public class TestData {

    public static final String PASSWORD = "password123";

    private final CustomerService customers;
    private final AccountService accounts;
    private final MoneyMovementService money;
    private final AppUserRepository users;

    public TestData(CustomerService customers, AccountService accounts, MoneyMovementService money,
                    AppUserRepository users) {
        this.customers = customers;
        this.accounts = accounts;
        this.money = money;
        this.users = users;
    }

    public CurrentUser admin() {
        AppUser admin = users.findByUsernameIgnoreCase("admin").orElseThrow();
        return new CurrentUser(admin.getId(), admin.getUsername(), admin.getRole(), null);
    }

    public CustomerWithLogin customer() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String username = "user_" + suffix;
        CustomerResponse customer = customers.create(admin(), new CreateCustomerRequest(
                "Test", "Customer " + suffix, username + "@example.com", null, username, PASSWORD));
        AppUser user = users.findByUsernameIgnoreCase(username).orElseThrow();
        return new CustomerWithLogin(customer,
                new CurrentUser(user.getId(), username, user.getRole(), customer.id()), username);
    }

    public AccountResponse account(CustomerWithLogin owner, CurrencyCode currency) {
        return accounts.open(owner.user(), owner.customer().id(), new OpenAccountRequest(currency, null));
    }

    public AccountResponse fundedAccount(CustomerWithLogin owner, String amount) {
        AccountResponse account = account(owner, CurrencyCode.TRY);
        money.deposit(owner.user(), key(), new DepositRequest(account.id(), new BigDecimal(amount), "initial"));
        return account;
    }

    public static String key() {
        return UUID.randomUUID().toString();
    }

    public record CustomerWithLogin(CustomerResponse customer, CurrentUser user, String username) {
    }
}
