package com.snncoding.security.refresh.web;

import com.snncoding.security.refresh.security.JwtAuthentication;
import com.snncoding.security.refresh.session.RefreshSession;
import com.snncoding.security.refresh.session.RefreshTokenService;
import com.snncoding.security.refresh.session.RevocationReason;
import com.snncoding.security.refresh.web.dto.SessionResponse;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * 04.04 Revocation: ending sessions before their time.
 * <ul>
 *   <li>{@code GET /api/me/sessions}: where am I logged in?</li>
 *   <li>{@code DELETE /api/me/sessions/{id}}: "that is not my phone": end one of MY sessions.</li>
 *   <li>{@code POST /api/admin/users/{username}/revoke-sessions}: an administrator ends every session of a user,
 *       for example after the account was reported stolen.</li>
 * </ul>
 */
@RestController
public class SessionController {

    private final RefreshTokenService refreshTokens;

    public SessionController(RefreshTokenService refreshTokens) {
        this.refreshTokens = refreshTokens;
    }

    @Operation(summary = "My active login sessions (one per device)")
    @GetMapping("/api/me/sessions")
    public List<SessionResponse> mySessions(JwtAuthentication authentication) {
        return refreshTokens.activeSessions(authentication.getName()).stream()
                .map(session -> SessionResponse.of(session, authentication.getSessionId()))
                .toList();
    }

    /** 404 for a session of another user too: nobody learns which session ids exist. */
    @Operation(summary = "End one of my sessions")
    @DeleteMapping("/api/me/sessions/{id}")
    public ResponseEntity<Void> revoke(@PathVariable String id, JwtAuthentication authentication) {
        RefreshSession session = refreshTokens.session(id)
                .filter(s -> s.getUsername().equals(authentication.getName()))
                .filter(s -> !s.isRevoked())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such session"));
        refreshTokens.revoke(session, RevocationReason.USER_REVOKED);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "End every session of a user (role ADMIN)")
    @PostMapping("/api/admin/users/{username}/revoke-sessions")
    public Map<String, Object> revokeAll(@PathVariable String username) {
        int revoked = refreshTokens.revokeAll(username, RevocationReason.ADMIN_REVOKED);
        return Map.of("username", username, "revokedSessions", revoked);
    }
}
