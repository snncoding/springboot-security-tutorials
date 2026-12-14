package com.snncoding.security.refresh.web;

import com.snncoding.security.refresh.auth.TokenPair;
import com.snncoding.security.refresh.auth.TokenPairService;
import com.snncoding.security.refresh.config.SecurityConfig;
import com.snncoding.security.refresh.security.JwtAuthentication;
import com.snncoding.security.refresh.session.InvalidRefreshTokenException;
import com.snncoding.security.refresh.web.dto.LoginRequest;
import com.snncoding.security.refresh.web.dto.RefreshRequest;
import com.snncoding.security.refresh.web.dto.TokenResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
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
 * The token endpoints of the bookshop.
 * <ul>
 *   <li>03.05 / 04.01: {@code POST /api/auth/login}: password in, access token AND refresh token out.</li>
 *   <li>04.01 / 04.03: {@code POST /api/auth/refresh}: refresh token in, a new pair out. The old refresh token
 *       is used up.</li>
 *   <li>04.05: {@code POST /api/auth/logout}: ends the session of a refresh token, and denies its access
 *       tokens (04.06). {@code POST /api/auth/logout-all}: every session of the caller.</li>
 * </ul>
 */
@RestController
public class AuthController {

    static final String LOGIN_FAILED = "Invalid username or password.";
    static final String REFRESH_FAILED = "The refresh token is invalid, expired or revoked. Log in again.";

    private final AuthenticationManager authenticationManager;
    private final TokenPairService tokenPairs;

    public AuthController(AuthenticationManager authenticationManager, TokenPairService tokenPairs) {
        this.authenticationManager = authenticationManager;
        this.tokenPairs = tokenPairs;
    }

    @Operation(summary = "Log in with user name and password, receive an access token and a refresh token")
    @SecurityRequirements // no token needed here
    @PostMapping(SecurityConfig.LOGIN_ENDPOINT)
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request,
                                               HttpServletRequest http) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password()));
        return tokens(tokenPairs.login(authentication, http.getHeader(HttpHeaders.USER_AGENT)));
    }

    /** 04.01: no Authorization header: the refresh token in the body is the only credential here. */
    @Operation(summary = "Exchange a refresh token for a new access token and a new refresh token")
    @SecurityRequirements
    @PostMapping(SecurityConfig.REFRESH_ENDPOINT)
    public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return tokens(tokenPairs.refresh(request.refreshToken()));
    }

    /**
     * 04.05: always 204, also for an unknown or already revoked token (RFC 7009, section 2.2): the client's goal,
     * "this token must not work any more", is reached either way. When a valid access token comes along, the
     * refresh token must belong to the same user.
     */
    @Operation(summary = "Log out: end the session of this refresh token")
    @SecurityRequirements
    @PostMapping(SecurityConfig.LOGOUT_ENDPOINT)
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request, Authentication authentication) {
        String username = authentication instanceof JwtAuthentication jwt ? jwt.getName() : null;
        tokenPairs.logout(request.refreshToken(), username);
        return ResponseEntity.noContent().build();
    }

    /** 04.05: needs an access token. Ends every session of the caller, on every device. */
    @Operation(summary = "Log out everywhere: end every session of the caller")
    @PostMapping(SecurityConfig.LOGOUT_ALL_ENDPOINT)
    public ResponseEntity<Void> logoutEverywhere(Authentication authentication) {
        tokenPairs.logoutEverywhere(authentication.getName());
        return ResponseEntity.noContent().build();
    }

    /** RFC 6749 5.1: a response with a token must not be cached by the browser or a proxy. */
    private static ResponseEntity<TokenResponse> tokens(TokenPair pair) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("Pragma", "no-cache")
                .body(TokenResponse.of(pair));
    }

    /** Wrong password, unknown user, disabled, locked: one answer for all. The reason is in the log. */
    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ProblemDetail> loginFailed(AuthenticationException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, LOGIN_FAILED);
        problem.setInstance(URI.create(SecurityConfig.LOGIN_ENDPOINT));
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problem);
    }

    /**
     * 04.01: unknown, expired, revoked, reused, account disabled: one answer for all, as RFC 6749 section 5.2
     * defines it: {@code 400} with {@code "error": "invalid_grant"}. The reason is in the log.
     */
    @ExceptionHandler(InvalidRefreshTokenException.class)
    ResponseEntity<ProblemDetail> refreshFailed(InvalidRefreshTokenException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, REFRESH_FAILED);
        problem.setInstance(URI.create(SecurityConfig.REFRESH_ENDPOINT));
        problem.setProperty("error", "invalid_grant");
        return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).body(problem);
    }
}
