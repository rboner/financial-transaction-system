package com.rboner.finance.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import com.jayway.jsonpath.JsonPath;
import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.common.web.RequestIdFilter;
import com.rboner.finance.support.IntegrationTest;
import com.rboner.finance.support.TestData;
import com.rboner.finance.support.TestData.CustomerWithLogin;
import com.rboner.finance.transaction.MoneyMovementService;
import com.rboner.finance.transaction.TransactionDtos.DepositRequest;
import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MockMvcTester.MockMvcRequestBuilder;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * The HTTP contract: status codes, the problem+json error body, headers and JSON shapes.
 */
class ApiIntegrationTest extends IntegrationTest {

    private static final Map<String, Map<String, String>> CUSTOMER_FIELD_MESSAGES = Map.of(
            "tr", Map.of(
                    "firstName", "Bu alan boş bırakılamaz.",
                    "lastName", "En fazla 100 karakter olabilir.",
                    "email", "Geçerli bir e-posta adresi girin.",
                    "username", "Kullanıcı adı 3-50 karakter olmalı; yalnızca harf (Türkçe karakterler hariç), "
                            + "rakam, nokta, alt çizgi ve tire içerebilir.",
                    "password", "8 ile 100 karakter arasında olmalıdır."),
            "es", Map.of(
                    "firstName", "Este campo no puede estar vacío.",
                    "lastName", "Debe tener como máximo 100 caracteres.",
                    "email", "Introduzca una dirección de correo electrónico válida.",
                    "username", "El nombre de usuario debe tener entre 3 y 50 caracteres y solo puede contener "
                            + "letras sin acentos ni ñ, números, puntos, guiones bajos o guiones.",
                    "password", "Debe tener entre 8 y 100 caracteres."),
            "en", Map.of(
                    "firstName", "This field cannot be empty.",
                    "lastName", "Must be at most 100 characters.",
                    "email", "Enter a valid email address.",
                    "username", "Username must be 3 to 50 characters and contain only unaccented letters, digits, "
                            + "dots, underscores or hyphens.",
                    "password", "Must be between 8 and 100 characters."));

    @Autowired
    MockMvcTester mvc;

    @Autowired
    MoneyMovementService money;

    @Autowired
    JwtEncoder jwtEncoder;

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
    void requestsWithAnInvalidTokenGetAProblemResponse() {
        MvcTestResult result = mvc.get().uri("/api/v1/customers/me")
                .header(HttpHeaders.AUTHORIZATION, bearer("not-a-jwt")).exchange();

        assertThat(result).hasStatus(401).hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.code").isEqualTo("UNAUTHORIZED");
    }

    @Test
    void aSafeRequestIdIsEchoedInTheHeaderAndTheProblemBody() {
        MvcTestResult result = mvc.get().uri("/api/v1/customers/me")
                .header(RequestIdFilter.HEADER, "req-12345678").exchange();

        assertThat(result).hasHeader(RequestIdFilter.HEADER, "req-12345678")
                .bodyJson().extractingPath("$.requestId").isEqualTo("req-12345678");
    }

    @ParameterizedTest
    @MethodSource("unsafeRequestIds")
    void anUnsafeRequestIdIsReplacedByAGeneratedOne(String unsafe) {
        MvcTestResult result = mvc.get().uri("/api/v1/customers/me").header(RequestIdFilter.HEADER, unsafe).exchange();

        String requestId = result.getResponse().getHeader(RequestIdFilter.HEADER);
        assertThat(requestId).isNotEqualTo(unsafe);
        assertThat(UUID.fromString(requestId)).hasToString(requestId);
        assertThat(result).bodyJson().extractingPath("$.requestId").isEqualTo(requestId);
    }

    static Stream<String> unsafeRequestIds() {
        return Stream.of("abc\r\nFAKE LOG LINE", "a".repeat(65), "short");
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void aFailedLoginIsLoggedWithTheRequestId(CapturedOutput output) {
        CustomerWithLogin customer = data.customer();

        mvc.post().uri("/api/v1/auth/login")
                .header(RequestIdFilter.HEADER, "login-req-1234")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"%s\", \"password\": \"wrong-password\"}".formatted(customer.username()))
                .exchange();

        assertThat(output.getOut().lines().filter(line -> line.contains("Failed login for username")))
                .anySatisfy(line -> assertThat(line).contains(customer.username(), "[login-req-1234]"));
    }

