package com.rboner.finance.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.support.IntegrationTest;
import com.rboner.finance.support.TestData;
import com.rboner.finance.support.TestData.CustomerWithLogin;
import java.io.UnsupportedEncodingException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * The HTTP contract: status codes, the problem+json error body, headers and JSON shapes.
 */
class ApiIntegrationTest extends IntegrationTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void loginReturnsABearerTokenAndWrongPasswordsAreRejected() {
        CustomerWithLogin customer = data.customer();

        assertThat(login(customer.username(), TestData.PASSWORD)).hasStatusOk()
                .bodyJson().extractingPath("$.user.role").isEqualTo("CUSTOMER");
        assertThat(login(customer.username(), "wrong-password")).hasStatus(401)
                .bodyJson().extractingPath("$.code").isEqualTo("INVALID_CREDENTIALS");
    }

    @Test
    void requestsWithoutATokenGetAProblemResponse() {
        MvcTestResult result = mvc.get().uri("/api/v1/customers/me").exchange();

        assertThat(result).hasStatus(401).hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.code").isEqualTo("UNAUTHORIZED");
    }

    @Test
    void customersCannotReachAdminEndpoints() {
        String token = tokenFor(data.customer());

        assertThat(mvc.get().uri("/api/v1/admin/reconciliation").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .hasStatus(403).bodyJson().extractingPath("$.code").isEqualTo("FORBIDDEN");
        assertThat(mvc.get().uri("/api/v1/customers").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .hasStatus(403);
    }

    @Test
    void invalidInputReturnsFieldErrors() {
        String adminToken = adminToken();

        MvcTestResult result = mvc.post().uri("/api/v1/customers")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"firstName": "", "lastName": "Yilmaz", "email": "not-an-email",
                         "username": "ay", "password": "short"}
                        """)
                .exchange();

        assertThat(result).hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
        assertThat(result).bodyJson().extractingPath("$.errors[*].field").asArray()
                .contains("firstName", "email", "username", "password");
    }

    @Test
    void transferOverHttpIsIdempotentAndReturnsMoneyAsAString() {
        CustomerWithLogin sender = data.customer();
        AccountResponse from = data.fundedAccount(sender, "100.00");
        AccountResponse to = data.account(data.customer(), CurrencyCode.TRY);
        String token = tokenFor(sender);
        String key = UUID.randomUUID().toString();
        String body = """
                {"fromAccountId": %d, "toAccountNumber": "%s", "amount": "50.00", "description": "dinner"}
                """.formatted(from.id(), to.accountNumber());

        MvcTestResult first = transfer(token, key, body);
        MvcTestResult retry = transfer(token, key, body);

        assertThat(first).hasStatus(201).bodyJson().extractingPath("$.amount").isEqualTo("50.00");
        assertThat(first).bodyJson().extractingPath("$.status").isEqualTo("SUCCESS");
        assertThat(retry).hasStatusOk().hasHeader("Idempotent-Replayed", "true");
        assertThat(id(retry)).isEqualTo(id(first));
    }

    @Test
    void moneyRequestsWithoutAnIdempotencyKeyAreRejected() {
        CustomerWithLogin sender = data.customer();
        AccountResponse account = data.fundedAccount(sender, "10.00");

        MvcTestResult result = mvc.post().uri("/api/v1/transactions/withdrawals")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(sender)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"accountId\": %d, \"amount\": \"1.00\"}".formatted(account.id()))
                .exchange();

        assertThat(result).hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("IDEMPOTENCY_KEY_MISSING");
    }

    @Test
    void aRejectedTransferReturns422WithTheRecordedTransaction() {
        CustomerWithLogin sender = data.customer();
        AccountResponse from = data.fundedAccount(sender, "10.00");
        AccountResponse to = data.account(data.customer(), CurrencyCode.TRY);

        MvcTestResult result = transfer(tokenFor(sender), UUID.randomUUID().toString(), """
                {"fromAccountId": %d, "toAccountNumber": "%s", "amount": "10.01"}
                """.formatted(from.id(), to.accountNumber()));

        assertThat(result).hasStatus(422).bodyJson().extractingPath("$.code").isEqualTo("INSUFFICIENT_FUNDS");
        assertThat(result).bodyJson().extractingPath("$.transaction.status").isEqualTo("FAILED");
        assertThat(result).bodyJson().extractingPath("$.transaction.referenceNo").asString().startsWith("TRX");
    }

    @Test
    void amountsWithMoreThanTwoDecimalsAreRejected() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);

        MvcTestResult result = mvc.post().uri("/api/v1/transactions/deposits")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(owner)))
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"accountId\": %d, \"amount\": \"10.005\"}".formatted(account.id()))
                .exchange();

        assertThat(result).hasStatus(400).bodyJson().extractingPath("$.errors[0].field").isEqualTo("amount");
    }

    @Test
    void historyFiltersByTypeAndAmountAndPaginates() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.fundedAccount(owner, "500.00");
        String token = tokenFor(owner);
        for (String amount : new String[]{"10.00", "20.00", "30.00"}) {
            assertThat(mvc.post().uri("/api/v1/transactions/withdrawals")
                    .header(HttpHeaders.AUTHORIZATION, bearer(token))
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"accountId\": %d, \"amount\": \"%s\"}".formatted(account.id(), amount))
                    .exchange()).hasStatus(201);
        }

        MvcTestResult page = mvc.get()
                .uri("/api/v1/accounts/{id}/transactions?type=WITHDRAWAL&minAmount=15&size=1&sort=amount&direction=ASC",
                        account.id())
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .exchange();

        assertThat(page).hasStatusOk().bodyJson().extractingPath("$.totalElements").isEqualTo(2);
        assertThat(page).bodyJson().extractingPath("$.totalPages").isEqualTo(2);
        assertThat(page).bodyJson().extractingPath("$.content[0].amount").isEqualTo("20.00");
        assertThat(page).bodyJson().extractingPath("$.content[0].direction").isEqualTo("OUT");
    }

    @Test
    void historyRejectsUnknownSortFields() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);

        assertThat(mvc.get().uri("/api/v1/accounts/{id}/transactions?sort=idempotencyKey", account.id())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(owner))))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void customersCannotReadAnotherCustomersAccount() {
        AccountResponse account = data.account(data.customer(), CurrencyCode.TRY);

        assertThat(mvc.get().uri("/api/v1/accounts/{id}", account.id())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(data.customer()))))
                .hasStatus(403);
    }

    @Test
    void recipientLookupMasksTheOwnerName() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);

        assertThat(mvc.get().uri("/api/v1/accounts/lookup?accountNumber={number}", account.accountNumber())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(data.customer()))))
                .hasStatusOk().bodyJson().extractingPath("$.ownerName").asString().startsWith("Te** Cu******");
    }

    private MvcTestResult transfer(String token, String key, String body) {
        return mvc.post().uri("/api/v1/transactions/transfers")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();
    }

    private MvcTestResult login(String username, String password) {
        return mvc.post().uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"%s\", \"password\": \"%s\"}".formatted(username, password))
                .exchange();
    }

    private String tokenFor(CustomerWithLogin customer) {
        return token(login(customer.username(), TestData.PASSWORD));
    }

    private String adminToken() {
        return token(login("admin", "admin12345"));
    }

    private static String token(MvcTestResult login) {
        return json(login, "$.accessToken");
    }

    private static String id(MvcTestResult result) {
        return json(result, "$.id");
    }

    private static String json(MvcTestResult result, String path) {
        try {
            return JsonPath.read(result.getResponse().getContentAsString(), path);
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
