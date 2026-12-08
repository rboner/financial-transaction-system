package com.rboner.finance.config;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Security security, Transactions transactions, Reporting reporting) {

    public record Security(String jwtSecret, Duration tokenTtl, BootstrapAdmin bootstrapAdmin,
                           List<String> corsAllowedOrigins) {

        public Security {
            corsAllowedOrigins = List.copyOf(corsAllowedOrigins);
        }
    }

    public record BootstrapAdmin(String username, String password) {
    }

    public record Transactions(BigDecimal maxAmount, Duration lockTimeout, Duration pendingTimeout,
                               Duration pendingSweepInterval) {
    }

    public record Reporting(ZoneId timeZone) {
    }
}
