package com.snncoding.security.jwt.web;

import com.snncoding.security.jwt.config.SecurityConfig;
import com.snncoding.security.jwt.token.AccessToken;
import com.snncoding.security.jwt.token.AccessTokenService;
import com.snncoding.security.jwt.web.dto.LoginRequest;
import com.snncoding.security.jwt.web.dto.TokenResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 03.05 Authentication API: the only place where a password is checked.
 * <p>
 * {@code POST /api/auth/login} with {@code {"username": "...", "password": "..."}}. The AuthenticationManager
 * checks the password (and the account flags); on success the AccessTokenService issues a token. Every failure
 * gets the same 401: the caller must not learn whether the user exists, is locked or typed a wrong password.
 */
@RestController
public class AuthController {

    static final String LOGIN_FAILED = "Invalid username or password.";

    private final AuthenticationManager authenticationManager;
    private final AccessTokenService tokens;

    public AuthController(AuthenticationManager authenticationManager, AccessTokenService tokens) {
        this.authenticationManager = authenticationManager;
        this.tokens = tokens;
    }

    @Operation(summary = "Log in with user name and password, receive an access token")
    @SecurityRequirements // no token needed here
    @PostMapping(SecurityConfig.LOGIN_ENDPOINT)
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password()));

        AccessToken token = tokens.issue(authentication);
        long expiresIn = Duration.between(token.issuedAt(), token.expiresAt()).toSeconds();
        // RFC 6749 5.1: a response with a token must not be cached by the browser or a proxy.
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("Pragma", "no-cache")
                .body(new TokenResponse(token.value(), "Bearer", expiresIn, token.expiresAt()));
    }

    /** Wrong password, unknown user, disabled, locked: one answer for all. The reason is in the log. */
    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ProblemDetail> loginFailed(AuthenticationException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, LOGIN_FAILED);
        problem.setInstance(URI.create(SecurityConfig.LOGIN_ENDPOINT));
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problem);
    }
}
