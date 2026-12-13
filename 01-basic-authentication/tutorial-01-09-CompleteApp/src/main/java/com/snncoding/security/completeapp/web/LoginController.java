package com.snncoding.security.completeapp.web;

import com.snncoding.security.completeapp.web.dto.LoginRequest;
import com.snncoding.security.completeapp.web.dto.LoginResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Since 01.07: a login endpoint that calls the AuthenticationManager directly.
 * <p>
 * Until now only Spring's filters called the manager (BasicAuthenticationFilter, the login form).
 * Here our own code does it: build an UNauthenticated token from the request, hand it to
 * {@link AuthenticationManager#authenticate(Authentication)}, and get back either an authenticated token
 * or an {@link AuthenticationException}.
 * <p>
 * The endpoint only checks the credentials. It stores nothing: no session, no SecurityContext, no token.
 * The next request is anonymous again: a SecurityContext that is not saved by a SecurityContextRepository
 * is gone after the request (01.09). Module 03 turns
 * this endpoint into one that returns a JWT.
 */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Login", description = "Check a user name and a password with the AuthenticationManager")
public class LoginController {

    static final String FAILURE_DETAIL = "Invalid username or password.";

    private final AuthenticationManager authenticationManager;

    public LoginController(AuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    @PostMapping("/login")
    @SecurityRequirements // no Basic header needed: the credentials are in the body
    @Operation(summary = "Checks a user name and a password",
            description = "Open to everybody. Calls AuthenticationManager.authenticate(). Every failure "
                    + "(wrong password, unknown user, disabled or locked account) gives the same 401, so the "
                    + "response never tells whether a user exists. Nothing is stored: no session, no token.")
    @ApiResponse(responseCode = "200", description = "Credentials accepted")
    @ApiResponse(responseCode = "401", description = "Credentials refused, whatever the reason")
    public LoginResponse login(@RequestBody LoginRequest request) {
        // 1. The question: "is this user name + password valid?" isAuthenticated() is false.
        Authentication attempt = UsernamePasswordAuthenticationToken.unauthenticated(
                request.username(), request.password());

        // 2. The answer: an authenticated token, or an AuthenticationException (handled below).
        Authentication result = authenticationManager.authenticate(attempt);

        // 3. Read the result. We do NOT put it into the SecurityContext: nothing is remembered.
        return new LoginResponse(
                result.getName(),
                result.isAuthenticated(),
                result.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList(),
                result.getClass().getSimpleName(),
                result.getCredentials() == null,
                "Credentials accepted. Nothing was stored: no session, no token.");
    }

    /**
     * Every AuthenticationException becomes the same 401. The exact reason (BadCredentialsException,
     * DisabledException, LockedException, ...) is logged by the SecurityEventLogger, never sent to the caller.
     * <p>
     * Without this handler the exception would leave the controller and the ExceptionTranslationFilter
     * would answer with the HTTP Basic challenge of the API chain: a 401 with WWW-Authenticate, which makes
     * a browser show its login dialog.
     */
    @ExceptionHandler(AuthenticationException.class)
    ProblemDetail loginFailed(AuthenticationException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, FAILURE_DETAIL);
        problem.setTitle("Unauthorized");
        return problem;
    }
}
