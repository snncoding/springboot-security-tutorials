# Architecture - Tutorial 01.08 AuthenticationProvider

## What changed compared to 01.07

| | 01.07 | 01.08 |
|---|---|---|
| Providers of the AuthenticationManager bean | `DaoAuthenticationProvider` | `DaoAuthenticationProvider`, then our `ApiKeyAuthenticationProvider` |
| Login filters of the API chain | `BasicAuthenticationFilter` | `AuthenticationFilter` (API key, asked first), then `BasicAuthenticationFilter` |
| How the partner's script logs in | user name and password (HTTP Basic) | API key in the `X-API-Key` header; the password still works during the migration |
| Web chain | people-only manager, passwords only | unchanged: the key is not even read there |
| New classes | | `ApiKeyAuthenticationToken`, `ApiKeyAuthenticationConverter`, `ApiKeyAuthenticationProvider`, `ApiKeyStore`, `ApiClient`, `ApiKeyConfig` |
| API keys | | `partner-reports` (active, `PARTNER`), `partner-reports-2025` (revoked), stored as SHA-256 hashes |

## The API chain after 01.08

```mermaid
flowchart TB
    R["Request to /api/**"] --> AF["AuthenticationFilter<br/>ApiKeyAuthenticationConverter reads X-API-Key"]
    AF -- "no header" --> BF["BasicAuthenticationFilter<br/>reads Authorization: Basic"]
    AF -- "header: ApiKeyAuthenticationToken" --> PM["AuthenticationManager bean<br/>ProviderManager"]
    BF -- "UsernamePasswordAuthenticationToken" --> PM
    LC["LoginController<br/>POST /api/auth/login"] --> PM
    PM --> DAO["DaoAuthenticationProvider<br/>supports: UsernamePasswordAuthenticationToken"]
    PM --> AK["ApiKeyAuthenticationProvider<br/>supports: ApiKeyAuthenticationToken"]
    DAO --> U["InMemoryUserDetailsManager"]
    AK --> KS["ApiKeyStore<br/>SHA-256 hashes"]
```

The `ProviderManager` picks the provider by the class of the token: a `UsernamePasswordAuthenticationToken`
is never shown to the API key provider, and an `ApiKeyAuthenticationToken` never to the
`DaoAuthenticationProvider`.

## The three answers of a provider

```mermaid
flowchart TB
    K["ApiKeyAuthenticationProvider.authenticate(token)"] --> P{"key starts with bks_?"}
    P -- "no" --> N["return null<br/>next provider, or ProviderNotFoundException"]
    P -- "yes" --> F{"hash in ApiKeyStore?"}
    F -- "no" --> B["BadCredentialsException"]
    F -- "yes" --> V{"revoked?"}
    V -- "yes" --> D["DisabledException"]
    V -- "no" --> OK["new ApiKeyAuthenticationToken<br/>principal = client, ROLE_PARTNER"]
```

## Components

| Class | Role |
|---|---|
| `ApiKeyAuthenticationToken` | New. The `Authentication` for a key: unauthenticated (masked key as name, key as credentials) and authenticated (client id, roles, no key). |
| `ApiKeyAuthenticationConverter` | New. Reads `X-API-Key`; no header means null, so the request goes on to HTTP Basic. |
| `ApiKeyAuthenticationProvider` | New. `supports` only API key tokens; `authenticate` returns a token, throws, or returns null for keys that are not ours. Not a bean. |
| `ApiKeyStore`, `ApiClient` | New. The clients and the SHA-256 hashes of their keys. |
| `ApiKeyConfig` | New. Publishes the `ApiKeyStore` bean with two clients. |
| `AuthenticationConfig` | The bean's `ProviderManager` gets a second provider. The web chain's manager is unchanged. |
| `SecurityConfig` | The API chain adds an `AuthenticationFilter` before `BasicAuthenticationFilter`; its success handler lets the request continue. |
| `AuthenticationManagerInspector` | Also reports the `AuthenticationFilter` and describes the API key provider. |
| `OpenApiConfig` | Swagger UI's *Authorize* also offers the `X-API-Key` header. |
| other classes | Unchanged from 01.07. |