    @Test
    void onlyTokensFromThisIssuerAreAccepted() {
        assertThat(mvc.get().uri("/api/v1/customers")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminTokenFrom("finance-api"))))
                .hasStatusOk();
        assertThat(mvc.get().uri("/api/v1/customers")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminTokenFrom("other-service"))))
                .hasStatus(401).hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.code").isEqualTo("UNAUTHORIZED");
    }

    @Test
    void anUnsupportedContentTypeIsA415Problem() {
        MvcTestResult result = mvc.post().uri("/api/v1/auth/login")
                .contentType(MediaType.TEXT_PLAIN)
                .content("admin")
                .exchange();

        assertThat(result).hasStatus(415).hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.code").isEqualTo("UNSUPPORTED_MEDIA_TYPE");
    }

    @Test
    void anUnproducibleAcceptHeaderIsA406Problem() {
        MvcTestResult result = mvc.get().uri("/api/v1/customers/me")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(data.customer())))
                .accept(MediaType.parseMediaType("text/csv"))
                .exchange();

        assertThat(result).hasStatus(406).hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.code").isEqualTo("NOT_ACCEPTABLE");
    }

    @Test
    void anUnsupportedMethodIsA405ProblemThatListsTheAllowedMethods() {
        MvcTestResult result = mvc.delete().uri("/api/v1/customers/me")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(data.customer())))
                .exchange();

        assertThat(result).hasStatus(405).bodyJson().extractingPath("$.code").isEqualTo("METHOD_NOT_ALLOWED");
        assertThat(result.getResponse().getHeader(HttpHeaders.ALLOW)).contains("GET");
    }

    @Test
    void aPasswordMayUseBcryptsFull72BytesButNotMore() {
        String atTheLimit = "ş".repeat(36);
        String atLimitUsername = freshUsername();
        String overLimitUsername = freshUsername();

        assertThat(createCustomer(atLimitUsername + "@example.com", atLimitUsername, atTheLimit)).hasStatus(201);
        MvcTestResult result = createCustomer(overLimitUsername + "@example.com", overLimitUsername, atTheLimit + "a");

        assertThat(result).hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
        assertThat(fieldMessages(result)).containsOnlyKeys("password");
    }

    @Test
    void customersCannotReachAdminEndpoints() {
        String token = tokenFor(data.customer());
        AccountResponse someoneElses = data.account(data.customer(), CurrencyCode.TRY);
        String username = freshUsername();

        assertForbidden(mvc.get().uri("/api/v1/admin/reconciliation").header(HttpHeaders.AUTHORIZATION, bearer(token)));
        assertForbidden(mvc.get().uri("/api/v1/customers").header(HttpHeaders.AUTHORIZATION, bearer(token)));
        assertForbidden(mvc.get().uri("/api/v1/transactions").header(HttpHeaders.AUTHORIZATION, bearer(token)));
        assertForbidden(mvc.patch().uri("/api/v1/accounts/{id}/status", someoneElses.id())
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"PASSIVE\"}"));
        assertForbidden(mvc.post().uri("/api/v1/customers")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"firstName": "Ayse", "lastName": "Yilmaz", "email": "%s@example.com", "username": "%s",
                         "password": "%s"}
                        """.formatted(username, username, TestData.PASSWORD)));
        assertThat(jdbc.sql("select status from accounts where id = ?").param(someoneElses.id())
                .query(String.class).single()).isEqualTo("ACTIVE");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "no header", textBlock = """
            tr             | tr
            tr-TR          | tr
            es             | es
            es-ES,es;q=0.9 | es
            en             | en
            de             | en
            no header      | en
            """)
    void fieldErrorsAreInTheRequestedLanguageAndEnglishOtherwise(String acceptLanguage, String expectedLanguage) {
        MockMvcRequestBuilder request = mvc.post().uri("/api/v1/customers")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"firstName": "", "lastName": "%s", "email": "not-an-email",
                         "username": "ay", "password": "short"}
                        """.formatted("a".repeat(101)));
        if (acceptLanguage != null) {
            request.header(HttpHeaders.ACCEPT_LANGUAGE, acceptLanguage);
        }

        MvcTestResult result = request.exchange();

        assertThat(result).hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
        assertThat(fieldMessages(result)).isEqualTo(CUSTOMER_FIELD_MESSAGES.get(expectedLanguage));
    }

    @Test
    void parameterErrorsAreInTheRequestedLanguage() {
        MvcTestResult result = mvc.get().uri("/api/v1/accounts/lookup?accountNumber=123")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                .header(HttpHeaders.ACCEPT_LANGUAGE, "tr")
                .exchange();

        assertThat(result).hasStatus(400);
        assertThat(fieldMessages(result))
                .containsExactly(entry("accountNumber", "Hesap numarası 10 haneli olmalıdır."));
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
    void theRecipientOfARejectedTransferDoesNotSeeTheSendersBalance() {
        CustomerWithLogin sender = data.customer();
        CustomerWithLogin recipient = data.customer();
        AccountResponse from = data.fundedAccount(sender, "7.35");
        AccountResponse to = data.account(recipient, CurrencyCode.TRY);
        MvcTestResult rejected = transfer(tokenFor(sender), UUID.randomUUID().toString(), """
                {"fromAccountId": %d, "toAccountNumber": "%s", "amount": "10.01"}
                """.formatted(from.id(), to.accountNumber()));

        MvcTestResult seenByRecipient = transactionDetail(tokenFor(recipient), json(rejected, "$.transaction.id"));

        assertThat(seenByRecipient).hasStatusOk().bodyJson().extractingPath("$.transaction.failureReason")
                .isEqualTo("Account %s balance is not sufficient for 10.01".formatted(from.accountNumber()));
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
    void historyDateFilterCoversWholeIstanbulDaysWithBothEndsIncluded() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);
        clock.set("2019-03-04T23:30:00+03:00");
        money.deposit(owner.user(), TestData.key(), new DepositRequest(account.id(), new BigDecimal("1.00"), null));
        clock.set("2019-03-05T00:30:00+03:00");
        money.deposit(owner.user(), TestData.key(), new DepositRequest(account.id(), new BigDecimal("5.00"), null));
        clock.set("2019-03-05T23:30:00+03:00");
        money.deposit(owner.user(), TestData.key(), new DepositRequest(account.id(), new BigDecimal("10.00"), null));
        clock.set("2019-03-06T00:30:00+03:00");
        money.deposit(owner.user(), TestData.key(), new DepositRequest(account.id(), new BigDecimal("20.00"), null));
        clock.reset();

        MvcTestResult page = mvc.get()
                .uri("/api/v1/accounts/{id}/transactions?from=2019-03-05&to=2019-03-05", account.id())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(owner)))
                .exchange();

        assertThat(page).hasStatusOk().bodyJson().extractingPath("$.totalElements").isEqualTo(2);
        assertThat(page).bodyJson().extractingPath("$.content[*].amount").isEqualTo(List.of("10.00", "5.00"));
    }

    @Test
    void historyRejectsUnknownSortFields() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);

        assertThat(mvc.get().uri("/api/v1/accounts/{id}/transactions?sort=idempotencyKey", account.id())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(owner))))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            /api/v1/accounts/{id}/transactions?minAmount=1E131072                 | "field":"minAmount"
            /api/v1/accounts/{id}/transactions?maxAmount=0.001                    | "field":"maxAmount"
            /api/v1/accounts/{id}/transactions?from=1899-12-31                    | dates must be between
            /api/v1/accounts/{id}/transactions?to=+999999999-12-31                | dates must be between
            /api/v1/accounts/{id}/transactions?page=21474837&size=100             | page * size
            /api/v1/accounts/{id}/balance-at?at=+300000-01-01T00:00:00Z           | dates must be between
            /api/v1/accounts/{id}/balance-at?at=1800-01-01T00:00:00Z              | dates must be between
            /api/v1/reports/summary?accountId={id}&to=-999999999-01-01            | dates must be between
            /api/v1/reports/accounts/{id}/statement?from=+300000-01-01&to=+300000-01-02 | dates must be between
            """)
    void outOfRangeQueryParametersAreValidationErrors(String uri, String expected) throws Exception {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);

        MvcTestResult result = mvc.get().uri(uri, account.id())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(owner)))
                .exchange();

        assertThat(result).hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).contains(expected);
    }

    @Test
    void aMalformedParameterIsAFieldErrorWithoutFrameworkText() throws Exception {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);

        MvcTestResult result = mvc.get().uri("/api/v1/accounts/{id}/transactions?status=FOO", account.id())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(owner)))
                .header(HttpHeaders.ACCEPT_LANGUAGE, "tr")
                .exchange();

        assertThat(result).hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
        assertThat(fieldMessages(result)).containsExactly(entry("status", "Değer geçersiz."));
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).doesNotContain("java.");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/v1/accounts/{account}",
            "/api/v1/accounts/{account}/transactions",
            "/api/v1/accounts/{account}/balance-at?at=2026-01-01T00:00:00Z",
            "/api/v1/customers/{customer}",
            "/api/v1/customers/{customer}/accounts"})
    void customersCannotReadAnotherCustomersData(String uri) {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);
        String ownersUri = uri.replace("{account}", account.id().toString())
                .replace("{customer}", owner.customer().id().toString());

        assertForbidden(mvc.get().uri(ownersUri).header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(data.customer()))));
    }

    @Test
    void customersCannotChangeAnotherCustomersProfileOrOpenAccountsForThem() {
        CustomerWithLogin owner = data.customer();
        String strangerToken = tokenFor(data.customer());

        assertForbidden(updateProfile(strangerToken, owner.customer().id(), "taken-over@example.com"));
        assertForbidden(mvc.post().uri("/api/v1/customers/{id}/accounts", owner.customer().id())
                .header(HttpHeaders.AUTHORIZATION, bearer(strangerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currency\": \"TRY\"}"));
        assertThat(mvc.get().uri("/api/v1/customers/me").header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(owner))))
                .hasStatusOk().bodyJson().extractingPath("$.email").isEqualTo(owner.customer().email());
        assertThat(mvc.get().uri("/api/v1/customers/{id}/accounts", owner.customer().id())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(owner))))
                .hasStatusOk().bodyJson().extractingPath("$").asArray().isEmpty();
    }

    @Test
    void aProfileUpdateStoresTheEmailInLowerCaseAndRejectsOneThatIsTaken() {
        CustomerWithLogin owner = data.customer();
        CustomerWithLogin other = data.customer();
        String token = tokenFor(owner);
        String newEmail = freshUsername() + "@example.com";

        assertThat(updateProfile(token, owner.customer().id(), newEmail.toUpperCase(Locale.ROOT)))
                .hasStatusOk().bodyJson().extractingPath("$.email").isEqualTo(newEmail);
        assertThat(updateProfile(token, owner.customer().id(), other.customer().email().toUpperCase(Locale.ROOT)))
                .hasStatus(409).bodyJson().extractingPath("$.code").isEqualTo("EMAIL_ALREADY_EXISTS");
    }

    @Test
    void transactionDetailShowsEachPartyOnlyItsOwnLedgerEntry() {
        CustomerWithLogin sender = data.customer();
        CustomerWithLogin recipient = data.customer();
        AccountResponse from = data.fundedAccount(sender, "100.00");
        AccountResponse to = data.account(recipient, CurrencyCode.TRY);
        String transactionId = id(transfer(tokenFor(sender), UUID.randomUUID().toString(), """
                {"fromAccountId": %d, "toAccountNumber": "%s", "amount": "40.00"}
                """.formatted(from.id(), to.accountNumber())));

        assertThat(transactionDetail(tokenFor(sender), transactionId)).hasStatusOk()
                .bodyJson().extractingPath("$.entries[*].accountNumber").asArray()
                .containsExactly(from.accountNumber());
        assertThat(transactionDetail(tokenFor(recipient), transactionId)).hasStatusOk()
                .bodyJson().extractingPath("$.entries[*].accountNumber").asArray()
                .containsExactly(to.accountNumber());
        assertThat(transactionDetail(adminToken(), transactionId)).hasStatusOk()
                .bodyJson().extractingPath("$.entries[*].accountNumber").asArray()
                .containsExactlyInAnyOrder(from.accountNumber(), to.accountNumber());
        assertThat(transactionDetail(tokenFor(data.customer()), transactionId))
                .hasStatus(403).bodyJson().extractingPath("$.code").isEqualTo("FORBIDDEN");
    }

    @Test
    void transactionDetailHidesTheCashAccountEntryFromTheCustomer() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.fundedAccount(owner, "25.00");
        String depositId = jdbc.sql("select id::text from transactions where target_account_id = ?")
                .param(account.id()).query(String.class).single();

        assertThat(transactionDetail(tokenFor(owner), depositId)).hasStatusOk()
                .bodyJson().extractingPath("$.entries[*].accountNumber").asArray()
                .containsExactly(account.accountNumber());
        assertThat(transactionDetail(adminToken(), depositId)).hasStatusOk()
                .bodyJson().extractingPath("$.entries[*].accountNumber").asArray()
                .containsExactlyInAnyOrder("SYS-CASH-TRY", account.accountNumber());
    }

    @Test
    void aDuplicateEmailOrUsernameIsAConflict() {
        CustomerWithLogin existing = data.customer();

        assertThat(createCustomer(existing.customer().email().toUpperCase(Locale.ROOT), freshUsername()))
                .hasStatus(409).bodyJson().extractingPath("$.code").isEqualTo("EMAIL_ALREADY_EXISTS");
        assertThat(createCustomer(freshUsername() + "@example.com", existing.username()))
                .hasStatus(409).bodyJson().extractingPath("$.code").isEqualTo("USERNAME_ALREADY_EXISTS");
    }

    @Test
    void anIntegrityViolationOtherThanADuplicateIsNotReportedAsAConflict() {
        String email = freshUsername() + "@example.com";
        jdbc.sql("""
                create function reject_customer_insert() returns trigger language plpgsql as $$
                begin
                    raise exception 'rejected' using errcode = 'check_violation';
                end;
                $$
                """).update();
        jdbc.sql("""
                create trigger trg_reject_customer_insert before insert on customers
                for each row when (new.email = '%s') execute function reject_customer_insert()
                """.formatted(email)).update();
        try {
            assertThat(createCustomer(email, freshUsername()))
                    .hasStatus(500).bodyJson().extractingPath("$.code").isEqualTo("INTERNAL_ERROR");
        } finally {
            jdbc.sql("drop trigger trg_reject_customer_insert on customers").update();
            jdbc.sql("drop function reject_customer_insert()").update();
        }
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

    private MvcTestResult transactionDetail(String token, String transactionId) {
        return mvc.get().uri("/api/v1/transactions/{id}", transactionId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .exchange();
    }

    private MvcTestResult updateProfile(String token, Long customerId, String email) {
        return mvc.put().uri("/api/v1/customers/{id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"firstName": "Ayse", "lastName": "Yilmaz", "email": "%s", "phone": "+90 555 000 00 00"}
                        """.formatted(email))
                .exchange();
    }

    private static void assertForbidden(MockMvcRequestBuilder request) {
        assertForbidden(request.exchange());
    }

    private static void assertForbidden(MvcTestResult result) {
        assertThat(result).hasStatus(403).bodyJson().extractingPath("$.code").isEqualTo("FORBIDDEN");
    }

    private MvcTestResult createCustomer(String email, String username) {
        return createCustomer(email, username, TestData.PASSWORD);
    }

    private MvcTestResult createCustomer(String email, String username, String password) {
        return mvc.post().uri("/api/v1/customers")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"firstName": "Ayse", "lastName": "Yilmaz", "email": "%s", "username": "%s",
                         "password": "%s"}
                        """.formatted(email, username, password))
                .exchange();
    }

    private static String freshUsername() {
        return "user_" + UUID.randomUUID().toString().substring(0, 8);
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

    private String adminTokenFrom(String issuer) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(String.valueOf(data.admin().userId()))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("username", "admin")
                .claim("role", "ADMIN")
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static String token(MvcTestResult login) {
        return json(login, "$.accessToken");
    }

    private static String id(MvcTestResult result) {
        return json(result, "$.id");
    }

    private static Map<String, String> fieldMessages(MvcTestResult result) {
        List<Map<String, String>> errors = json(result, "$.errors");
        return errors.stream().collect(Collectors.toMap(error -> error.get("field"), error -> error.get("message")));
    }

    private static <T> T json(MvcTestResult result, String path) {
        try {
            return JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), path);
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
