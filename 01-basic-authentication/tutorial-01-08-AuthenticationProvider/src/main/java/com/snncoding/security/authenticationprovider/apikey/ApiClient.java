package com.snncoding.security.authenticationprovider.apikey;

import java.util.List;

/**
 * New in 01.08: a program that calls the API with a key, as the {@link ApiKeyStore} keeps it.
 *
 * @param clientId the name of the client: becomes the principal name after a successful check
 * @param keyHash  the SHA-256 hash of the key, in hex. The key itself is never stored.
 * @param roles    the roles the client gets, without the ROLE_ prefix
 * @param revoked  true when the key was withdrawn: it is known, but no longer accepted
 */
public record ApiClient(String clientId, String keyHash, List<String> roles, boolean revoked) {
}
