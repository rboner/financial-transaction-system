package com.rboner.finance.account;

import com.rboner.finance.common.money.CurrencyCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_number", nullable = false, updatable = false, length = 20)
    private String accountNumber;

    @Column(name = "customer_id", updatable = false)
    private Long customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private AccountType type;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 3)
    private CurrencyCode currency;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AccountStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected Account() {
    }

    public static Account openForCustomer(String accountNumber, Long customerId, String name, CurrencyCode currency,
                                          Instant now) {
        Account account = new Account();
        account.accountNumber = Objects.requireNonNull(accountNumber, "accountNumber");
        account.customerId = Objects.requireNonNull(customerId, "customerId");
        account.type = AccountType.CUSTOMER;
        account.name = Objects.requireNonNull(name, "name");
        account.currency = Objects.requireNonNull(currency, "currency");
        account.balance = BigDecimal.ZERO.setScale(2);
        account.status = AccountStatus.ACTIVE;
        account.createdAt = now;
        account.updatedAt = now;
        return account;
    }

    public boolean isActive() {
        return status == AccountStatus.ACTIVE;
    }

    public boolean isSystem() {
        return type == AccountType.SYSTEM;
    }

    private static BigDecimal requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be positive: " + amount);
        }
        return amount;
    }

    public boolean canCover(BigDecimal amount) {
        return balance.compareTo(amount) >= 0;
    }

    public void withdraw(BigDecimal amount, Instant now) {
        requirePositive(amount);
        if (!canCover(amount)) {
            throw new IllegalStateException("Account " + accountNumber + " cannot cover " + amount);
        }
        balance = balance.subtract(amount);
        updatedAt = now;
    }

    public void deposit(BigDecimal amount, Instant now) {
        balance = balance.add(requirePositive(amount));
        updatedAt = now;
    }

    public void changeStatus(AccountStatus newStatus, Instant now) {
        status = Objects.requireNonNull(newStatus, "newStatus");
        updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public AccountType getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public CurrencyCode getCurrency() {
        return currency;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    @Override
    public String toString() {
        return "Account[" + accountNumber + ", " + type + ", " + currency + ", " + status + ", balance=" + balance + "]";
    }
}
