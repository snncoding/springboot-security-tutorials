# Spring Boot Security Tutorials

Learn Spring Security from the basics to advanced topics, one small, runnable step at a time.
Every step is an independent Spring Boot project (Java 21, Spring Boot 4, Maven wrapper) with its own
README, PDF guide, docs, tests, Swagger UI, Postman collection and Docker setup.

## Modules

| # | Module | Steps |
|---|---|---|
| 01 | Basic Authentication | [01.01 Default Security](01-basic-authentication/tutorial-01-01-DefaultSecurity)<br>[01.02 Authentication vs Authorization](01-basic-authentication/tutorial-01-02-AuthenticationVsAuthorization)<br>[01.03 InMemoryUserDetailsManager](01-basic-authentication/tutorial-01-03-InMemoryUserDetailsManager)<br>[01.04 PasswordEncoder](01-basic-authentication/tutorial-01-04-PasswordEncoder)<br>[01.05 HTTP Basic](01-basic-authentication/tutorial-01-05-HttpBasic)<br>[01.06 SecurityFilterChain](01-basic-authentication/tutorial-01-06-SecurityFilterChain)<br>[01.07 AuthenticationManager](01-basic-authentication/tutorial-01-07-AuthenticationManager)<br>[01.08 AuthenticationProvider](01-basic-authentication/tutorial-01-08-AuthenticationProvider)<br>[01.09 CompleteApp](01-basic-authentication/tutorial-01-09-CompleteApp)  |
| 02 | Form Login Authentication | [02.01 Form Login](02-form-login-authentication/tutorial-02-01-FormLogin)<br>(the whole module in one step: default login, custom login page, success and failure handlers, logout, remember-me, JPA users, database authentication, registration, password reset, account verification, CSRF in form login, complete app) |
| 03 | JWT Authentication | [03.01 JWT Authentication](03-jwt-authentication/tutorial-03-01-JwtAuthentication)<br>(the whole module in one step: JWT fundamentals, claims, token generation, validation, authentication API, JWT filter, SecurityContext integration, expiration, error handling, CSRF and CORS, complete app) |
| 04 | JWT Refresh Token | [04.01 Refresh Tokens](04-jwt-refresh-token/tutorial-04-01-RefreshTokens)<br>(the whole module in one step: refresh fundamentals, persistence, rotation, revocation, logout, blacklist, complete app) |
| 05 | Role Based Authorization | coming soon |
| 06 | Permission Based Authorization | coming soon |
| 07 | Method Level Security | coming soon |
| 08 | OAuth2 Login | coming soon |
| 09 | OAuth2 Resource Server | coming soon |
| 10 | OAuth2 Authorization Server | coming soon |
| 11 | Session Management | coming soon |
| 12 | Account Protection | coming soon |
| 13 | Multi-Factor Authentication | coming soon |
| 14 | Multi-Tenant Security | coming soon |
| 15 | CSRF Protection | coming soon |
| 16 | CORS Configuration | coming soon |
| 17 | XSS Protection | coming soon |
| 18 | SQL Injection Prevention | coming soon |
| 19 | Enterprise Security Demo | coming soon |
| 20 | Spring Security Internals | coming soon |
| 21 | OWASP Top 10 | coming soon |
| 22 | Security Testing | coming soon |
| 23 | Security Headers | coming soon |
| 24 | Passwordless Authentication | coming soon |
| 25 | LDAP Authentication | coming soon |
| 26 | SAML 2.0 Login | coming soon |
| 27 | Reactive Security | coming soon |
| 28 | API Keys and Service-to-Service Security | coming soon |
| 29 | Security Auditing and Observability | coming soon |
| 30 | Secrets and Key Management | coming soon |

## Running a step

```bash
cd 01-basic-authentication/tutorial-01-01-DefaultSecurity
./mvnw spring-boot:run      # Windows: mvnw.cmd spring-boot:run
./mvnw test
```
