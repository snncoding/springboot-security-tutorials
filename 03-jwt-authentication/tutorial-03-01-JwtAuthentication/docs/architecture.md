# Architecture - Tutorial 03.01 JWT Authentication

Tutorial 03.01 is module 03 (JWT) in one project. It merges the planned steps JWT Fundamentals, Claims,
Token Generation, Validation, Authentication API, JWT Filter, SecurityContext Integration, Expiration,
Error Handling, CSRF and CORS for Stateless APIs, and Complete App into one application: the bookshop's API
for the mobile app and the single-page application.

## What changed compared to 02.01

| | 02.01 | 03.01 |
|---|---|---|
| Who uses it | people in a browser, server-rendered pages | apps: a mobile app, a single-page application, scripts |
| Login | `POST /login` form, redirect | `POST /api/auth/login` with JSON, answer is a token |
| Proof on later requests | `JSESSIONID` cookie, context in the session | `Authorization: Bearer <JWT>`, verified on every request |
| Server state per user | an `HttpSession` | none (`SessionCreationPolicy.STATELESS`) |
| Who reads the credentials | `UsernamePasswordAuthenticationFilter` | `JwtAuthenticationFilter` (ours, a `OncePerRequestFilter`) |
| Refusals | redirect to `/login`, access-denied page | 401 / 403 problem+json with `WWW-Authenticate: Bearer` (RFC 6750) |
| CSRF | on, `_csrf` in every form | off: no cookie authenticates a request |
| CORS | not needed (same origin) | on, for the SPA at `http://localhost:5173` |
| Users | H2, JPA, Flyway | the same table, read only at login |

## The application

```mermaid
flowchart TB
    C["Client: mobile app, SPA, curl"] --> CORS["CorsFilter<br/>preflight answered first"]
    CORS --> JF["JwtAuthenticationFilter<br/>Authorization: Bearer ..."]
    JF --> V["AccessTokenVerifier<br/>NimbusJwtDecoder + validators"]
    JF --> SC["SecurityContext<br/>JwtAuthentication, this request only"]
    SC --> AZ["AuthorizationFilter<br/>hasRole, hasAnyRole"]
    AZ --> MVC["Controllers"]
    MVC --> LOGIN["AuthController<br/>POST /api/auth/login"]
    LOGIN --> AM["AuthenticationManager<br/>DaoAuthenticationProvider"]
    AM --> UDS["JpaUserDetailsService"]
    UDS --> DB[("H2: app_user,<br/>app_user_authority")]
    LOGIN --> ATS["AccessTokenService<br/>NimbusJwtEncoder, HS256"]
    JF -. "invalid token" .-> EP["JwtAuthenticationEntryPoint<br/>401 problem+json"]
    AZ -. "no token / wrong role" .-> EP
    AZ -. "wrong role" .-> ADH["ProblemDetailsAccessDeniedHandler<br/>403 problem+json"]
```

## Packages

| Package | Classes | Purpose |
|---|---|---|
| `config` | `SecurityConfig`, `AuthenticationConfig`, `CorsConfig`, `CorsProperties`, `PasswordConfig`, `ClockConfig`, `OpenApiConfig` | the filter chain and its collaborators |
| `token` | `JwtConfig`, `JwtProperties`, `AccessTokenService`, `AccessToken`, `AccessTokenVerifier`, `InvalidAccessTokenException`, `JwtInspector`, `BookshopClaims` | everything about the JWT: key, signing, verification, claims |
| `security` | `JwtAuthenticationFilter`, `JwtAuthentication`, `JpaUserDetailsService`, `Roles` | how a token becomes an authenticated request |
| `errors` | `JwtAuthenticationEntryPoint`, `ProblemDetailsAccessDeniedHandler`, `ProblemResponses` | every 401 and 403 |
| `events` | `SecurityEventLogger`, `SecurityEventsConfig` | one log line per login and refusal |
| `user` | `UserAccount`, `UserAccountRepository` | the users table |
| `shop` | `BookshopService`, `Book`, `Order` | the business data, in memory |
| `web` | `AuthController`, `MeController`, `ShopController`, `JwtDecodeController`, `dto/*` | the REST endpoints |

## Endpoints

| Method and path | Who | Step |
|---|---|---|
| `POST /api/auth/login` | everybody | 03.05 |
| `POST /api/public/jwt/decode` | everybody (decodes, never verifies) | 03.01 |
| `GET /api/public/books` | everybody | |
| `GET /api/me`, `/api/me/claims`, `/api/me/name` | any valid token | 03.02, 03.07 |
| `GET`, `POST /api/orders` | role USER | 03.10 |
| `GET /api/support/tickets` | role SUPPORT or ADMIN | |
| `GET /api/admin/users` | role ADMIN | |
