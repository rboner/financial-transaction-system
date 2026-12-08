package com.rboner.finance.security;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Exchange username and password for a bearer token")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        AuthService.LoginResult result = authService.login(request.username(), request.password());
        AppUser user = result.user();
        return new LoginResponse(result.token().value(), result.token().expiresAt(),
                new MeResponse(user.getId(), user.getUsername(), user.getRole(), user.getCustomerId()));
    }

    @GetMapping("/me")
    @Operation(summary = "The authenticated user")
    public MeResponse me(CurrentUser user) {
        return new MeResponse(user.userId(), user.username(), user.role(), user.customerId());
    }

    public record LoginRequest(@NotBlank @Size(max = 50) String username,
                               @NotBlank @Size(max = 100) String password) {

        /** The generated record toString would print the password if the request were ever logged. */
        @Override
        public String toString() {
            return "LoginRequest[username=" + username + ", password=***]";
        }
    }

    public record LoginResponse(String accessToken, Instant expiresAt, MeResponse user) {
    }

    public record MeResponse(Long id, String username, UserRole role, Long customerId) {
    }
}
