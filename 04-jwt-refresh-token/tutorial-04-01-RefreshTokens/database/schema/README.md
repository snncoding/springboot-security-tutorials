# Database Schema - Tutorial 04.01

Since module 02 the users live in a database. H2 runs as a file in the project folder
(`./data/bookshop.mv.db`, created on the first start; delete the folder to start again).
Flyway creates the schema from `src/main/resources/db/migration`; Hibernate only validates it
(`spring.jpa.hibernate.ddl-auto=validate`).

**Module 04 adds three tables.** An access token is still never stored (module 03). A refresh token is: it only
means something while its row exists, and only its SHA-256 hash is stored. Revoked access tokens are remembered
by their `jti` until they expire.

| Script | Tables | Used by |
|---|---|---|
| `V1__create_users.sql` | `app_user`, `app_user_authority` | `JpaUserDetailsService` at login and at every refresh |
| `V2__seed_users.sql` | rows for alice, bob, carol, dave, erin, frank, gina | the examples, tests and Postman |
| `V3__create_refresh_tokens.sql` | `refresh_session`, `refresh_token` | `RefreshTokenService` (04.02 to 04.05) |
| `V4__create_access_token_denylist.sql` | `access_token_denylist` | `AccessTokenDenylist` (04.06) |

```mermaid
erDiagram
    APP_USER ||--o{ APP_USER_AUTHORITY : has
    APP_USER ||--o{ REFRESH_SESSION : "logs in on"
    REFRESH_SESSION ||--|{ REFRESH_TOKEN : "rotates through"
    APP_USER {
        bigint id PK
        varchar username UK
        varchar password "bcrypt hash"
        boolean enabled
        boolean account_locked
    }
    APP_USER_AUTHORITY {
        bigint user_id FK
        varchar authority
    }
    REFRESH_SESSION {
        varchar id PK "UUID, the sid claim"
        varchar username FK
        varchar client "User-Agent"
        timestamp created_at
        timestamp expires_at "login + 30 days"
        timestamp last_used_at
        timestamp revoked_at
        varchar revoke_reason
    }
    REFRESH_TOKEN {
        bigint id PK
        varchar session_id FK
        char token_hash UK "SHA-256, hex"
        timestamp issued_at
        timestamp expires_at "issue + 7 days"
        timestamp used_at "set by rotation"
        varchar access_token_jti
        timestamp access_token_expires_at
    }
    ACCESS_TOKEN_DENYLIST {
        varchar jti PK
        varchar username
        timestamp expires_at "the token's exp"
        varchar reason
        timestamp denied_at
    }
```

`access_token_denylist` has no foreign key on purpose: a row must survive the deletion of its session by the
cleanup job until the access token has expired.

| User | Password | Roles | Can log in? |
|---|---|---|---|
| alice | alice-password | USER | yes |
| bob | bob-password | USER, ADMIN | yes |
| carol | carol-password | USER | no, disabled |
| dave | dave-password | SUPPORT | yes |
| erin | bücher:2026 | USER | yes |
| frank | frank-password | USER | no, locked |
| gina | gina-password | USER | no, email not verified |
