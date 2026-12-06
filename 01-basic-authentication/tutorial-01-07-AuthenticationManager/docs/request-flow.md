# Request Flow - Tutorial 01.07 AuthenticationManager

## JSON login: alice

```mermaid
sequenceDiagram
    participant C as Client
    participant API as API chain
    participant LC as LoginController
    participant PM as ProviderManager
    participant DAO as DaoAuthenticationProvider
    participant UDS as InMemoryUserDetailsManager
    C->>API: POST /api/auth/login {"username":"alice","password":"..."}
    API->>API: CSRF skipped, permitAll
    API->>LC: login(request)
    LC->>PM: authenticate(unauthenticated token)
    PM->>DAO: supports(UsernamePasswordAuthenticationToken)? yes
    DAO->>UDS: loadUserByUsername("alice")
    DAO->>DAO: account flags, then password
    DAO-->>PM: authenticated token
    PM->>PM: erase credentials, publish success event
    PM-->>LC: authenticated token
    LC-->>C: 200 {"username":"alice","authenticated":true,...}
```

## JSON login: locked frank

```mermaid
sequenceDiagram
    participant C as Client
    participant LC as LoginController
    participant PM as ProviderManager
    participant DAO as DaoAuthenticationProvider
    C->>LC: POST /api/auth/login frank
    LC->>PM: authenticate(...)
    PM->>DAO: authenticate(...)
    DAO-->>PM: LockedException (flags checked before the password)
    PM->>PM: publish AuthenticationFailureLockedEvent
    PM-->>LC: LockedException
    LC-->>C: 401 problem+json "Invalid username or password."
```

## HTTP Basic: the same manager

`GET /api/hello` with `Authorization: Basic ...` goes through `BasicAuthenticationFilter`, which calls
the same `ProviderManager` bean as the login endpoint. Same rules, same events.

## Login page: the web chain's own manager

```mermaid
sequenceDiagram
    participant B as Browser
    participant UPF as UsernamePasswordAuthenticationFilter
    participant WM as web chain's ProviderManager
    participant PO as PeopleOnlyUserDetailsService
    B->>UPF: POST /login partner / partner-password
    UPF->>WM: authenticate(...)
    WM->>PO: loadUserByUsername("partner")
    PO-->>WM: UsernameNotFoundException (technical account)
    WM-->>UPF: BadCredentialsException (hidden)
    UPF-->>B: 302 Location: /login?error
```

## Not stored

The login endpoint does not put the result into the `SecurityContext` and creates no session. The
next request is anonymous again. Tutorial 01.09 shows where a login is kept; module 03 returns a token.
