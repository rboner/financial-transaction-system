package com.rboner.finance.transaction;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.support.IntegrationTest;
import com.rboner.finance.support.TestData.CustomerWithLogin;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

/**
 * The append-only rules live in the database, so they hold even for code paths or manual SQL that bypass the
 * application.
 */
class HistoryProtectionIntegrationTest extends IntegrationTest {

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
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.sql("update transactions set status = 'FAILED', failure_code = 'X' where id = ?")
                .param(transactionId).update())
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("already final");
    }

    private UUID successfulDeposit() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.fundedAccount(owner, "10.00");
        return jdbc.sql("select id from transactions where target_account_id = ?")
                .param(account.id()).query(UUID.class).single();
    }
}
