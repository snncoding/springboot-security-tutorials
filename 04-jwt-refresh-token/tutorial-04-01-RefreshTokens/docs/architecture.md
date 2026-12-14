# Architecture - Tutorial 04.01 Refresh Tokens

Tutorial 04.01 is module 04 (Refresh Tokens) in one project. It merges the planned steps Refresh Fundamentals,
Persistence, Rotation, Revocation, Logout, Blacklist and Complete App into one application: the bookshop's API
of module 03, now with a full token lifecycle.

## What changed compared to 03.01

| | 03.01 | 04.01 |
|---|---|---|
| Login answer | one access token (15 minutes) | an access token (15 minutes) and a refresh token (7 days) |
| After 15 minutes | log in again with the password | `POST /api/auth/refresh`: a new pair, no password |
| Server state | none | `refresh_session`, `refresh_token` (hashes only), `access_token_denylist` |
| Access token claims | `iss sub aud iat exp jti roles` | the same plus `sid`, the login session |
| Logout | the client forgets the token; it keeps working until `exp` | the session is revoked, its access tokens go on the denylist |
| Disabled user / new role | noticed when the token expires | noticed at the next refresh (at most 15 minutes) |
| Stolen token | works until `exp` | a stolen refresh token is caught by rotation and reuse detection |
| Per-request cost | signature and claims | the same plus one denylist lookup by primary key |

## The application

```mermaid
flowchart TB
    C["Client: mobile app, SPA, curl"] --> CORS["CorsFilter"]
    CORS --> JF["JwtAuthenticationFilter<br/>Authorization: Bearer ..."]
    JF --> V["AccessTokenVerifier<br/>signature, claims, then denylist"]
    V --> DL["AccessTokenDenylist"]
    DL --> DDB[("access_token_denylist")]
    JF --> AZ["AuthorizationFilter"]
    AZ --> MVC["Controllers"]
    MVC --> AUTH["AuthController<br/>login, refresh, logout, logout-all"]
    MVC --> SES["SessionController<br/>my sessions, admin revoke"]
    AUTH --> AM["AuthenticationManager<br/>(login only)"]
    AUTH --> TPS["TokenPairService"]
    TPS --> ATS["AccessTokenService<br/>JWT with sid"]
    TPS --> RTS["RefreshTokenService<br/>start, issue, exchange, revoke"]
    TPS --> UDS["JpaUserDetailsService<br/>account still OK? roles?"]
    SES --> RTS
    RTS --> RDB[("refresh_session,<br/>refresh_token")]
    RTS --> DL
    JOB["TokenCleanupJob<br/>@Scheduled hourly"] --> DL
    JOB --> RTS
```

## Packages

| Package | Classes | Purpose |
|---|---|---|
| `auth` | `TokenPairService`, `TokenPair` | login, refresh, logout: the lifecycle in one place |
| `session` | `RefreshTokenService`, `RefreshSession`, `StoredRefreshToken`, `RefreshSessionRepository`, `StoredRefreshTokenRepository`, `OpaqueTokens`, `IssuedRefreshToken`, `RotatedRefreshToken`, `InvalidRefreshTokenException`, `RevocationReason`, `RefreshProperties` | refresh tokens: generation, hashing, storage, rotation, reuse detection, revocation |
| `denylist` | `AccessTokenDenylist`, `DeniedAccessToken`, `DeniedAccessTokenRepository` | revoked access tokens, by `jti`, until they expire |
| `maintenance` | `TokenCleanupJob` | deletes expired denylist rows and old sessions |
| `token` | `JwtConfig`, `JwtProperties`, `AccessTokenService`, `AccessToken`, `AccessTokenVerifier`, `InvalidAccessTokenException`, `JwtInspector`, `BookshopClaims` | the JWT (module 03), plus `sid` and the denylist check |
| `security` | `JwtAuthenticationFilter`, `JwtAuthentication`, `JpaUserDetailsService`, `Roles` | how a token becomes an authenticated request |
| `errors` | `JwtAuthenticationEntryPoint`, `ProblemDetailsAccessDeniedHandler`, `ProblemResponses` | every 401 and 403 |
| `config` | `SecurityConfig`, `AuthenticationConfig`, `CorsConfig`, `CorsProperties`, `PasswordConfig`, `ClockConfig`, `OpenApiConfig` | the filter chain and its collaborators |
| `events`, `user`, `shop` | unchanged from 03.01 | logging, users, the business data |
| `web` | `AuthController`, `SessionController`, `MeController`, `ShopController`, `JwtDecodeController`, `dto/*` | the REST endpoints |

## Endpoints

| Method and path | Who | Step |
|---|---|---|
| `POST /api/auth/login` | everybody | 03.05, 04.01 |
| `POST /api/auth/refresh` | everybody with a refresh token | 04.01, 04.03 |
| `POST /api/auth/logout` | everybody with a refresh token | 04.05 |
| `POST /api/auth/logout-all` | any valid access token | 04.05 |
| `GET /api/me/sessions` | any valid access token | 04.04 |
| `DELETE /api/me/sessions/{id}` | the owner of the session | 04.04 |
| `POST /api/admin/users/{username}/revoke-sessions` | role ADMIN | 04.04 |
| `GET /api/me`, `/api/me/claims`, `/api/me/name` | any valid access token | 03.07 |
| `GET /api/public/books`, `POST /api/public/jwt/decode` | everybody | 03.01 |
| `GET`, `POST /api/orders` | role USER | |
| `GET /api/support/tickets` | role SUPPORT or ADMIN | |
| `GET /api/admin/users` | role ADMIN | |

## Settings

| Property | Default | Step |
|---|---|---|
| `bookshop.jwt.access-token-validity` | `15m` | 03.08 |
| `bookshop.refresh.token-validity` | `7d` | 04.01 |
| `bookshop.refresh.session-max-lifetime` | `30d` | 04.03 |
| `bookshop.refresh.retention` | `7d` | 04.06 |
| `bookshop.refresh.cleanup-cron` | `0 0 * * * *` (hourly) | 04.06 |
