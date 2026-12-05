# Request Flow - Tutorial 01.05 HTTP Basic

## 1. Without credentials: the challenge

```mermaid
sequenceDiagram
    participant C as Client
    participant B as BasicAuthenticationFilter
    participant A as AuthorizationFilter
    participant X as ExceptionTranslationFilter
    participant E as BasicAuthenticationEntryPoint
    C->>B: GET /api/hello (no Authorization header)
    B->>A: nothing to do, continue as anonymous
    A-->>X: AccessDeniedException (anonymous)
    X->>E: commence(...)
    E-->>C: 401, WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
```

## 2. With credentials: one login per request

```mermaid
sequenceDiagram
    participant C as Client
    participant B as BasicAuthenticationFilter
    participant P as ProviderManager
    participant A as AuthorizationFilter
    C->>B: GET /api/hello, Authorization: Basic Ym9iOmJvYi1wYXNzd29yZA==
    B->>B: decode Base64 as UTF-8, split at first ':' -> bob / bob-password
    B->>P: authenticate(bob, bob-password)
    P-->>B: authenticated (BCrypt check, about 80 ms)
    B->>A: SecurityContext for this request only
    A-->>C: 200, no Set-Cookie
```

The next request repeats every step: nothing is stored on the server.

## 3. Outcomes

| Request | Result | Why |
|---|---|---|
| no header | 401 + challenge | anonymous caller denied |
| `X-Requested-With: XMLHttpRequest`, no header | 401, no challenge | scripts handle the 401 themselves |
| `Basic` + right credentials | 200 | login per request |
| `basic` (lower case) | 200 | the scheme is case-insensitive |
| password with `:` | 200 | split at the first colon only |
| `Basic !!!` or no colon | 401 + challenge | the header cannot be decoded; no login attempt, no event |
| `Bearer ...` | ignored | not a Basic header: anonymous |
| wrong password, disabled user | 401 + challenge | authentication failure |
| authenticated, missing role | 403, no challenge | authorization failure |
