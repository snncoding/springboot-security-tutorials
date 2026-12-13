# Request Flow - Tutorial 02.01 Form Login

## A login with the form

```mermaid
flowchart TB
    G["GET /account (anonymous)"] --> ETF["ExceptionTranslationFilter<br/>saves the request in the session"]
    ETF --> EP["LoginUrlAuthenticationEntryPoint<br/>302 /login"]
    EP --> LP["GET /login<br/>LoginPageController + login.html<br/>hidden _csrf field"]
    LP --> P["POST /login<br/>username, password, _csrf, remember-me"]
    P --> CS["CsrfFilter<br/>token wrong: 403"]
    CS --> UPF["UsernamePasswordAuthenticationFilter"]
    UPF --> PM["ProviderManager -> DaoAuthenticationProvider<br/>JpaUserDetailsService + PasswordEncoder"]
    PM -- "exception" --> FH["LoginFailureHandler<br/>log reason, 302 /login?error"]
    PM -- "success" --> SS["session fixation: new session id<br/>new CSRF token, context saved in session"]
    SS --> RMS["RememberMeServices.loginSuccess<br/>cookie + persistent_logins row"]
    RMS --> SH["LoginSuccessHandler<br/>last login, 302 /account?continue"]
```

## A remembered browser

```mermaid
flowchart TB
    R["GET /account<br/>cookie remember-me, no session"] --> SCHF["SecurityContextHolderFilter<br/>no context in a session"]
    SCHF --> RMF["RememberMeAuthenticationFilter"]
    RMF --> PT["PersistentTokenBasedRememberMeServices<br/>series found? token equal? not expired?"]
    PT -- "token differs" --> THEFT["CookieTheftException<br/>all rows of the user deleted"]
    PT -- "ok" --> NEW["new token: cookie and row updated<br/>RememberMeAuthenticationToken"]
    NEW --> AZ["AuthorizationFilter<br/>authenticated(): yes<br/>fullyAuthenticated(): no"]
```

## Logout

`POST /logout` with `_csrf` -> `LogoutFilter` -> `SecurityContextLogoutHandler` (session invalidated, context
cleared), `CookieClearingLogoutHandler` (JSESSIONID), `PersistentTokenBasedRememberMeServices` (row deleted,
cookie cleared), `CsrfLogoutHandler` (token removed) -> `LogoutSuccessEvent` -> 302 `/login?logout`.

## Registration, verification, password reset

```mermaid
flowchart TB
    REG["POST /register"] --> V["Bean Validation"] --> RS["RegistrationService<br/>hash password, email_verified=false"]
    RS --> TOK["AccountTokenService.issue<br/>32 random bytes, SHA-256 stored"]
    TOK --> MAIL["Mailer: link /verify?token=..."]
    MAIL --> VER["GET /verify?token<br/>consume: email_verified=true"]
    FP["POST /password/forgot"] --> TOK2["token RESET_PASSWORD, 30 min"] --> MAIL2["Mailer: link /password/reset?token=..."]
    MAIL2 --> RP["POST /password/reset<br/>new hash, token spent,<br/>remember-me rows deleted"]
```
