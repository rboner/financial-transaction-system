package com.rboner.finance.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    @Bean
    OpenAPI financeOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Financial Transaction API")
                        .version("1.0.0")
                        .description("Customers, accounts, deposits, withdrawals, transfers, history and reports. "
                                + "Money amounts are decimal strings. Money-moving POST requests require an "
                                + "Idempotency-Key header. Versioned semantically: additive changes stay under "
                                + "/api/v1, a breaking change gets a new /api/v2 prefix."))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
