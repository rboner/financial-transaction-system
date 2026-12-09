package com.rboner.finance.journey;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.rboner.finance.support.IntegrationTest;
import java.io.UnsupportedEncodingException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * One user journey through the public API, from onboarding to reconciliation. A single journey covers the
 * high-level flow that would otherwise need many slow end-to-end tests; the details live in narrower tests.
 */
class UserJourneyIntegrationTest extends IntegrationTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void aCustomerIsOnboardedMovesMoneyAndTheLedgerStaysConsistent() {
        String admin = login("admin", "admin12345");
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        String customerId = json(created(post(admin, "/api/v1/customers", """
                {"firstName": "Zeynep", "lastName": "Kaya", "email": "zeynep.%1$s@example.com",
                 "username": "zeynep_%1$s", "password": "journey-pass"}""".formatted(suffix))), "$.id");
        String recipientId = json(created(post(admin, "/api/v1/customers", """
                {"firstName": "Can", "lastName": "Demir", "email": "can.%1$s@example.com",
                 "username": "can_%1$s", "password": "journey-pass"}""".formatted(suffix))), "$.id");

        String customer = login("zeynep_" + suffix, "journey-pass");
        MvcTestResult account = created(post(customer, "/api/v1/customers/" + customerId + "/accounts",
                "{\"currency\": \"TRY\", \"name\": \"Vadesiz\"}"));
        String accountId = json(account, "$.id");
        String recipientNumber = json(created(post(admin, "/api/v1/customers/" + recipientId + "/accounts",
                "{\"currency\": \"TRY\"}")), "$.accountNumber");

        created(post(customer, "/api/v1/transactions/deposits",
                "{\"accountId\": %s, \"amount\": \"1000.00\"}".formatted(accountId)));
        created(post(customer, "/api/v1/transactions/transfers",
                "{\"fromAccountId\": %s, \"toAccountNumber\": \"%s\", \"amount\": \"250.00\", \"description\": \"rent\"}"
                        .formatted(accountId, recipientNumber)));
        assertThat(post(customer, "/api/v1/transactions/withdrawals",
                "{\"accountId\": %s, \"amount\": \"2000.00\"}".formatted(accountId)))
                .hasStatus(422).bodyJson().extractingPath("$.code").isEqualTo("INSUFFICIENT_FUNDS");

        assertThat(get(customer, "/api/v1/accounts/" + accountId))
                .hasStatusOk().bodyJson().extractingPath("$.balance").isEqualTo("750.00");
        assertThat(get(customer, "/api/v1/accounts/" + accountId + "/transactions"))
                .hasStatusOk().bodyJson().extractingPath("$.totalElements").isEqualTo(3);
        MvcTestResult statement = get(customer, "/api/v1/reports/accounts/" + accountId + "/statement");
        assertThat(statement).hasStatusOk().bodyJson().extractingPath("$.closingBalance").isEqualTo("750.00");
        assertThat(statement).bodyJson().extractingPath("$.failedAttempts").isEqualTo(1);

        assertThat(get(admin, "/api/v1/admin/reconciliation"))
                .hasStatusOk().bodyJson().extractingPath("$.consistent").isEqualTo(true);
    }

    private String login(String username, String password) {
        MvcTestResult result = mvc.post().uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"%s\", \"password\": \"%s\"}".formatted(username, password))
                .exchange();
        assertThat(result).hasStatusOk();
        return json(result, "$.accessToken");
    }

    private MvcTestResult post(String token, String uri, String body) {
        return mvc.post().uri(uri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();
    }

    private MvcTestResult get(String token, String uri) {
        return mvc.get().uri(uri).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).exchange();
    }

    private static MvcTestResult created(MvcTestResult result) {
        assertThat(result).hasStatus(201);
        return result;
    }

    private static String json(MvcTestResult result, String path) {
        try {
            Object value = JsonPath.read(result.getResponse().getContentAsString(), path);
            return String.valueOf(value);
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
