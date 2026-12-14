package com.snncoding.security.refresh.token;

import com.snncoding.security.refresh.denylist.AccessTokenDenylist;
import com.snncoding.security.refresh.token.InvalidAccessTokenException.Reason;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.stereotype.Service;

/**
 * 03.04 Validation: the one door every incoming token goes through.
 * <p>
 * The {@link JwtDecoder} (see {@link JwtConfig}) does the work: parse, check the algorithm, check the signature,
 * run the validators. This class translates its exceptions into one exception of ours, with a reason the client
 * may see ({@link Reason}) and a detail only the log sees.
 * <p>
 * 04.06 Blacklist: one more check, AFTER the signature and the claims: is the token's {@code jti} on the
 * denylist? Last, so that a forged or expired token never costs a database query.
 */
@Service
public class AccessTokenVerifier {

    private final JwtDecoder decoder;
    private final AccessTokenDenylist denylist;

    public AccessTokenVerifier(JwtDecoder decoder, AccessTokenDenylist denylist) {
        this.decoder = decoder;
        this.denylist = denylist;
    }

    /**
     * @return the verified token: signature correct, not expired, issued by us, for our clients, not revoked
     * @throws InvalidAccessTokenException for every token that is not all of that
     */
    public Jwt verify(String token) {
        Jwt jwt = decode(token);
        if (denylist.isDenied(jwt.getId())) {
            throw new InvalidAccessTokenException(Reason.REVOKED, "jti " + jwt.getId() + " is on the denylist", null);
        }
        return jwt;
    }

    private Jwt decode(String token) {
        try {
            return decoder.decode(token);
        }
        catch (JwtValidationException ex) {
            // The signature was correct, but a claim was not: expired, wrong issuer, wrong audience, ...
            Reason reason = isExpired(ex) ? Reason.EXPIRED : Reason.INVALID;
            throw new InvalidAccessTokenException(reason, ex.getMessage(), ex);
        }
        catch (JwtException ex) {
            // Not a JWT, not signed, wrong algorithm, wrong signature.
            throw new InvalidAccessTokenException(Reason.INVALID, ex.getMessage(), ex);
        }
    }

    /** JwtTimestampValidator describes an expired token as "Jwt expired at ...". */
    static boolean isExpired(JwtValidationException ex) {
        return ex.getErrors().stream()
                .map(OAuth2Error::getDescription)
                .anyMatch(description -> description != null && description.startsWith("Jwt expired"));
    }
}
