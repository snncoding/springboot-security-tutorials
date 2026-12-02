# Request Flow - Tutorial 01.01 Default Security

## 1. Request without credentials (API client)

```mermaid
sequenceDiagram
    participant C as curl / Postman
    participant F as Security filters
    participant A as AuthorizationFilter
    participant E as ExceptionTranslationFilter
    C->>F: GET /api/hello (no Authorization header)
    F->>F: BasicAuthenticationFilter finds no header, does nothing
    F->>F: AnonymousAuthenticationFilter sets an anonymous user
    F->>A: is the user authenticated?
    A-->>E: AccessDeniedException (anonymous)
    E-->>C: 401 + WWW-Authenticate: Basic realm="Realm"
```

## 2. Request with HTTP Basic credentials

```mermaid
sequenceDiagram
    participant C as curl / Postman
    participant B as BasicAuthenticationFilter
    participant M as AuthenticationManager
    participant U as InMemoryUserDetailsManager
    participant A as AuthorizationFilter
    participant H as HelloController
    C->>B: GET /api/hello, Authorization: Basic dXNlcjo8cGFzc3dvcmQ+
    B->>M: authenticate(user, password)
    M->>U: loadUserByUsername("user")
    U-->>M: user, {noop}<generated password>
    M-->>B: authenticated
    B->>B: store Authentication in SecurityContextHolder
    B->>A: continue
    A->>H: authenticated, allowed
    H-->>C: 200 {"message":"Hello, you are authenticated!"}
```

Wrong password or unknown user: the `AuthenticationManager` throws `BadCredentialsException`,
and `BasicAuthenticationFilter` answers `401` directly.

## 3. Browser request

```mermaid
sequenceDiagram
    participant B as Browser
    participant S as Security filters
    B->>S: GET /api/hello, Accept: text/html
    S-->>B: 302 Location: /login (request saved in the session)
    B->>S: GET /login
    S-->>B: 200 generated login page (DefaultLoginPageGeneratingFilter)
    B->>S: POST /login username, password, _csrf
    S-->>B: 302 back to /api/hello (session now authenticated)
```

`ExceptionTranslationFilter` chooses the entry point by looking at the request:
a browser that accepts `text/html` is redirected to `/login`, other clients get `401` with
`WWW-Authenticate: Basic`.

## 4. POST without a CSRF token

```mermaid
sequenceDiagram
    participant C as curl / Postman
    participant X as CsrfFilter
    participant E as /error (protected)
    C->>X: POST /api/echo, valid Basic credentials, no CSRF token
    X-->>X: no token: AccessDeniedHandler sends 403
    X->>E: container forwards the 403 to /error
    E-->>C: 401 (the forwarded request is not authenticated and /error is protected)
```

`CsrfFilter` runs before `BasicAuthenticationFilter`, so the request is rejected before the
credentials are even checked. MockMvc shows the original `403`; a real server shows `401`
because of the `/error` forward. CSRF is explained in 02.12 and in module 15 (CSRF Protection).
