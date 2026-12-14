# Database Schema - Tutorial 03.01

Since module 02 the users live in a database. H2 runs as a file in the project folder
(`./data/bookshop.mv.db`, created on the first start; delete the folder to start again).
Flyway creates the schema from `src/main/resources/db/migration`; Hibernate only validates it
(`spring.jpa.hibernate.ddl-auto=validate`).

**Module 03 adds no table.** An access token is never stored: the server proves that a token is genuine
by checking its signature, and reads everything it needs from the claims. Storing tokens (refresh tokens,
revocation lists) is module 04.

| Script | Tables | Used by |
|---|---|---|
| `V1__create_users.sql` | `app_user`, `app_user_authority` | `JpaUserDetailsService` at `POST /api/auth/login` |
| `V2__seed_users.sql` | rows for alice, bob, carol, dave, erin, frank, gina | the examples, tests and Postman |

```mermaid
erDiagram
    APP_USER ||--o{ APP_USER_AUTHORITY : has
    APP_USER {
        bigint id PK
        varchar username UK
        varchar email UK
        varchar password "bcrypt hash"
        boolean enabled
        boolean account_locked
        boolean email_verified
        timestamp created_at
    }
    APP_USER_AUTHORITY {
        bigint user_id FK
        varchar authority "ROLE_USER, ROLE_ADMIN, ROLE_SUPPORT"
    }
```

| User | Password | Roles | Can log in? |
|---|---|---|---|
| alice | alice-password | USER | yes |
| bob | bob-password | USER, ADMIN | yes |
| carol | carol-password | USER | no, disabled |
| dave | dave-password | SUPPORT | yes |
| erin | bücher:2026 | USER | yes |
| frank | frank-password | USER | no, locked |
| gina | gina-password | USER | no, email not verified |
