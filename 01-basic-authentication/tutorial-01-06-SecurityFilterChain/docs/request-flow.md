# Request Flow - Tutorial 01.06 SecurityFilterChain

## API request: bob reads the filter chains

```mermaid
sequenceDiagram
    participant C as Client
    participant FCP as FilterChainProxy
    participant API as API chain
    participant FCC as FilterChainController
    C->>FCP: GET /api/admin/filter-chains, Basic Ym9i...
    FCP->>FCP: chain 1 matches /api/**
    FCP->>API: run the 13 filters
    API->>API: BasicAuthenticationFilter: bob, ROLE_ADMIN
    API->>FCC: hasRole ADMIN: granted
    FCC-->>C: 200, two chains, no Set-Cookie
```

## Web request: alice opens her account

```mermaid
sequenceDiagram
    participant B as Browser
    participant FCP as FilterChainProxy
    participant WEB as Web chain
    B->>FCP: GET /account
    FCP->>FCP: chain 1 does not match, chain 2 matches any request
    FCP->>WEB: run the 15 filters
    WEB-->>B: 302 Location: /login, Set-Cookie: JSESSIONID
    B->>WEB: GET /login
    WEB-->>B: login page with CSRF token
    B->>WEB: POST /login username, password, _csrf
    WEB-->>B: 302 Location: /, new JSESSIONID
    B->>WEB: GET /account, JSESSIONID
    WEB-->>B: 200 "Your account, alice."
```

## The session does not cross chains

```mermaid
sequenceDiagram
    participant B as Browser
    participant API as API chain
    B->>API: GET /api/hello, JSESSIONID of alice
    API->>API: STATELESS: the session is not read
    API-->>B: 401 + WWW-Authenticate: Basic realm="Bookshop API"
```

## Basic credentials do not cross chains either

`GET /account` with `Authorization: Basic ...` goes to the web chain. It has no
`BasicAuthenticationFilter`, so the header is never read: 302 to `/login`.
