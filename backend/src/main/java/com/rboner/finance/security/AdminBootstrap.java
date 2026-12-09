package com.rboner.finance.security;

import com.rboner.finance.config.AppProperties;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.Clock;
import java.util.Locale;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first administrator from configuration so no credential lives in a migration file.
 */
@Component
class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;
    private final Clock clock;
    private final Validator validator;

    AdminBootstrap(AppUserRepository users, PasswordEncoder passwordEncoder, AppProperties properties,
                          Clock clock, Validator validator) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
        this.validator = validator;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByRole(UserRole.ADMIN)) {
            return;
        }
        AppProperties.BootstrapAdmin admin = properties.security().bootstrapAdmin();
        String invalidSettings = validator.validate(admin, AppProperties.BootstrapAdmin.Creation.class).stream()
                .map(AdminBootstrap::describe)
                .sorted()
                .collect(Collectors.joining("; "));
        if (!invalidSettings.isEmpty()) {
            throw new IllegalStateException("No administrator exists and the bootstrap admin settings cannot create one: "
                    + invalidSettings);
        }
        users.save(AppUser.admin(admin.username(), passwordEncoder.encode(admin.password()), clock.instant()));
        log.info("Created bootstrap administrator '{}'", admin.username());
    }

    private static String describe(ConstraintViolation<AppProperties.BootstrapAdmin> violation) {
        String property = violation.getPropertyPath().toString();
        return "app.security.bootstrap-admin.%s (ADMIN_%s) %s".formatted(
                property, property.toUpperCase(Locale.ROOT), violation.getMessage());
    }
}
