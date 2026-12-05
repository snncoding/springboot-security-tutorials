package com.snncoding.security.passwordencoder.web;

import com.snncoding.security.passwordencoder.web.dto.UserSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.provisioning.UserDetailsManager;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lets an administrator look into the user store. Protected by the /api/admin/** rule: only bob.
 * <p>
 * The controller depends on the {@link UserDetailsManager} interface, not on the in-memory class,
 * so it keeps working when the users move to a database (JdbcUserDetailsManager, tutorial 02.07).
 * <p>
 * New in 01.04: the response shows the storage format of the password ("bcrypt" or "noop"), so you
 * can watch dave's legacy password being upgraded on his first login.
 */
@RestController
@RequestMapping("/api/admin/users")
@Tag(name = "User store", description = "Read the InMemoryUserDetailsManager (admins only)")
public class AdminUserController {

    private final UserDetailsManager userDetailsManager;

    public AdminUserController(UserDetailsManager userDetailsManager) {
        this.userDetailsManager = userDetailsManager;
    }

    @GetMapping("/{username}")
    @Operation(summary = "Shows what the user store holds about one user",
            description = "Rule: hasRole('ADMIN'). Neither the password nor its hash is returned, only the "
                    + "storage format. Try dave before and after his first login: noop, then bcrypt.")
    @ApiResponse(responseCode = "200", description = "User found")
    @ApiResponse(responseCode = "401", description = "Not authenticated")
    @ApiResponse(responseCode = "403", description = "Authenticated, but without ROLE_ADMIN")
    @ApiResponse(responseCode = "404", description = "No such user")
    public ResponseEntity<UserSummaryResponse> findUser(@PathVariable String username) {
        // Check first: loadUserByUsername throws UsernameNotFoundException, which is an
        // AuthenticationException. Escaping a controller, it would be turned into a 401 by the
        // ExceptionTranslationFilter, although the caller (bob) is perfectly authenticated.
        if (!userDetailsManager.userExists(username)) {
            return ResponseEntity.notFound().build();
        }
        UserDetails user = userDetailsManager.loadUserByUsername(username);
        return ResponseEntity.ok(new UserSummaryResponse(
                user.getUsername(),
                user.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList(),
                passwordFormat(user.getPassword()),
                user.isEnabled(),
                user.isAccountNonLocked(),
                user.isAccountNonExpired(),
                user.isCredentialsNonExpired()));
    }

    /**
     * Returns only the encoder id of a stored password: "bcrypt" for "{bcrypt}$2a$10$...",
     * "noop" for "{noop}...". The hash itself never leaves the application.
     */
    static String passwordFormat(String storedPassword) {
        if (storedPassword == null || !storedPassword.startsWith("{") || storedPassword.indexOf('}') < 0) {
            return "unknown";
        }
        return storedPassword.substring(1, storedPassword.indexOf('}'));
    }
}
