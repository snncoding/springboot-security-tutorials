# Request Flow - Tutorial 01.08 AuthenticationProvider

## A valid API key

```mermaid
sequenceDiagram
    participant S as Report script
    participant AF as AuthenticationFilter
    participant CV as ApiKeyAuthenticationConverter
    participant PM as ProviderManager
    participant DAO as DaoAuthenticationProvider
    participant AK as ApiKeyAuthenticationProvider
    participant KS as ApiKeyStore
    participant AZ as AuthorizationFilter
    S->>AF: GET /api/partner/report, X-API-Key: bks_reports_...
    AF->>CV: convert(request)
    CV-->>AF: ApiKeyAuthenticationToken (unauthenticated, name bks_...8036)
    AF->>PM: authenticate(token)
    PM->>DAO: supports(ApiKeyAuthenticationToken)? no
    PM->>AK: supports(ApiKeyAuthenticationToken)? yes
    AK->>KS: findByKey(key): SHA-256 lookup
    KS-->>AK: ApiClient partner-reports
    AK-->>PM: ApiKeyAuthenticationToken (authenticated, ROLE_PARTNER)
    PM->>PM: erase credentials, publish success event
    PM-->>AF: result
    AF->>AF: SecurityContext for this request only
    AF->>AZ: continue the chain (no-op success handler)
    AZ-->>S: 200 Partner report
```

## A rejected key

```mermaid
sequenceDiagram
    participant S as Script
    participant AF as AuthenticationFilter
    participant PM as ProviderManager
    participant AK as ApiKeyAuthenticationProvider
    S->>AF: X-API-Key: bks_reports_2025... (revoked)
    AF->>PM: authenticate(token)
    PM->>AK: authenticate(token)
    AK-->>PM: DisabledException
    PM->>PM: publish AuthenticationFailureDisabledEvent (name bks_...e5f6)
    PM-->>AF: DisabledException
    AF-->>S: 401, empty body, no WWW-Authenticate
```

Unknown key: `BadCredentialsException`. A key in another format (`sk_live_...`): our provider returns
null, no other provider supports the token, so the `ProviderManager` throws `ProviderNotFoundException`.
All three give the same 401; only the log tells them apart.

## No key

The converter returns null and `AuthenticationFilter` passes the request on untouched. HTTP Basic
then works exactly as in 01.07; without a Basic header the request is anonymous and the API chain
answers 401 with `WWW-Authenticate: Basic realm="Bookshop API"`.

## Web chain

The web chain has no `AuthenticationFilter`: an `X-API-Key` header on `/account` is ignored and the
browser is redirected to `/login`.
