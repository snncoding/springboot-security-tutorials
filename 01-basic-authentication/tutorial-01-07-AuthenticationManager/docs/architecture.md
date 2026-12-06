# Architecture - Tutorial 01.07 AuthenticationManager

## What changed compared to 01.06

| | 01.06 | 01.07 |
|---|---|---|
| AuthenticationManager | built by Spring Security, not a bean: one small `ProviderManager` per chain, whose parent is a global `ProviderManager` | two, built in `AuthenticationConfig`: the bean (all users) for the API chain and the login endpoint, and a people-only manager for the web chain |
| Who calls the manager | `BasicAuthenticationFilter` (API chain), `UsernamePasswordAuthenticationFilter` (web chain) | the same two filters, plus our own `LoginController` |
| New endpoints | | `POST /api/auth/login` (public), `GET /api/admin/authentication-manager` (bob) |
| CSRF in the API chain | on (only `GET` endpoints) | on, except for `POST /api/auth/login` |
| Users | alice, bob, carol, erin, partner | + frank (locked); partner can no longer use the login page |

## Before: the managers Spring Security builds by itself (01.06)

```mermaid
flowchart TB
    B1["BasicAuthenticationFilter<br/>API chain"] --> L1["ProviderManager (local)<br/>AnonymousAuthenticationProvider"]
    F2["UsernamePasswordAuthenticationFilter<br/>web chain"] --> L2["ProviderManager (local)<br/>AnonymousAuthenticationProvider"]
    L1 -- "parent" --> G["ProviderManager (global)<br/>DaoAuthenticationProvider"]
    L2 -- "parent" --> G
    G --> U["InMemoryUserDetailsManager"]
```

## After: a manager per chain, chosen by us (01.07)

```mermaid
flowchart TB
    B1["BasicAuthenticationFilter<br/>API chain"] --> PM["AuthenticationManager bean<br/>ProviderManager"]
    LC["LoginController<br/>POST /api/auth/login"] --> PM
    F2["UsernamePasswordAuthenticationFilter<br/>web chain"] --> WM["web chain's ProviderManager<br/>(not a bean)"]
    PM --> DAO["DaoAuthenticationProvider"]
    WM --> DAO2["DaoAuthenticationProvider"]
    DAO --> U["InMemoryUserDetailsManager"]
    DAO2 --> PO["PeopleOnlyUserDetailsService<br/>hides ROLE_PARTNER accounts"]
    PO --> U
```

Publishing the bean alone is not enough: a chain keeps building its own manager until it calls
`http.authenticationManager(...)`. Both managers get the same password encoder, password upgrade
service and event publisher.

## Components

| Class | Role |
|---|---|
| `AuthenticationConfig` | New. Builds the `ProviderManager` bean (all users) and the web chain's manager (people only): each a `DaoAuthenticationProvider` with the password encoder and the password upgrade service, plus the event publisher. |
| `PeopleOnlyUserDetailsService` | New. The user store without technical accounts; not a bean. |
| `SecurityConfig` | The API chain uses the bean, the web chain its own manager; `POST /api/auth/login` is `permitAll()` and skips CSRF. |
| `LoginController` | New. `POST /api/auth/login`: builds an unauthenticated `UsernamePasswordAuthenticationToken`, calls `authenticate`, maps every `AuthenticationException` to the same 401. |
| `AuthenticationManagerInspector` | New. Reads which manager each login filter uses (learning tool, reads private fields). |
| `AuthenticationManagerController` | New. `GET /api/admin/authentication-manager` for bob. |
| `UserConfig` | New user frank, locked. |
| `SecurityEventLogger` | Unchanged; now also logs the attempts of the login endpoint. |
| other classes | Unchanged from 01.06. |
