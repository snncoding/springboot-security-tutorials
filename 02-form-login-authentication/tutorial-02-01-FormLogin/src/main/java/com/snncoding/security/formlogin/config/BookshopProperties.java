package com.snncoding.security.formlogin.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The bookshop's own settings ({@code bookshop.*} in application.properties).
 *
 * @param baseUrl                   the public address of the website. The links in the mails are built from it,
 *                                  never from the Host header of the request (Chapter 10, mistake 7).
 * @param verificationTokenValidity how long the link of the verification mail works (02.11)
 * @param passwordResetTokenValidity how long the link of the password reset mail works (02.10)
 * @param rememberMeValidity        how long a remembered browser stays logged in (02.06)
 */
@ConfigurationProperties("bookshop")
public record BookshopProperties(String baseUrl,
                                 Duration verificationTokenValidity,
                                 Duration passwordResetTokenValidity,
                                 Duration rememberMeValidity) {
}
