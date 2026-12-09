package com.rboner.finance.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.rboner.finance.support.IntegrationTest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The frontend and the API docs are written against docs/openapi.json. This fails when the running API no longer
 * matches it, so an API change cannot ship without updating the contract its consumers read. The actual document
 * is written to target/openapi.json; copy it over docs/openapi.json when the change is intended.
 */
class OpenApiContractIntegrationTest extends IntegrationTest {

    private static final Path CONTRACT = Path.of("..", "docs", "openapi.json");
    private static final Path ACTUAL = Path.of("target", "openapi.json");

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper jsonMapper;

    @Test
    void theApiMatchesThePublishedContract() throws IOException {
        String body = mvc.get().uri("/v3/api-docs").exchange().getResponse().getContentAsString();
        JsonNode actual = withoutServers(jsonMapper.readTree(body));
        Files.writeString(ACTUAL, jsonMapper.writerWithDefaultPrettyPrinter().writeValueAsString(actual));

        JsonNode contract = withoutServers(jsonMapper.readTree(Files.readString(CONTRACT)));

        assertThat(actual)
                .as("API differs from docs/openapi.json; if intended, copy %s over it", ACTUAL.toAbsolutePath())
                .isEqualTo(contract);
    }

    /** The server URL depends on where the document was generated, not on the API. */
    private static JsonNode withoutServers(JsonNode document) {
        ((ObjectNode) document).remove("servers");
        return document;
    }
}
