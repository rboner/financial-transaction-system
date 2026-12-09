package com.rboner.finance.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.rboner.finance.TestcontainersConfiguration;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.actuate.endpoint.HealthEndpointGroups;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMetrics
@Import(TestcontainersConfiguration.class)
class ManagementPortIntegrationTest {

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    int apiPort;

    @LocalManagementPort
    int managementPort;

    @Autowired
    HealthEndpointGroups healthGroups;

    /** SecurityConfig treats management.server.port=0 as unset, so the token-less scrape rule needs a real port. */
    @DynamicPropertySource
    static void fixedManagementPort(DynamicPropertyRegistry registry) {
        int port = TestSocketUtils.findAvailableTcpPort();
        registry.add("management.server.port", () -> port);
    }

    @Test
    void metricsAreServedWithoutATokenOnTheManagementPort() throws Exception {
        HttpResponse<String> response = get(managementPort, "/actuator/prometheus", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("jvm_memory_used_bytes");
    }

    @Test
    void metricsAreNotServedOnTheApiPortEvenWithAToken() throws Exception {
        assertThat(get(apiPort, "/actuator/prometheus", adminToken()).statusCode()).isEqualTo(404);
    }

    @Test
    void readinessIsUpOnTheManagementPortAndIncludesTheDatabase() throws Exception {
        HttpResponse<String> response = get(managementPort, "/actuator/health/readiness", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<String>read(response.body(), "$.status")).isEqualTo("UP");
        assertThat(healthGroups.get("readiness").isMember("db")).isTrue();
    }

    @Test
    void infoShowsTheBuildVersion() throws Exception {
        HttpResponse<String> response = get(managementPort, "/actuator/info", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<String>read(response.body(), "$.build.version")).isNotBlank();
    }

    private String adminToken() throws IOException, InterruptedException {
        HttpRequest login = HttpRequest.newBuilder(URI.create("http://localhost:" + apiPort + "/api/v1/auth/login"))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString("{\"username\": \"admin\", \"password\": \"admin12345\"}"))
                .build();
        return JsonPath.read(http.send(login, HttpResponse.BodyHandlers.ofString()).body(), "$.accessToken");
    }

    private HttpResponse<String> get(int port, String path, String token) throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET();
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
