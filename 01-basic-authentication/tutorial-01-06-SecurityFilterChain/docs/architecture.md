# Architecture - Tutorial 01.06 SecurityFilterChain

## What changed compared to 01.05

| | 01.05 | 01.06 |
|---|---|---|
| Security filter chains | one, for every request | two: `apiSecurityFilterChain` (`@Order(1)`, `/api/**`) and `webSecurityFilterChain` (`@Order(2)`, any request) |
| Login for `/api/**` | HTTP Basic, realm `Bookshop API` | unchanged |
| Login for web pages | none (Basic only) | form login at `/login`, logout at `/logout` |
| HTTP session | none (`STATELESS`) | API chain: none. Web chain: `IF_REQUIRED` (default) |
| New endpoints | | `GET /`, `GET /account` (web), `GET /api/partner/report`, `GET /api/admin/filter-chains` |
| Users | alice, bob, carol, erin | + partner (`ROLE_PARTNER`) |

## How a request finds its chain

```mermaid
flowchart TB
    R["Request"] --> FCP["FilterChainProxy<br/>(springSecurityFilterChain)"]
    FCP --> M1{"Chain 1 @Order(1)<br/>matches /api/** ?"}
    M1 -- "yes" --> API["API chain, 13 filters<br/>BasicAuthenticationFilter, STATELESS"]
    M1 -- "no" --> M2{"Chain 2 @Order(2)<br/>any request"}
    M2 --> WEB["Web chain, 15 filters<br/>UsernamePasswordAuthenticationFilter,<br/>login and logout pages, session"]
    API --> DS["DispatcherServlet"]
    WEB --> DS
```

`FilterChainProxy` asks the chains in order and stops at the first match. Only that chain's
filters run. A chain that matches any request must come last; otherwise Spring Security refuses
to start with `UnreachableFilterChainException`.

## The two chains

| | API chain | Web chain |
|---|---|---|
| `securityMatcher` | `/api/**` | none (any request) |
| Login | `BasicAuthenticationFilter` | `UsernamePasswordAuthenticationFilter` + generated login page |
| Missing login | 401 + `WWW-Authenticate: Basic realm="Bookshop API"` | 302 to `/login` |
| Session | `STATELESS`: never created, never read | created at login and for the request cache |
| Filters | 13 | 15 |

## Components

| Class | Role |
|---|---|
| `SecurityConfig` | Declares both `SecurityFilterChain` beans with `@Order` and `securityMatcher`. |
| `UserConfig` | One `InMemoryUserDetailsManager` shared by both chains; new user `partner`. |
| `PasswordConfig` | The `DelegatingPasswordEncoder` of 01.04. |
| `WebController` | `/` (public) and `/account` (form login), plain text. |
| `PartnerController` | `/api/partner/report`, role `PARTNER`. |
| `FilterChainController` | `/api/admin/filter-chains`: lists the chains in order with their filters (bob only). |
| `AccessController`, `AdminUserController` | Unchanged API endpoints. |
| `SecurityEventsConfig`, `SecurityEventLogger` | One log line per authentication and per denial, for both chains. |

## Error pages

A 401 or 403 from the API chain is written with `sendError`, which forwards to `/error`. `/error`
does not start with `/api`, so the forwarded request is matched by the **web** chain, where it is
`permitAll()`. That is why the web chain keeps the `/error` rule.
