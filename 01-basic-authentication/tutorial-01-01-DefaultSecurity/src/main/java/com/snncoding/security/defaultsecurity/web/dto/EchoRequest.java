package com.snncoding.security.defaultsecurity.web.dto;

/**
 * JSON body accepted by POST /api/echo.
 */
public record EchoRequest(String text) {
}
