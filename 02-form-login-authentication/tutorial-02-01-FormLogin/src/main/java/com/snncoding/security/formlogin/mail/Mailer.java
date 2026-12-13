package com.snncoding.security.formlogin.mail;

/**
 * Sends mails to users: the verification link (02.11), the password reset link (02.10), and notices.
 * <p>
 * An interface, so the flows do not know HOW a mail travels. The tutorial writes mails to the log
 * ({@link LoggingMailer}); production uses an SMTP server or a mail service (Chapter 11).
 */
public interface Mailer {

    void send(String to, String subject, String body);
}
