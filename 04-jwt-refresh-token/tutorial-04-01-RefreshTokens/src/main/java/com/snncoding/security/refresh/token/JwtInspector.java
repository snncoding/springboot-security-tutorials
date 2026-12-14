package com.snncoding.security.refresh.token;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * 03.01 JWT Fundamentals: takes a JWT apart, WITHOUT checking anything.
 * <p>
 * A JWT is three Base64URL strings joined by dots. The first two are plain JSON: anybody can decode them, no key
 * is needed. This class does exactly what an attacker, a browser extension or jwt.io can do with a token. It
 * exists to show that the payload is readable by everyone, and that "decoded" is not "verified".
 * <p>
 * Never use its result for a security decision. {@link AccessTokenVerifier} is the only class that may say
 * "this token is genuine".
 */
@Component
public class JwtInspector {

    private static final TypeReference<Map<String, Object>> JSON_OBJECT = new TypeReference<>() {
    };

    private final JsonMapper jsonMapper;

    public JwtInspector(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    /** The parts of a token. */
    public record Parts(Map<String, Object> header, Map<String, Object> payload, int signatureBytes) {
    }

    /**
     * @throws IllegalArgumentException when the text is not three Base64URL parts with JSON in the first two
     */
    public Parts inspect(String token) {
        if (token == null) {
            throw new IllegalArgumentException("No token");
        }
        // -1: keep an empty last part. An unsigned token ("alg": "none") ends with a dot.
        String[] parts = token.trim().split("\\.", -1);
        if (parts.length != 3) {
            throw new IllegalArgumentException("A JWT has three parts separated by dots, this one has "
                    + parts.length);
        }
        try {
            return new Parts(json(parts[0]), json(parts[1]), Base64.getUrlDecoder().decode(parts[2]).length);
        }
        catch (IllegalArgumentException | JacksonException ex) {
            throw new IllegalArgumentException("Not a JWT: the parts are not Base64URL-encoded JSON", ex);
        }
    }

    private Map<String, Object> json(String base64Url) {
        String json = new String(Base64.getUrlDecoder().decode(base64Url), StandardCharsets.UTF_8);
        return jsonMapper.readValue(json, JSON_OBJECT);
    }
}
