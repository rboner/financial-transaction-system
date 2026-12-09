package com.rboner.finance.config;

import com.rboner.finance.common.validation.MaxUtf8Bytes;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(@Valid @NotNull Security security, @Valid @NotNull Transactions transactions,
                            @Valid @NotNull Reporting reporting) {

    public record Security(@NotBlank String jwtSecret, @NotNull Duration tokenTtl,
                           @Valid BootstrapAdmin bootstrapAdmin, List<String> corsAllowedOrigins) {

        public Security {
            corsAllowedOrigins = List.copyOf(corsAllowedOrigins);
        }
    }

    public record BootstrapAdmin(@NotBlank @Size(max = 50) String username, @NotBlank @Size(min = 8) @MaxUtf8Bytes(72) String password) {
    }

    public record Transactions(@NotNull @Positive BigDecimal maxAmount, @NotNull Duration lockTimeout,
                               @NotNull Duration pendingTimeout, @NotNull Duration pendingSweepInterval) {
    }

    public record Reporting(@NotNull ZoneId timeZone) {
    }
}
