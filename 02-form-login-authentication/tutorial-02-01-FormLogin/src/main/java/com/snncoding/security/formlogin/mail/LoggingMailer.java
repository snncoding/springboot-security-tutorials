package com.snncoding.security.formlogin.mail;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The tutorial's "mail server": every mail is written to the log, so you can copy the link from the console.
 * The last mails are also kept in memory for the tests.
 * <p>
 * Never do this in production: the links in these mails are as good as a password, and logs are read by many
 * people and tools.
 */
@Component
public class LoggingMailer implements Mailer {

    private static final Logger log = LoggerFactory.getLogger(LoggingMailer.class);
    private static final int KEEP = 50;

    private final Clock clock;
    private final List<MailMessage> outbox = new ArrayList<>();

    public LoggingMailer(Clock clock) {
        this.clock = clock;
    }

    @Override
    public synchronized void send(String to, String subject, String body) {
        log.info("MAIL to={} subject=\"{}\"\n{}", to, subject, body);
        outbox.add(new MailMessage(to, subject, body, clock.instant()));
        if (outbox.size() > KEEP) {
            outbox.removeFirst();
        }
    }

    /** All kept mails, oldest first. */
    public synchronized List<MailMessage> sent() {
        return List.copyOf(outbox);
    }

    /** The newest mail to this address, if any. */
    public synchronized Optional<MailMessage> lastTo(String to) {
        return outbox.reversed().stream().filter(mail -> mail.to().equalsIgnoreCase(to)).findFirst();
    }

    public synchronized void clear() {
        outbox.clear();
    }
}
