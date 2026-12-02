# Interview Questions - Tutorial 01.01 Default Security

1. **What happens when you add `spring-boot-starter-security` to a Spring Boot web application and change nothing else?**
   Every endpoint requires authentication. Spring Boot creates a default `SecurityFilterChain` with form login and HTTP Basic, and one in-memory user named `user` with a random password printed in the log.

2. **Where does the generated password come from, and is it stable?**
   `SecurityProperties.User` generates a random UUID at startup; `UserDetailsServiceAutoConfiguration` logs it. It changes on every restart.

3. **When does Spring Boot stop creating the default user?**
   When the application defines its own `UserDetailsService`, `AuthenticationManager`, `AuthenticationProvider` (or OAuth2/SAML related beans). Setting `spring.security.user.*` keeps the default user but with your values.

4. **Why is the password stored as `{noop}...`?**
   The prefix tells `DelegatingPasswordEncoder` which encoder to use. `{noop}` means plain text. Fine for a generated development password, never for real users (tutorial 01.04).

5. **Why does a browser get a redirect to `/login` while curl gets `401`?**
   `ExceptionTranslationFilter` uses a delegating entry point: requests that accept `text/html` go to the form login entry point (redirect), others to the HTTP Basic entry point (`401` + `WWW-Authenticate`).

6. **What is `DelegatingFilterProxy` and why is it needed?**
   It is a servlet filter registered with the container that delegates to the Spring bean `springSecurityFilterChain` (`FilterChainProxy`). It connects the servlet world to Spring-managed filters.

7. **Name a few security response headers added by default.**
   `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Cache-Control: no-cache, no-store, max-age=0, must-revalidate`, `X-XSS-Protection: 0`, and `Strict-Transport-Security` over HTTPS.

8. **Why is a POST with valid Basic credentials rejected?**
   CSRF protection is on by default. `CsrfFilter` runs before authentication and rejects state-changing requests without a token.

9. **Why might that POST show `401` instead of `403` on a real server?**
   The `403` is forwarded to `/error`. Since Spring Security 6 error dispatches are also authorized, and the forwarded request is not authenticated, so the client sees `401`.

10. **Is the default configuration suitable for production?**
    No. One shared user with a log-printed plain-text password, form login and HTTP Basic together, and no endpoint rules. You replace it with your own `SecurityFilterChain` and user store.

11. **How do you see which filters are active?**
    Set `logging.level.org.springframework.security.web.DefaultSecurityFilterChain=DEBUG` (lists filters at startup) or `logging.level.org.springframework.security=TRACE` (every decision per request).

12. **Is Swagger UI protected by the default security?**
    Yes. Every path is protected, including `/swagger-ui/**` and `/v3/api-docs`. Opening them is done later with a custom `SecurityFilterChain`.
