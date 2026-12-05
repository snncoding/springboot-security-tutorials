# Architecture - Tutorial 01.04 PasswordEncoder

## What changed compared to 01.03

| | 01.03 | 01.04 |
|---|---|---|
| Stored password | `{noop}bob-password` (plain text) | `{bcrypt}$2a$10$...` (BCrypt hash) |
| Who compares the password | `DaoAuthenticationProvider` with the default encoder | `DaoAuthenticationProvider` with our `PasswordEncoder` bean |
| Plain-text passwords in code, jar and memory | yes | no (except dave's legacy entry until his first login) |
| Old formats | not relevant | still accepted, upgraded to BCrypt at login |
| Users, roles, flags, access rules | alice, bob, carol | unchanged, plus dave (legacy password) |

```mermaid
flowchart TB
    PC["PasswordConfig<br/>@Bean passwordEncoder()"] --> DPE["DelegatingPasswordEncoder<br/>default id: bcrypt"]
    DPE --> BC["BCryptPasswordEncoder<br/>{bcrypt}"]
    DPE --> NO["NoOpPasswordEncoder<br/>{noop}"]
    DPE --> OT["Pbkdf2, SCrypt, Argon2 ...<br/>{pbkdf2} {scrypt} {argon2}"]
    UC["UserConfig<br/>BCrypt hashes, dave {noop}"] --> IM["InMemoryUserDetailsManager"]
    BAF["BasicAuthenticationFilter"] --> PM["ProviderManager"]
    PM --> DAO["DaoAuthenticationProvider"]
    DAO -- "loadUserByUsername" --> IM
    DAO -- "matches / upgradeEncoding / encode" --> DPE
    DAO -- "updatePassword (upgrade)" --> IM
    TOOL["EncodePasswordRunner<br/>profile encode-password"] --> DPE
```

## Components

| Component | Written by | Role |
|---|---|---|
| `PasswordConfig` | us | Declares the one `PasswordEncoder`: `PasswordEncoderFactories.createDelegatingPasswordEncoder()`. |
| `UserConfig` | us | The four users; alice, bob and carol with BCrypt hashes, dave with a legacy `{noop}` password. |
| `DelegatingPasswordEncoder` | Spring Security | Reads the `{id}` prefix and delegates; encodes new passwords with BCrypt. |
| `DaoAuthenticationProvider` | Spring Security (wired by Boot) | Loads the user, checks flags, calls `matches`, and upgrades old hashes through `UserDetailsPasswordService`. |
| `InMemoryUserDetailsManager` | Spring Security | User store; also a `UserDetailsPasswordService`, so it can save upgraded hashes. |
| `EncodePasswordRunner` | us | Offline tool: prints `{bcrypt}` hashes for the given passwords and stops. |
| `AdminUserController` | us | Shows the storage format (`bcrypt`, `noop`) of a user's password, never the hash. |
| `SecurityConfig`, `AccessController`, events | us | Unchanged from 01.03. |

## The users

| User | Password | Stored as | Roles | Result of a login |
|---|---|---|---|---|
| alice | alice-password | `{bcrypt}$2a$10$...` | USER | 200 / 403 on admin pages |
| bob | bob-password | `{bcrypt}$2a$10$...` | USER, ADMIN | 200 everywhere |
| carol | carol-password | `{bcrypt}$2a$10$...` | USER (disabled) | 401 |
| dave | dave-password | `{noop}dave-password`, then `{bcrypt}...` | USER | 200; first success upgrades the hash |

## Creating a hash

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=encode-password -Dspring-boot.run.arguments=bob-password
# bob-password -> {bcrypt}$2a$10$...
```
