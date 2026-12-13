package com.snncoding.security.formlogin;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.snncoding.security.formlogin.mail.LoggingMailer;
import com.snncoding.security.formlogin.mail.MailMessage;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.servlet.http.Cookie;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

/**
 * What every web test needs: the whole application with an in-memory database (profile "test"), MockMvc
 * running through the real security filter chain, and a few helpers for logins and mails.
 * <p>
 * {@code @Transactional}: every test runs in a transaction that is rolled back at the end, so registrations,
 * password changes and remember-me rows of one test never leak into the next.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public abstract class WebTestSupport {

    private static final Pattern TOKEN = Pattern.compile("token=([A-Za-z0-9_-]+)");

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected LoggingMailer mailer;

    @Autowired
    protected JdbcTemplate jdbc;

    @PersistenceContext
    protected EntityManager entityManager;

    @BeforeEach
    void emptyTheOutbox() {
        mailer.clear();
    }

    /** A real form login: POST /login with user name, password and a CSRF token. Returns the result. */
    protected MvcResult formLogin(String username, String password, MockHttpSession session, boolean rememberMe)
            throws Exception {
        var request = post("/login")
                .param("username", username)
                .param("password", password)
                .with(csrf());
        if (rememberMe) {
            request.param("remember-me", "on");
        }
        if (session != null) {
            request.session(session);
        }
        return mockMvc.perform(request).andReturn();
    }

    /** Logs in with the form and returns the session the browser would keep (with its new id). */
    protected MockHttpSession loginSession(String username, String password) throws Exception {
        return (MockHttpSession) formLogin(username, password, new MockHttpSession(), false)
                .getRequest().getSession(false);
    }

    /** The remember-me cookie a login with the checkbox set, or null. */
    protected static Cookie rememberMeCookie(MvcResult result) {
        return result.getResponse().getCookie("remember-me");
    }

    /** The token of the link in a mail: .../verify?token=XYZ or .../password/reset?token=XYZ. */
    protected static String tokenIn(MailMessage mail) {
        Matcher matcher = TOKEN.matcher(mail.body());
        if (!matcher.find()) {
            throw new AssertionError("No link with a token in: " + mail.body());
        }
        return matcher.group(1);
    }

    /** Moves the expiry time of every one-time token into the past (02.10, 02.11). */
    protected void expireAllTokens() {
        entityManager.flush();
        jdbc.update("update account_token set expires_at = ?", Timestamp.from(Instant.now().minusSeconds(1)));
        // Forget the entities JPA already loaded, so the next query reads the changed rows.
        entityManager.clear();
    }

    protected int rememberMeRows(String username) {
        Integer rows = jdbc.queryForObject("select count(*) from persistent_logins where username = ?",
                Integer.class, username);
        return rows == null ? 0 : rows;
    }
}
