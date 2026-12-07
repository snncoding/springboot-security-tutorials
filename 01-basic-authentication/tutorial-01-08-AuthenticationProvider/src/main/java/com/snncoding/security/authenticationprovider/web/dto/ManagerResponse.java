package com.snncoding.security.authenticationprovider.web.dto;

import java.util.List;

/**
 * One AuthenticationManager as it exists at runtime.
 *
 * @param id               class name and identity, for example "ProviderManager@1b2c3d": the same id means
 *                         the same object
 * @param providers        the AuthenticationProviders the ProviderManager asks, in order, with the user
 *                         store a DaoAuthenticationProvider reads
 * @param eraseCredentials true when the password is removed from the result after a successful login
 * @param eventPublisher   the class that publishes success and failure events
 * @param parent           the manager asked when no provider of this one could decide, or null
 */
public record ManagerResponse(String id, List<String> providers, Boolean eraseCredentials,
                              String eventPublisher, ManagerResponse parent) {
}
