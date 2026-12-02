# Request Flow - Tutorial 01.02 Authentication vs Authorization

## 1. alice calls the admin report: authenticated, not authorized (403)

```mermaid
sequenceDiagram
    participant C as curl
    participant B as BasicAuthenticationFilter
    participant M as AuthenticationManager
    participant A as AuthorizationFilter
    participant X as ExceptionTranslationFilter
    C->>B: GET /api/admin/report, Basic alice
    B->>M: authenticate(alice, alice-password)
    M-->>B: authenticated, ROLE_USER + FACTOR_PASSWORD
    Note over B: AuthenticationSuccessEvent
    B->>A: next filters
    A->>A: hasRole("ADMIN")? no
    Note over A: AuthorizationDeniedEvent
    A-->>X: AccessDeniedException
    X->>X: caller is not anonymous
    X-->>C: 403 Forbidden (AccessDeniedHandler)
```

## 2. Anonymous call to the admin report (401, not 403)

```mermaid
sequenceDiagram
    participant C as curl
    participant N as AnonymousAuthenticationFilter
    participant A as AuthorizationFilter
    participant X as ExceptionTranslationFilter
    C->>N: GET /api/admin/report, no header
    N->>N: set anonymousUser, ROLE_ANONYMOUS
    N->>A: next filters
    A->>A: hasRole("ADMIN")? no
    A-->>X: AccessDeniedException
    X->>X: caller IS anonymous: start authentication
    X-->>C: 401 + WWW-Authenticate: Basic (entry point)
```

## 3. Wrong password on a public endpoint (401)

```mermaid
sequenceDiagram
    participant C as curl
    participant B as BasicAuthenticationFilter
    participant M as AuthenticationManager
    C->>B: GET /api/public/whoami, Basic alice:wrong
    B->>M: authenticate(alice, wrong)
    M-->>B: BadCredentialsException
    Note over B: AuthenticationFailureBadCredentialsEvent
    B-->>C: 401 (entry point called directly, AuthorizationFilter never runs)
```

## 4. Anonymous call to a public endpoint (200)

`AnonymousAuthenticationFilter` sets `anonymousUser`; `AuthorizationFilter` sees `permitAll()` and lets the
request through; `AccessController.whoAmI()` returns
`{"name":"anonymousUser","authenticated":false,"authorities":["ROLE_ANONYMOUS"],...}`.

## Status codes at a glance

| Situation | Phase that decides | Status |
|---|---|---|
| no credentials, endpoint needs a login | authorization denies an anonymous caller | 401 |
| wrong credentials, any endpoint | authentication fails | 401 |
| valid credentials, missing role | authorization denies an authenticated caller | 403 |
| valid credentials, POST without CSRF token | `CsrfFilter` (before authentication) | 403 |
| valid credentials, rule satisfied | both pass | 200 |
