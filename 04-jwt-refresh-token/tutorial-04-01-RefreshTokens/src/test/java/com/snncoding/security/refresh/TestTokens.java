package com.snncoding.security.refresh;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Hand-made tokens, built with Nimbus directly, the way an attacker or a buggy client would build them.
 * <p>
 * The application's own tokens come from {@code AccessTokenService}. These are for the refusals of 03.04:
 * another key, another algorithm, no signature, a changed payload, wrong or missing claims.
 */
public final class TestTokens {

    /** The test key of application-test.properties. */
    public static final byte[] TEST_SECRET = Base64.getDecoder()
            .decode("dGVzdC1vbmx5LXNlY3JldC0wMy0wMS1hdC1sZWFzdC0zMi1ieXRlcy1sb25n");

    /** Another key of the same length: a token signed with it must be refused. */
    public static final byte[] OTHER_SECRET = "an-attackers-own-secret-of-32-bytes-or-more".getBytes(StandardCharsets.UTF_8);

    public static final String ISSUER = "http://localhost:8080";
    public static final String AUDIENCE = "bookshop-clients";

    private TestTokens() {
    }

    /** The claims our server would write, valid for 15 minutes from {@code now}. Change them with the operator. */
    public static JWTClaimsSet claims(String user, List<String> roles, Instant now,
                                      UnaryOperator<JWTClaimsSet.Builder> change) {
        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .subject(user)
                .audience(AUDIENCE)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(900)))
                .jwtID(UUID.randomUUID().toString())
                .claim("roles", roles);
        return change.apply(builder).build();
    }

    public static String hs256(byte[] secret, JWTClaimsSet claims) {
        return sign(JWSAlgorithm.HS256, secret, claims);
    }

    public static String sign(JWSAlgorithm algorithm, byte[] secret, JWTClaimsSet claims) {
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(algorithm).type(JOSEObjectType.JWT).build(), claims);
            jwt.sign(new MACSigner(secret));
            return jwt.serialize();
        }
        catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** An RS256 token signed with a fresh RSA key pair: a different algorithm family altogether. */
    public static String rs256(JWTClaimsSet claims) {
        try {
            RSAKey key = new RSAKeyGenerator(2048).generate();
            SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).build(), claims);
            jwt.sign(new RSASSASigner(key));
            return jwt.serialize();
        }
        catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** {@code "alg": "none"}: header and payload, an empty signature. */
    public static String unsigned(JWTClaimsSet claims) {
        return new PlainJWT(claims).serialize();
    }

    /** Replaces the payload of a signed token and keeps the old signature: what a tampering client does. */
    public static String withPayload(String token, String payloadJson) {
        String[] parts = token.split("\\.");
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        return parts[0] + "." + payload + "." + parts[2];
    }

    /** The decoded payload of a token, as JSON text. */
    public static String payloadJson(String token) {
        return new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
    }
}
