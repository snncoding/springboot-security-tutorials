package com.snncoding.security.formlogin.mail;

import java.time.Instant;

/** One mail the bookshop sent. */
public record MailMessage(String to, String subject, String body, Instant sentAt) {
}
