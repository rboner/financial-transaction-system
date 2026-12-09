package com.rboner.finance.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rboner.finance.config.AppProperties;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class AdminBootstrapTest {

    private final ValidatorFactory validation = Validation.buildDefaultValidatorFactory();
    private final AppUserRepository users = mock(AppUserRepository.class);

    @AfterEach
    void closeValidation() {
        validation.close();
    }

    @Test
    void anExistingAdminStartsWithABlankBootstrapPassword() {
        when(users.existsByRole(UserRole.ADMIN)).thenReturn(true);

        assertThatCode(() -> bootstrap("").run(null)).doesNotThrowAnyException();
        verify(users, never()).save(any());
    }

    @Test
    void withoutAnAdminAPasswordOverTheBcryptByteLimitStopsStartup() {
        String password = "ş".repeat(37);
        when(users.existsByRole(UserRole.ADMIN)).thenReturn(false);

        assertThatThrownBy(() -> bootstrap(password).run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.security.bootstrap-admin.password")
                .hasMessageContaining("ADMIN_PASSWORD")
                .hasMessageNotContaining(password);
        verify(users, never()).save(any());
    }

    private AdminBootstrap bootstrap(String password) {
        AppProperties properties = new AppProperties(
                new AppProperties.Security("test-secret", Duration.ofHours(8),
                        new AppProperties.BootstrapAdmin("admin", password), List.of()),
                null, null);
        return new AdminBootstrap(users, mock(PasswordEncoder.class), properties, Clock.systemUTC(),
                validation.getValidator());
    }
}
