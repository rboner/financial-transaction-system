package com.rboner.finance.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.rboner.finance.TestcontainersConfiguration;
import com.rboner.finance.common.web.RequestIdFilter;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/**
 * MockMvc never performs the container's ERROR dispatch, so these requests go through a real server and a client
 * that sends the path exactly as written.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ErrorDispatchIntegrationTest {

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    @ParameterizedTest
    @CsvSource({
            "GET, /api/v1//customers",
            "GET, /api/v1/customers;x=1",
            "POST, /api/v1/auth//login"})
    void aRequestTheFirewallRejectsKeepsItsStatusAndProblemBody(String method, String path) throws Exception {
        HttpResponse<String> response = send(method, path);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.headers().firstValue(HttpHeaders.CONTENT_TYPE))
                .hasValue(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(JsonPath.<String>read(response.body(), "$.code")).isEqualTo("BAD_REQUEST");
        assertThat(JsonPath.<String>read(response.body(), "$.instance")).isEqualTo(path);
        assertThat(JsonPath.<String>read(response.body(), "$.requestId"))
                .isEqualTo(response.headers().firstValue(RequestIdFilter.HEADER).orElseThrow());
    }

    @Test
    void aRejectedPathThatIsNotAValidUriStillGetsTheProblemBody() throws Exception {
        HttpResponse<String> response = send("GET", "//");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.headers().firstValue(HttpHeaders.CONTENT_TYPE))
                .hasValue(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(JsonPath.<String>read(response.body(), "$.code")).isEqualTo("BAD_REQUEST");
    }

    @Test
    void protectedPathsStillNeedAToken() throws Exception {
        assertThat(send("GET", "/api/v1/customers").statusCode()).isEqualTo(401);
        assertThat(send("GET", "/error").statusCode()).isEqualTo(401);
    }

    private HttpResponse<String> send(String method, String path) throws IOException, InterruptedException {
        HttpRequest.BodyPublisher body = method.equals("POST")
                ? HttpRequest.BodyPublishers.ofString("{}")
                : HttpRequest.BodyPublishers.noBody();
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .method(method, body)
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
