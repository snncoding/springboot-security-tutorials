# Architecture - Tutorial 01.05 HTTP Basic

## What changed compared to 01.04

| | 01.04 | 01.05 |
|---|---|---|
| Login mechanisms | HTTP Basic and form login | HTTP Basic only |
| Answer to an anonymous request | browser: redirect to `/login`; API client: 401 | always 401 with `WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"` |
| Realm | `Realm` (default) | `Bookshop API` |
| HTTP session | created when a request is saved for the login redirect | none: `SessionCreationPolicy.STATELESS` |
| Users | alice, bob, carol, dave (legacy) | alice, bob, carol, erin (`bücher:2026`) |
| Password storage | BCrypt via `DelegatingPasswordEncoder` | unchanged |

```mermaid
flowchart TB
    C["Client<br/>Authorization: Basic base64(user:password)"] --> BAF["BasicAuthenticationFilter"]
    BAF --> CONV["BasicAuthenticationConverter<br/>Base64 decode, UTF-8, split at first ':'"]
    CONV -- "malformed" --> EP["BasicAuthenticationEntryPoint<br/>401 + WWW-Authenticate"]
    CONV -- "username, password" --> PM["ProviderManager"]
    PM --> DAO["DaoAuthenticationProvider"]
    DAO --> IM["InMemoryUserDetailsManager"]
    DAO --> PE["DelegatingPasswordEncoder (BCrypt)"]
    DAO -- "failure" --> EP
    DAO -- "success" --> SC["SecurityContext for this request only"]
    SC --> AF["AuthorizationFilter"]
    AF -- "anonymous and denied" --> ETF["ExceptionTranslationFilter"] --> EP
    AF -- "authenticated and denied" --> E403["403"]
```

## Components

| Component | Written by | Role |
|---|---|---|
| `SecurityConfig` | us | HTTP Basic only, realm name, stateless sessions, access rules |
| `UserConfig` | us | four users with BCrypt hashes |
| `PasswordConfig` | us | the `DelegatingPasswordEncoder` bean |
| `BasicAuthenticationFilter` | Spring Security | reads the `Authorization` header and starts the login |
| `BasicAuthenticationConverter` | Spring Security | decodes and splits the header |
| `BasicAuthenticationEntryPoint` | Spring Security | writes the challenge (`WWW-Authenticate`) |
| `DelegatingAuthenticationEntryPoint` | Spring Security | chooses: 401 without challenge for `X-Requested-With: XMLHttpRequest`, the Basic challenge otherwise |
| `ExceptionTranslationFilter` | Spring Security | calls the entry point when an anonymous caller is denied |

## Design decisions

- **HTTP Basic only.** This is an API. Removing form login makes every 401 a proper Basic challenge.
- **A realm name.** Browsers show it in their dialog; clients can tell protected areas apart.
- **Stateless.** Every request carries its credentials anyway; a session would only add a cookie to steal.
- **TLS outside the application.** The header is readable Base64. In production a load balancer or
  reverse proxy terminates HTTPS in front of the application (module 30 covers certificates).
