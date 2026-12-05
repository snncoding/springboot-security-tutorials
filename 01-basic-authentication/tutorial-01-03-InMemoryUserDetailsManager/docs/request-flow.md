# Request Flow - Tutorial 01.03 InMemoryUserDetailsManager

## 1. bob calls the admin report (200)

```mermaid
sequenceDiagram
    participant C as curl
    participant B as BasicAuthenticationFilter
    participant D as DaoAuthenticationProvider
    participant U as InMemoryUserDetailsManager
    participant A as AuthorizationFilter
    C->>B: GET /api/admin/report, Basic bob
    B->>D: authenticate(bob, bob-password)
    D->>U: loadUserByUsername("bob")
    U-->>D: copy of bob, ROLE_USER + ROLE_ADMIN
    D->>D: flags ok, {noop} password matches
    D-->>B: authenticated + FACTOR_PASSWORD
    B->>A: next filters
    A->>A: hasRole("ADMIN")? yes
    A-->>C: 200 Admin report
```

## 2. carol (disabled) logs in with the correct password (401)

```mermaid
sequenceDiagram
    participant C as curl
    participant B as BasicAuthenticationFilter
    participant D as DaoAuthenticationProvider
    participant U as InMemoryUserDetailsManager
    C->>B: GET /api/hello, Basic carol
    B->>D: authenticate(carol, carol-password)
    D->>U: loadUserByUsername("carol")
    U-->>D: carol, enabled = false
    D->>D: pre-authentication checks: disabled
    D-->>B: DisabledException
    Note over B: AuthenticationFailureDisabledEvent
    B-->>C: 401 + WWW-Authenticate (password never compared)
```

The account flags are checked BEFORE the password. A wrong password for carol therefore also
ends in `DisabledException`.

## 3. Unknown user mallory (401)

`loadUserByUsername("mallory")` throws `UsernameNotFoundException`. `DaoAuthenticationProvider`
hides it behind a `BadCredentialsException` (`hideUserNotFoundExceptions = true`), so the client and
the event look exactly like a wrong password. The response does not reveal which user names exist.

## 4. bob reads the user store (200 / 404)

`AdminUserController` asks `UserDetailsManager.userExists(username)` first. Unknown name: 404.
Known name: `loadUserByUsername` returns a copy, and the controller returns everything except the password.

> Calling `loadUserByUsername` without the check would let a `UsernameNotFoundException` escape the
> controller. It is an `AuthenticationException`, so `ExceptionTranslationFilter` would turn it into
> 401 + `WWW-Authenticate`, although bob is perfectly authenticated.

## Status codes at a glance

| Situation | Exception | Status |
|---|---|---|
| unknown user | `UsernameNotFoundException`, hidden as `BadCredentialsException` | 401 |
| known user, wrong password | `BadCredentialsException` | 401 |
| disabled user (any password) | `DisabledException` | 401 |
| locked user (any password) | `LockedException` | 401 |
| valid login, missing role | `AccessDeniedException` | 403 |
| valid login, rule satisfied | none | 200 |
