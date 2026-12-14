package com.snncoding.security.refresh.auth;

import com.snncoding.security.refresh.session.InvalidRefreshTokenException;
import com.snncoding.security.refresh.session.InvalidRefreshTokenException.Reason;
import com.snncoding.security.refresh.session.IssuedRefreshToken;
import com.snncoding.security.refresh.session.RefreshSession;
import com.snncoding.security.refresh.session.RefreshTokenService;
import com.snncoding.security.refresh.session.RevocationReason;
import com.snncoding.security.refresh.session.RotatedRefreshToken;
import com.snncoding.security.refresh.token.AccessToken;
import com.snncoding.security.refresh.token.AccessTokenService;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The token lifecycle in one place: login, refresh, logout.
 * <ul>
 *   <li>04.01: a login returns an access token AND a refresh token.</li>
 *   <li>04.01 and 04.03: a refresh exchanges the refresh token for a new pair. The user is loaded again, so a
 *       disabled account stops here and changed roles appear in the new access token (04.04).</li>
 *   <li>04.05: logout ends the session of a refresh token; logout everywhere ends all of the user's.</li>
 * </ul>
 */
@Service
@Transactional(noRollbackFor = InvalidRefreshTokenException.class)
public class TokenPairService {

    private static final Logger log = LoggerFactory.getLogger(TokenPairService.class);

    private final AccessTokenService accessTokens;
    private final RefreshTokenService refreshTokens;
    private final UserDetailsService users;
    private final AccountStatusUserDetailsChecker accountStatus = new AccountStatusUserDetailsChecker();

    public TokenPairService(AccessTokenService accessTokens, RefreshTokenService refreshTokens,
                            UserDetailsService users) {
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
        this.users = users;
    }

    /** 04.01: after a successful password check, start a session and issue the first pair. */
    public TokenPair login(Authentication authentication, String client) {
        RefreshSession session = refreshTokens.startSession(authentication.getName(), client);
        return issuePair(authentication, session);
    }

    /**
     * 04.01 and 04.03: exchange a refresh token for a new access token and a new refresh token.
     *
     * @throws InvalidRefreshTokenException for every refresh token that cannot be exchanged
     */
    public TokenPair refresh(String refreshToken) {
        RotatedRefreshToken rotated = refreshTokens.exchange(refreshToken);
        RefreshSession session = rotated.session();

        // 04.04: the token is fine, but is the ACCOUNT still fine? The password is not checked again,
        // the account flags and the roles are.
        UserDetails user;
        try {
            user = users.loadUserByUsername(session.getUsername());
            accountStatus.check(user);
        }
        catch (UsernameNotFoundException | AccountStatusException ex) {
            refreshTokens.revoke(session, RevocationReason.ACCOUNT_DISABLED);
            log.info("REFRESH refused: reason={} user={} sid={} detail={}", Reason.ACCOUNT_DISABLED,
                    session.getUsername(), session.getId(), ex.getClass().getSimpleName());
            throw new InvalidRefreshTokenException(Reason.ACCOUNT_DISABLED, ex.getMessage());
        }

        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                user.getUsername(), null, user.getAuthorities());
        TokenPair pair = issuePair(authentication, session);
        log.info("REFRESH rotated: user={} sid={} new access jti={}", session.getUsername(), session.getId(),
                pair.accessToken().tokenId());
        return pair;
    }

    /**
     * 04.05 Logout: ends the session of this refresh token. Like RFC 7009 (token revocation): an unknown or
     * already revoked token is not an error, the result is the same: this token does not work any more.
     *
     * @param username when the request also carried a valid access token: the session must be this user's
     * @return true if a session was ended now
     */
    public boolean logout(String refreshToken, String username) {
        Optional<RefreshSession> session = refreshTokens.sessionOf(refreshToken)
                .filter(s -> username == null || s.getUsername().equals(username))
                .filter(s -> !s.isRevoked());
        session.ifPresent(s -> refreshTokens.revoke(s, RevocationReason.LOGOUT));
        log.info("LOGOUT: user={} sid={}", session.map(RefreshSession::getUsername).orElse("-"),
                session.map(RefreshSession::getId).orElse("-"));
        return session.isPresent();
    }

    /** 04.05 Logout everywhere: every session of the user, and with them every access token they hold. */
    public int logoutEverywhere(String username) {
        int ended = refreshTokens.revokeAll(username, RevocationReason.LOGOUT_ALL);
        log.info("LOGOUT everywhere: user={} sessions={}", username, ended);
        return ended;
    }

    private TokenPair issuePair(Authentication authentication, RefreshSession session) {
        AccessToken access = accessTokens.issue(authentication, session.getId());
        IssuedRefreshToken refresh = refreshTokens.issue(session, access);
        return new TokenPair(access, refresh);
    }
}
