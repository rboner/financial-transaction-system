package com.rboner.finance.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.account.AccountService;
import com.rboner.finance.account.AccountStatus;
import com.rboner.finance.audit.AuditLog.AuditEntry;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.customer.CustomerDtos.CustomerResponse;
import com.rboner.finance.customer.CustomerDtos.UpdateCustomerRequest;
import com.rboner.finance.customer.CustomerService;
import com.rboner.finance.support.IntegrationTest;
import com.rboner.finance.support.TestData.CustomerWithLogin;
import java.sql.Connection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class AuditLogIntegrationTest extends IntegrationTest {

    @Autowired
    AccountService accounts;

    @Autowired
    AuditLog auditLog;

    @Autowired
    CustomerService customers;

    @MockitoSpyBean
    JdbcClient auditJdbc;

    @Test
    void openingAndDeactivatingAnAccountIsAuditedWithItsActor() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);

        accounts.changeStatus(data.admin(), account.id(), AccountStatus.PASSIVE);

        List<AuditEntry> entries = auditLog.page("ACCOUNT", account.accountNumber(), 0, 10).content();
        assertThat(entries).extracting(AuditEntry::action)
                .containsExactly("ACCOUNT_STATUS_CHANGED", "ACCOUNT_OPENED");
        assertThat(entries.getFirst().actorUserId()).isEqualTo(data.admin().userId());
        assertThat(entries.getFirst().details()).isEqualTo("from=ACTIVE, to=PASSIVE");
        assertThat(entries.getLast().actorUsername()).isEqualTo(owner.username());
    }

    @Test
    void settingTheSameStatusAgainIsNotAChange() {
        AccountResponse account = data.account(data.customer(), CurrencyCode.TRY);

        accounts.changeStatus(data.admin(), account.id(), AccountStatus.ACTIVE);

        assertThat(auditLog.page("ACCOUNT", account.accountNumber(), 0, 10).content())
                .extracting(AuditEntry::action).containsExactly("ACCOUNT_OPENED");
    }

    @Test
    void savingAnUnchangedProfileIsNotAChange() {
        CustomerResponse customer = customers.get(data.admin(), data.customer().customer().id());

        CustomerResponse saved = customers.update(data.admin(), customer.id(), new UpdateCustomerRequest(
                " " + customer.firstName() + " ", customer.lastName(), customer.email().toUpperCase(Locale.ROOT), ""));

        assertThat(saved.updatedAt()).isEqualTo(customer.updatedAt());
        assertThat(auditLog.page("CUSTOMER", customer.id().toString(), 0, 10).content())
                .extracting(AuditEntry::action).containsExactly("CUSTOMER_REGISTERED");
    }

    @Test
    void updatingAProfileIsAuditedWithItsActorAndWithoutPersonalData() {
        CustomerWithLogin owner = data.customer();
        CustomerResponse customer = owner.customer();

        customers.update(owner.user(), customer.id(), new UpdateCustomerRequest(
                customer.firstName(), customer.lastName(), "updated." + customer.email(), null));

        List<AuditEntry> entries = auditLog.page("CUSTOMER", customer.id().toString(), 0, 10).content();
        assertThat(entries).extracting(AuditEntry::action)
                .containsExactly("CUSTOMER_PROFILE_UPDATED", "CUSTOMER_REGISTERED");
        assertThat(entries.getFirst().actorUserId()).isEqualTo(owner.user().userId());
        assertThat(entries.getFirst().details()).isNull();
    }

    @Test
    void registeringACustomerIsAuditedWithoutPersonalData() {
        CustomerWithLogin customer = data.customer();

        List<AuditEntry> entries = auditLog.page("CUSTOMER", customer.customer().id().toString(), 0, 10).content();

        assertThat(entries).singleElement().satisfies(entry -> {
            assertThat(entry.action()).isEqualTo("CUSTOMER_REGISTERED");
            assertThat(entry.details()).isNull();
        });
    }

    @Test
    void aPageIsReadInOneReadOnlyRepeatableReadTransaction() {
        Thread caller = Thread.currentThread();
        List<Boolean> readOnly = new CopyOnWriteArrayList<>();
        List<Integer> isolation = new CopyOnWriteArrayList<>();
        doAnswer(invocation -> {
            if (Thread.currentThread() == caller) {
                readOnly.add(TransactionSynchronizationManager.isCurrentTransactionReadOnly());
                isolation.add(TransactionSynchronizationManager.getCurrentTransactionIsolationLevel());
            }
            return invocation.callRealMethod();
        }).when(auditJdbc).sql(anyString());

        auditLog.page("ACCOUNT", null, 0, 10);

        assertThat(readOnly).isNotEmpty().containsOnly(true);
        assertThat(isolation).isNotEmpty().containsOnly(Connection.TRANSACTION_REPEATABLE_READ);
    }

    @Test
    void auditEntriesCannotBeChangedOrDeleted() {
        AccountResponse account = data.account(data.customer(), CurrencyCode.TRY);

        assertThatThrownBy(() -> jdbc.sql("update audit_log set action = 'X' where subject_id = ?")
                .param(account.accountNumber()).update())
                .isInstanceOf(DataAccessException.class).hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.sql("delete from audit_log where subject_id = ?")
                .param(account.accountNumber()).update())
                .isInstanceOf(DataAccessException.class);
    }
}
