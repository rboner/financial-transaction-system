package com.rboner.finance.security;

import com.rboner.finance.config.AppProperties;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
class JwtTokenService {

    static final String ISSUER = "finance-api";
    static final String ROLE_CLAIM = "role";
    static final String CUSTOMER_CLAIM = "customerId";
    static final String USERNAME_CLAIM = "username";

    private final JwtEncoder encoder;
    private final AppProperties properties;
    private final Clock clock;

    JwtTokenService(JwtEncoder encoder, AppProperties properties, Clock clock) {
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    public IssuedToken issue(AppUser user) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.security().tokenTtl());
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(String.valueOf(user.getId()))
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim(USERNAME_CLAIM, user.getUsername())
                .claim(ROLE_CLAIM, user.getRole().name());
        if (user.getCustomerId() != null) {
            claims.claim(CUSTOMER_CLAIM, user.getCustomerId());
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        return new IssuedToken(token, expiresAt);
    }

    static CurrentUser toCurrentUser(Jwt jwt) {
        Object customerClaim = jwt.getClaim(CUSTOMER_CLAIM);
        Long customerId = customerClaim instanceof Number number ? number.longValue() : null;
        return new CurrentUser(
                Long.valueOf(jwt.getSubject()),
                jwt.getClaimAsString(USERNAME_CLAIM),
                UserRole.valueOf(jwt.getClaimAsString(ROLE_CLAIM)),
                customerId);
    }

    public record IssuedToken(String value, Instant expiresAt) {
    }
}
