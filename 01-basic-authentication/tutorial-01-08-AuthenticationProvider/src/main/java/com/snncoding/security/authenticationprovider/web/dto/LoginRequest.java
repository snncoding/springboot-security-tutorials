package com.snncoding.security.authenticationprovider.web.dto;

/**
 * JSON body of POST /api/auth/login.
 *
 * @param username the user name, for example "alice"
 * @param password the raw password; it is only held for the duration of the request
 */
public record LoginRequest(String username, String password) {

    /** Never print the password, not even by accident in a log line. */
    @Override
    public String toString() {
        return "LoginRequest[username=" + username + ", password=[PROTECTED]]";
    }
}
