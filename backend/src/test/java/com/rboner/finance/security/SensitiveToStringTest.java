package com.rboner.finance.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.rboner.finance.customer.CustomerDtos.CreateCustomerRequest;
import org.junit.jupiter.api.Test;

class SensitiveToStringTest {

    @Test
    void requestsCarryingAPasswordDoNotPrintIt() {
        String login = new AuthController.LoginRequest("ayse", "s3cret-pass").toString();
        String create = new CreateCustomerRequest("Ayşe", "Yılmaz", "ayse@example.com", null, "ayse", "s3cret-pass")
                .toString();

        assertThat(login).contains("ayse").doesNotContain("s3cret-pass");
        assertThat(create).contains("ayse").doesNotContain("s3cret-pass").doesNotContain("ayse@example.com");
    }

    @Test
    void usersDoNotPrintTheirPasswordHash() {
        AppUser user = AppUser.customer("ayse", "$2a$10$hashhashhash", 7L, java.time.Instant.EPOCH);

        assertThat(user.toString()).contains("ayse").doesNotContain("$2a$10$hashhashhash");
    }
}
