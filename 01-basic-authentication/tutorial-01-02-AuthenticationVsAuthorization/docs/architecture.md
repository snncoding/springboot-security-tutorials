# Architecture - Tutorial 01.02 Authentication vs Authorization

## Two questions, two places in the filter chain

| Question | Name | Where it is answered | Failure |
|---|---|---|---|
| Who are you? | Authentication | `BasicAuthenticationFilter`, `UsernamePasswordAuthenticationFilter` (+ `AnonymousAuthenticationFilter` as fallback) | `401 Unauthorized` + `WWW-Authenticate` |
| What may you do? | Authorization | `AuthorizationFilter`, the last filter | `403 Forbidden` (or `401` if the caller is anonymous) |

```mermaid
flowchart TB
    R["Request"] --> H["HeaderWriterFilter, CsrfFilter, ..."]
    H --> AUTHN["AUTHENTICATION<br/>BasicAuthenticationFilter<br/>who are you?"]
    AUTHN -- "wrong credentials" --> E401["401 + WWW-Authenticate"]
    AUTHN -- "no credentials" --> ANON["AnonymousAuthenticationFilter<br/>anonymousUser, ROLE_ANONYMOUS"]
    AUTHN -- "valid credentials" --> CTX["SecurityContext<br/>alice, ROLE_USER, FACTOR_PASSWORD"]
    ANON --> ETF["ExceptionTranslationFilter"]
    CTX --> ETF
    ETF --> AUTHZ["AUTHORIZATION<br/>AuthorizationFilter<br/>what may you do?"]
    AUTHZ -- granted --> C["AccessController"]
    AUTHZ -- "denied, anonymous" --> E401b["401 via entry point"]
    AUTHZ -- "denied, authenticated" --> E403["403 via AccessDeniedHandler"]
```

## Components

| Component | Written by | Phase |
|---|---|---|
| `spring.security.user.*` in `application.properties` | us | authentication (who exists) |
| `InMemoryUserDetailsManager` | Spring Boot | authentication (loads alice) |
| `SecurityConfig` (`SecurityFilterChain` bean) | us | authorization rules + which login mechanisms exist |
| `AccessController` | us | none: it contains no security code |
| `SecurityEventsConfig` (`AuthorizationEventPublisher`) | us | makes authorization denials visible as events |
| `SecurityEventLogger` | us | logs both phases |
| `OpenApiConfig` | us | documentation only |

## Authorization rules (first match wins)

| Matcher | Rule | Anonymous | alice (ROLE_USER) |
|---|---|---|---|
| `/error` | `permitAll()` | allowed | allowed |
| `/api/public/**` | `permitAll()` | 200 | 200 |
| `/api/admin/**` | `hasRole("ADMIN")` | 401 | **403** |
| `/api/user/**` | `hasRole("USER")` | 401 | 200 |
| anything else | `authenticated()` | 401 | 200 |

## The filter chain

Same 16 filters as in 01.01. Our `SecurityFilterChain` replaces the default one, but because it enables
`httpBasic()` and `formLogin()` again, the list of filters is identical. Only the rules inside
`AuthorizationFilter` changed.
