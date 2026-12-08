package com.rboner.finance.security;

import com.rboner.finance.config.AppProperties;
import java.time.Clock;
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
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;
    private final Clock clock;

    public AdminBootstrap(AppUserRepository users, PasswordEncoder passwordEncoder, AppProperties properties,
                          Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByRole(UserRole.ADMIN)) {
            return;
        }
        AppProperties.BootstrapAdmin admin = properties.security().bootstrapAdmin();
        users.save(AppUser.admin(admin.username(), passwordEncoder.encode(admin.password()), clock.instant()));
        log.info("Created bootstrap administrator '{}'", admin.username());
    }
}
