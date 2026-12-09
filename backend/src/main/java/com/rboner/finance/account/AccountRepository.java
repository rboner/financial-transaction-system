package com.rboner.finance.account;

import com.rboner.finance.common.money.CurrencyCode;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, Long> {

    List<Account> findByCustomerIdOrderByIdAsc(Long customerId);

    Optional<Account> findByAccountNumber(String accountNumber);

    Optional<Account> findByTypeAndCurrency(AccountType type, CurrencyCode currency);

    /**
     * SELECT ... FOR NO KEY UPDATE on PostgreSQL (PESSIMISTIC_WRITE). Callers that lock more than one account must
     * lock them in ascending id order.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.id = :id")
    Optional<Account> findByIdForUpdate(@Param("id") Long id);

    @Query(value = "select nextval('account_number_seq')", nativeQuery = true)
    long nextAccountNumber();

    @Query("""
            select new com.rboner.finance.account.AccountOwnerView(
                a.accountNumber, a.currency, a.status, c.firstName, c.lastName)
            from Account a join com.rboner.finance.customer.Customer c on c.id = a.customerId
            where a.accountNumber = :accountNumber and a.type = com.rboner.finance.account.AccountType.CUSTOMER
            """)
    Optional<AccountOwnerView> findOwnerView(@Param("accountNumber") String accountNumber);
}
