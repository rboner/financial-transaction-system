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
                           BootstrapAdmin bootstrapAdmin, List<String> corsAllowedOrigins) {

        public Security {
            corsAllowedOrigins = List.copyOf(corsAllowedOrigins);
        }
    }

    /**
     * Checked by the bootstrap only when no administrator exists, so an installation that already has one starts
     * without these settings.
     */
    public record BootstrapAdmin(@NotBlank(groups = Creation.class) @Size(max = 50, groups = Creation.class) String username,
                                 @NotBlank(groups = Creation.class) @Size(min = 8, groups = Creation.class)
                                 @MaxUtf8Bytes(value = 72, groups = Creation.class) String password) {

        public interface Creation {
        }
    }

    public record Transactions(@NotNull @Positive BigDecimal maxAmount, @NotNull Duration lockTimeout,
                               @NotNull Duration pendingTimeout, @NotNull Duration pendingSweepInterval) {
    }

    public record Reporting(@NotNull ZoneId timeZone) {
    }
}
