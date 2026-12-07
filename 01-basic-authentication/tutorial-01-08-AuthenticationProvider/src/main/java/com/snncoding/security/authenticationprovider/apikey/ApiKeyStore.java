package com.snncoding.security.authenticationprovider.apikey;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * New in 01.08: the API clients and the hashes of their keys. For API keys it plays the role the
 * {@code UserDetailsService} plays for user names: it finds the stored record, it does not decide anything.
 * <p>
 * Keys are stored as SHA-256 hashes, not BCrypt like passwords (01.04). A generated key is long and random,
 * so it cannot be guessed from its hash, and SHA-256 lets us look the key up directly by its hash.
 * BCrypt would make every API request pay for a slow hash, and it could not be looked up at all.
 * <p>
 * In memory, like the users. Module 28 (API Keys and Service-to-Service Security) stores keys in a database and
 * adds creation, rotation and expiry.
 */
public class ApiKeyStore {

    private final Map<String, ApiClient> clientsByKeyHash = new LinkedHashMap<>();

    public ApiKeyStore(List<ApiClient> clients) {
        clients.forEach(client -> clientsByKeyHash.put(client.keyHash(), client));
    }

    /** The client the key belongs to, or empty when no client has this key. */
    public Optional<ApiClient> findByKey(String key) {
        return Optional.ofNullable(clientsByKeyHash.get(sha256(key)));
    }

    /** All clients, in the order they were added. */
    public List<ApiClient> clients() {
        return List.copyOf(clientsByKeyHash.values());
    }

    /** Hex SHA-256 of the key: how a key is stored, and how it is looked up. */
    public static String sha256(String key) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java runtime supports SHA-256", e);
        }
    }
}
