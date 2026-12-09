package com.rboner.finance.transaction;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rboner.finance.account.Account;
import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.account.AccountRepository;
import com.rboner.finance.account.AccountType;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.support.IntegrationTest;
import com.rboner.finance.support.TestData;
import com.rboner.finance.support.TestData.CustomerWithLogin;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The append-only rules live in the database, so they hold even for code paths or manual SQL that bypass the
 * application.
 */
class HistoryProtectionIntegrationTest extends IntegrationTest {

    @Autowired
    TransactionRepository transactions;

    @Autowired
    AccountRepository accounts;

    @Autowired
    TransactionTemplate transactionTemplate;

    @Test
    void ledgerEntriesCannotBeChangedOrDeleted() {
        UUID transactionId = successfulDeposit();

        assertThatThrownBy(() -> jdbc.sql("update ledger_entries set amount = amount * 2 where transaction_id = ?")
                .param(transactionId).update())
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.sql("delete from ledger_entries where transaction_id = ?")
                .param(transactionId).update())
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void transactionsCannotBeDeletedOrReopened() {
        UUID transactionId = successfulDeposit();

        assertThatThrownBy(() -> jdbc.sql("delete from transactions where id = ?").param(transactionId).update())
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.sql("update transactions set status = 'FAILED', failure_code = 'X' where id = ?")
                .param(transactionId).update())
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("already final");
    }

    @Test
    void aPendingTransactionKeepsItsTermsUntilItSettles() {
        AccountResponse account = data.account(data.customer(), CurrencyCode.TRY);
        UUID transactionId = transactionTemplate.execute(status -> {
            Account customer = accounts.findById(account.id()).orElseThrow();
            Account cash = accounts.findByTypeAndCurrency(AccountType.SYSTEM, CurrencyCode.TRY).orElseThrow();
            MovementCommand command = MovementCommand.deposit(cash, customer, BigDecimal.TEN, null);
            IdempotentRequest request =
                    new IdempotentRequest(data.admin().userId(), TestData.key(), RequestFingerprint.of(command));
            return transactions.saveAndFlush(FinancialTransaction.pending(
                    "TEST-" + transactions.nextReferenceSequence(), command, request, clock.instant())).getId();
        });

        assertThatThrownBy(() -> jdbc.sql("update transactions set amount = amount * 2 where id = ?")
                .param(transactionId).update())
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("only the outcome");
        assertThatThrownBy(() -> jdbc.sql("""
                        update transactions set created_at = created_at - interval '1 day' where id = ?
                        """).param(transactionId).update())
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("only the outcome");
    }

    private UUID successfulDeposit() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.fundedAccount(owner, "10.00");
        return jdbc.sql("select id from transactions where target_account_id = ?")
                .param(account.id()).query(UUID.class).single();
    }
}
