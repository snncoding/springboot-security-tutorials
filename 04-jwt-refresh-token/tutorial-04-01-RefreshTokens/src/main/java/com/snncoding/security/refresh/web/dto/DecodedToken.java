package com.snncoding.security.refresh.web.dto;

import java.util.Map;

/**
 * 03.01: the readable parts of a JWT.
 *
 * @param header         the first part: algorithm and type
 * @param payload        the second part: the claims
 * @param signatureBytes the length of the third part. It cannot be "read": it is a MAC over the first two.
 * @param verified       always false. Decoding checks nothing.
 * @param warning        a reminder of what decoding means
 */
public record DecodedToken(Map<String, Object> header,
                           Map<String, Object> payload,
                           int signatureBytes,
                           boolean verified,
                           String warning) {
}
