# Database Schema - Tutorial 02.01

New in module 02: the users live in a database. H2 runs as a file in the project folder
(`./data/bookshop.mv.db`, created on the first start; delete the folder to start again).
Flyway creates the schema from `src/main/resources/db/migration`; Hibernate only validates it
(`spring.jpa.hibernate.ddl-auto=validate`).

| Script | Tables | Tutorial step |
|---|---|---|
| `V1__create_users.sql` | `app_user`, `app_user_authority` | 02.07 JPA Users |
| `V2__create_account_tokens.sql` | `account_token` | 02.10 Password Reset, 02.11 Account Verification |
| `V3__create_persistent_logins.sql` | `persistent_logins` | 02.06 Remember Me |
| `V4__seed_users.sql` | rows for alice, bob, carol, dave, erin, frank, gina | 02.07 |

```mermaid
erDiagram
    APP_USER ||--o{ APP_USER_AUTHORITY : has
    APP_USER ||--o{ ACCOUNT_TOKEN : receives
    APP_USER {
        bigint id PK
        varchar username UK
        varchar email UK
        varchar password "bcrypt hash"
        boolean enabled
        boolean account_locked
        boolean email_verified
        timestamp created_at
        timestamp last_login_at
    }
    APP_USER_AUTHORITY {
        bigint user_id FK
        varchar authority "ROLE_USER, ROLE_ADMIN, ROLE_SUPPORT"
    }
    ACCOUNT_TOKEN {
        bigint id PK
        varchar token_hash UK "SHA-256 of the token"
        varchar purpose "VERIFY_EMAIL or RESET_PASSWORD"
        bigint user_id FK
        timestamp expires_at
        timestamp used_at
    }
    PERSISTENT_LOGINS {
        varchar series PK
        varchar username
        varchar token
        timestamp last_used
    }
```

`persistent_logins` has no foreign key: its layout is the one `JdbcTokenRepositoryImpl` expects. It is linked to
`app_user` by the user name.

Seed users (passwords `<name>-password`, erin: `bücher:2026`): alice (USER), bob (USER, ADMIN), dave (SUPPORT),
erin (USER), carol (disabled), frank (locked), gina (registered, email not verified).
