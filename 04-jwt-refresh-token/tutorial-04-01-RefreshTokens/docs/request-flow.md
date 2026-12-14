# Request Flow - Tutorial 04.01 Refresh Tokens

## 1. Login: password in, two tokens out

```mermaid
flowchart TB
    A["POST /api/auth/login<br/>{username, password}"] --> B["AuthenticationManager<br/>password and account flags"]
    B -- "wrong" --> F["401 Invalid username or password."]
    B -- "ok" --> S["RefreshTokenService.startSession<br/>refresh_session row, 30 days"]
    S --> AT["AccessTokenService.issue<br/>JWT with sid, 15 minutes"]
    AT --> RT["RefreshTokenService.issue<br/>32 random bytes; SHA-256 stored"]
    RT --> OK["200 {access_token, expires_in: 900,<br/>refresh_token, refresh_token_expires_in: 604800}"]
```

## 2. Refresh: one refresh token in, a new pair out

```mermaid
flowchart TB
    R["POST /api/auth/refresh<br/>{refresh_token}"] --> H["hash, look up refresh_token"]
    H -- "not found" --> X["400 invalid_grant"]
    H --> REV{"session revoked?"}
    REV -- "yes" --> X
    REV -- "no" --> USED{"token used before?"}
    USED -- "yes" --> REUSE["REUSE: revoke the session,<br/>deny its access tokens"] --> X
    USED -- "no" --> EXP{"session over 30 days<br/>or token over 7 days?"}
    EXP -- "yes" --> X
    EXP -- "no" --> MARK["mark used (atomic update)"]
    MARK -- "lost the race" --> REUSE
    MARK --> USER{"account enabled<br/>and not locked?"}
    USER -- "no" --> DIS["revoke: ACCOUNT_DISABLED"] --> X
    USER -- "yes" --> NEW["new access token (current roles, same sid)<br/>new refresh token (same session)"]
    NEW --> OK["200 new pair"]
```

## 3. Every API request: signature, claims, then the denylist

```mermaid
flowchart TB
    Q["GET /api/orders<br/>Authorization: Bearer eyJ..."] --> JF["JwtAuthenticationFilter"]
    JF --> D{"NimbusJwtDecoder:<br/>alg, signature, exp, iss, aud, sub, jti"}
    D -- "refused" --> E1["401 expired / invalid"]
    D -- "ok" --> DL{"jti on the denylist?"}
    DL -- "yes" --> E2["401 The access token was revoked"]
    DL -- "no" --> SC["SecurityContext = JwtAuthentication"]
    SC --> AZ["AuthorizationFilter: hasRole(USER)"]
```

## 4. Logout and revocation

```mermaid
flowchart TB
    L["POST /api/auth/logout {refresh_token}<br/>DELETE /api/me/sessions/{id}<br/>POST /api/auth/logout-all<br/>POST /api/admin/users/{u}/revoke-sessions"] --> RS["RefreshTokenService.revoke<br/>revoked_at, revoke_reason"]
    RS --> LIVE["refresh_token rows of the session<br/>whose access token has not expired"]
    LIVE --> DENY["AccessTokenDenylist.deny(jti, exp)"]
    DENY --> R204["204 No Content<br/>(revoke-sessions: 200 with the count)"]
```
