# Request Flow - Tutorial 01.04 PasswordEncoder

## 1. bob logs in with a BCrypt hash (200)

```mermaid
sequenceDiagram
    participant C as curl
    participant B as BasicAuthenticationFilter
    participant D as DaoAuthenticationProvider
    participant U as InMemoryUserDetailsManager
    participant E as DelegatingPasswordEncoder
    C->>B: GET /api/admin/report, Basic bob
    B->>D: authenticate(bob, bob-password)
    D->>U: loadUserByUsername("bob")
    U-->>D: bob, {bcrypt}$2a$10$...
    D->>E: matches("bob-password", "{bcrypt}$2a$10$...")
    E->>E: prefix bcrypt: BCrypt with salt and cost from the hash
    E-->>D: true
    D->>E: upgradeEncoding(...)? no
    D-->>B: authenticated + FACTOR_PASSWORD
    B-->>C: next filters, 200 Admin report
```

## 2. dave logs in with a legacy password (200, upgrade)

```mermaid
sequenceDiagram
    participant C as curl
    participant D as DaoAuthenticationProvider
    participant U as InMemoryUserDetailsManager
    participant E as DelegatingPasswordEncoder
    C->>D: dave / dave-password
    D->>U: loadUserByUsername("dave")
    U-->>D: dave, {noop}dave-password
    D->>E: matches -> true (NoOp)
    D->>E: upgradeEncoding("{noop}...")? yes
    D->>E: encode("dave-password")
    E-->>D: {bcrypt}$2a$10$...
    D->>U: updatePassword(dave, {bcrypt}...)
    D-->>C: 200
```

## 3. Failures (all 401)

| Caller | What happens inside | Event |
|---|---|---|
| `alice:wrong` | BCrypt compare fails | `BadCredentialsException` |
| `dave:wrong` | NoOp compare fails, no upgrade | `BadCredentialsException` |
| `carol:carol-password` | disabled flag checked before the password | `DisabledException` |
| `mallory:secret` | user not found, a dummy BCrypt compare still runs (same time as a real one) | `BadCredentialsException` |
