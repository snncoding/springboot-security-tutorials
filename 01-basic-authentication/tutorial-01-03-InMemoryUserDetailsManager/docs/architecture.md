# Architecture - Tutorial 01.03 InMemoryUserDetailsManager

## What changed compared to 01.02

| | 01.02 | 01.03 |
|---|---|---|
| Where users are described | `spring.security.user.*` in `application.properties` | `UserConfig`, a `@Bean` method in Java |
| Who creates the `InMemoryUserDetailsManager` | Spring Boot (`UserDetailsServiceAutoConfiguration`) | we do |
| Number of users | exactly one | as many as we like: alice, bob, carol |
| Account flags (enabled, locked, ...) | always true | settable per user (carol is disabled) |
| Authorization rules (`SecurityConfig`) | permitAll, hasRole, authenticated | unchanged |

```mermaid
flowchart TB
    UC["UserConfig<br/>@Bean userDetailsService()"] --> IM["InMemoryUserDetailsManager<br/>alice, bob, carol"]
    IM -. "is a" .-> UDS["UserDetailsService<br/>loadUserByUsername"]
    IM -. "is a" .-> UDM["UserDetailsManager<br/>create, update, delete, changePassword"]
    BOOT["UserDetailsServiceAutoConfiguration"] -. "backs off: a UserDetailsService bean exists" .-> X["no user from spring.security.user.*"]
    BAF["BasicAuthenticationFilter"] --> PM["ProviderManager"]
    PM --> DAO["DaoAuthenticationProvider"]
    DAO --> UDS
    AUC["AdminUserController"] --> UDM
```

## Components

| Component | Written by | Role |
|---|---|---|
| `UserConfig` | us | Defines the three users with the `User` builder and returns an `InMemoryUserDetailsManager`. |
| `InMemoryUserDetailsManager` | Spring Security | Stores the users in a `HashMap` keyed by lower-case user name. |
| `DaoAuthenticationProvider` | Spring Security (wired by Boot) | Loads the user, checks the account flags, compares the password. |
| `SecurityConfig` | us | Same authorization rules as 01.02. |
| `AccessController` | us | Same four endpoints as 01.02. |
| `AdminUserController` | us | `GET /api/admin/users/{username}`: reads the user store through `UserDetailsManager`. |
| `SecurityEventsConfig`, `SecurityEventLogger` | us | Log each authentication result (now with the reason, for example `DisabledException`). |

## The users

| User | Password | Roles | Flags | Result of a login |
|---|---|---|---|---|
| alice | `alice-password` | USER | all true | authenticated |
| bob | `bob-password` | USER, ADMIN | all true | authenticated |
| carol | `carol-password` | USER | `disabled(true)` | 401, `DisabledException` |

## Authorization rules (first match wins)

| Matcher | Rule | Anonymous | alice | bob | carol |
|---|---|---|---|---|---|
| `/api/public/**` | `permitAll()` | 200 | 200 | 200 | 401 |
| `/api/admin/**` | `hasRole("ADMIN")` | 401 | 403 | **200** | 401 |
| `/api/user/**` | `hasRole("USER")` | 401 | 200 | 200 | 401 |
| anything else | `authenticated()` | 401 | 200 | 200 | 401 |

carol gets 401 everywhere: her login fails in phase 1, so the rules are never consulted.
