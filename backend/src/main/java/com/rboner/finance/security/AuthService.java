package com.rboner.finance.security;

import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService tokens;
    private final String dummyHash;

    public AuthService(AppUserRepository users, PasswordEncoder passwordEncoder, JwtTokenService tokens) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.dummyHash = passwordEncoder.encode("timing-equalizer");
    }

    @Transactional(readOnly = true)
    public LoginResult login(String username, String password) {
        AppUser user = users.findByUsernameIgnoreCase(username).orElse(null);
        String hashToCheck = user != null ? user.getPasswordHash() : dummyHash;
        boolean matches = passwordEncoder.matches(password, hashToCheck);
        if (user == null || !matches) {
            log.warn("Failed login for username '{}'", username);
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }
        JwtTokenService.IssuedToken token = tokens.issue(user);
        return new LoginResult(token, user);
    }

    public record LoginResult(JwtTokenService.IssuedToken token, AppUser user) {
    }
}
