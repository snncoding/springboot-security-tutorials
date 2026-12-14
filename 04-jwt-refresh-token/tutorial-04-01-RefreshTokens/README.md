# 04.01 - Refresh Tokens

**Spring Security From Beginner To Architect** · Module 04 Refresh Tokens · Step 1 of 1

Module 04 in one tutorial: why a short access token needs a partner, how the server stores refresh tokens safely, why every refresh token works only once, how sessions are revoked, what logout means for a stateless token, and how a denylist stops an access token before it expires. Everything joins into the bookshop's API with a complete token lifecycle.

| Material | Where |
|---|---|
| Full guide (PDF, English) | [docs/tutorial-04-01-guide.pdf](docs/tutorial-04-01-guide.pdf) |
| Full guide (PDF, Turkish) | [docs/tutorial-04-01-guide-tr.pdf](docs/tutorial-04-01-guide-tr.pdf) |
| Postman | [postman/collection.json](postman/collection.json), [postman/environment.json](postman/environment.json) |
| Extra docs | [docs/](docs/) |

Quick start (users `alice` / `alice-password` (USER), `bob` / `bob-password` (USER, ADMIN), `dave` / `dave-password` (SUPPORT), `erin` / `bücher:2026` (USER), `carol` / `carol-password` (disabled), `frank` / `frank-password` (locked), `gina` / `gina-password` (email not verified); log in with `POST http://localhost:8080/api/auth/login`, send the access token as `Authorization: Bearer <token>` and exchange the refresh token at `POST /api/auth/refresh`; the database is the file `./data/bookshop.mv.db`, delete `data/` for a fresh start):

```bash
./mvnw spring-boot:run      # Windows: mvnw.cmd spring-boot:run
./mvnw test
```

## Table of Contents

- [Part 1 · Discover](#part-1--discover)
  - [1. The Story](#1-the-story)
  - [2. What We Are Building](#2-what-we-are-building)
  - [3. See the Final Result First](#3-see-the-final-result-first)
- [Part 2 · Build](#part-2--build)
  - [4. Project Setup](#4-project-setup)
  - [5. Step-by-Step Implementation](#5-step-by-step-implementation)
  - [6. Verify the Behaviour](#6-verify-the-behaviour)
- [Part 3 · Understand](#part-3--understand)
  - [7. Core Concepts](#7-core-concepts)
  - [8. Source Code Deep Dive](#8-source-code-deep-dive)
  - [9. Spring Security Internals](#9-spring-security-internals)
- [Part 4 · Produce](#part-4--produce)
  - [10. Common Mistakes](#10-common-mistakes)
  - [11. Production Considerations](#11-production-considerations)
  - [12. Interview Preparation](#12-interview-preparation)
- [Part 5 · Practice](#part-5--practice)
  - [13. Hands-On Exercises](#13-hands-on-exercises)
  - [14. Summary](#14-summary)
  - [15. Further Reading](#15-further-reading)
  - [16. Next Tutorial](#16-next-tutorial)
- [Appendix A: Annotation Reference](#appendix-a-annotation-reference)
- [Appendix B: Class Reference](#appendix-b-class-reference)

## Part 1 · Discover

Before any code: why a 15-minute token annoys users, why a 30-day token frightens the security team, and what the finished API does instead.

## 1. The Story

### Fifteen minutes is too short, and thirty days is too long

At the end of module 03 the bookshop's API issued signed access tokens. The mobile app logs in once, sends `Authorization: Bearer ...` with every request, and the server checks the signature without asking anybody. No session, no cookie, any instance can answer. The teams were happy for about a week.

Then the complaints arrived.

- **The mobile team:** "Alice opens the app on the bus in the morning and again at lunch. Every time she has to type her password, because the token lived 15 minutes. Our ratings are falling. Can the token live 30 days?"
- **The security team:** "Absolutely not. An access token cannot be taken back. If a 30-day token leaks from a log file or a lost phone, the thief is Alice for 30 days, and there is nothing we can do."
- **Support:** "Alice called. She lost her phone and wants to be logged out there. We told her to wait 15 minutes. She was not amused."
- **Bob, the administrator:** "Erin's account was taken over. I disabled it, but the attacker kept using the API until the token expired."
- **Alice herself:** "When I press 'Log out', am I really logged out? Or does the token keep working somewhere?"

Module 03 already named the trade-off in its last chapter: a stateless token cannot be revoked, so it must be short; a short token logs people out all the time. Module 04 resolves it with a second token.

### Why the problem exists

An access token is checked by its signature alone. That is its strength: no database, no shared memory, any server can verify it in microseconds. It is also its weakness: the server has no place where it could write "this token no longer counts". Whoever holds a valid access token is let in until its `exp`.

So the lifetime of the access token is a security decision. Short is safe and annoying. Long is convenient and dangerous. You cannot have both with one token.

With two tokens you can:

- An **access token** stays short (15 minutes) and stateless. It goes to the API on every request.
- A **refresh token** lives longer (7 days, renewed on use, at most 30 days per login). It goes to exactly one endpoint, `POST /api/auth/refresh`, and returns a fresh access token. The server *looks it up* every time, so the server can refuse it at any moment.

> **An everyday analogy**
>
> A hotel gives you a key card that opens your door for one day, and a reservation at the front desk for the whole week. Every morning the card stops working, you show your reservation at the desk, and you get a new card. The door never asks the desk anything, which is why it is fast. The desk can cancel your reservation at any time, which is why it is safe. If you lose the card, a thief has one day at most. If you check out, the desk cancels the reservation and also puts the current card on a "do not open" list for the rest of the day.

### What happens if we ignore it

- **Short tokens only:** users log in many times a day. Some apps then store the password to log in silently, which is far worse than any token.
- **Long tokens only:** one leaked token is a long breach. Logout is a lie: the app forgets the token, but the token still works. A disabled account keeps working until the token expires.
- **Refresh tokens done badly:** a refresh token stored in plain text in the database, valid forever, usable again and again, is a password that never expires and that nobody typed. Stealing it once is enough forever.

### Real-world examples

- Every OAuth 2.0 provider (Google, Microsoft, GitHub, Keycloak, Okta) issues short access tokens and refresh tokens. The field names in our answer (`access_token`, `refresh_token`, `expires_in`) are theirs.
- Mobile banking apps keep you "logged in" for weeks with a refresh token, but a new access token every few minutes.
- "Where you are logged in" pages (Google, GitHub, Netflix) list your refresh sessions and let you end one.
- Auth0, Okta and Spring Authorization Server rotate refresh tokens and revoke the whole family when an old one comes back, exactly the reuse detection of Step 3.

### When NOT to use what we build here

- **Server-rendered websites.** A session cookie (module 02) already gives a long login with server-side logout. Module 11 covers sessions in depth.
- **Machine-to-machine calls.** A service that can authenticate itself at any time (client credentials, module 10) just asks for a new access token; it needs no refresh token.
- **When you have an identity provider.** In a real system the refresh token is issued by an authorization server (module 10: Spring Authorization Server, Keycloak). This tutorial builds the mechanism by hand so you understand what those products do. Do not reinvent it in production when one is available.

So the question is: *how can a token that the server never looks up be stopped early, and how can a token that the server does look up be stolen without anyone noticing?* The rest of this tutorial answers both.

## 2. What We Are Building

### Learning objectives

After this tutorial you will be able to:

- explain why an access token is short and a refresh token is long, and which job each one has;
- issue an opaque refresh token at login and exchange it for a new token pair without the password;
- store refresh tokens safely: as SHA-256 hashes, grouped in login sessions with an absolute lifetime;
- rotate refresh tokens and detect the reuse of a stolen one, revoking the whole session;
- revoke one session, all sessions of a user, and log out on one device or everywhere;
- stop an access token before its `exp` with a denylist, and keep that denylist small;
- test the whole token lifecycle with a movable clock.

### Actors

| Actor | Who | What they do in this tutorial |
| --- | --- | --- |
| alice | customer, role USER | uses the app on a phone, a laptop and a tablet; refreshes, lists and ends her sessions, logs out |
| erin | customer, role USER | her account is taken over; her sessions are revoked by an administrator |
| bob | administrator, roles USER and ADMIN | ends every session of a user |
| dave | support, role SUPPORT | logs out everywhere |
| carol, frank, gina | disabled, locked, not verified | never get any token (as in module 03) |
| mallory | attacker | steals a refresh token and tries to use it |
| the mobile app, the SPA | clients | keep both tokens, refresh before or when the access token expires |

### Endpoints

| Method and path | Who may call it | Step |
| --- | --- | --- |
| `POST /api/auth/login` | everybody; returns both tokens now | 04.01 |
| `POST /api/auth/refresh` | everybody with a refresh token (no Authorization header) | 04.01, 04.03 |
| `POST /api/auth/logout` | everybody with a refresh token | 04.05 |
| `POST /api/auth/logout-all` | any valid access token | 04.05 |
| `GET /api/me/sessions` | any valid access token | 04.04 |
| `DELETE /api/me/sessions/{id}` | the owner of the session | 04.04 |
| `POST /api/admin/users/{username}/revoke-sessions` | role ADMIN | 04.04 |
| `GET /api/me`, `/api/orders`, `/api/support/tickets`, `/api/admin/users`, `/api/public/books` | as in module 03 | 03.xx |

### Expected behaviour

- A login returns an access token (15 minutes) and a refresh token (7 days).
- A refresh returns a *new* access token and a *new* refresh token. The old refresh token is used up.
- A used refresh token that comes back ends the whole session: for the thief and for the user.
- No session lives longer than 30 days after its login, however often it is refreshed.
- Logout, "end this session" and an administrator's revocation stop the refresh token at once, and the access tokens of that session at once too.
- A disabled or locked account cannot refresh; a new role appears with the next refresh.
- A refused refresh is always `400 invalid_grant`; a revoked access token is `401` with `error_description="The access token was revoked"`.

### Where this tutorial sits

**Before:** module 03 (JWT access tokens: claims, signing, validation, the JWT filter, expiration, error handling, CSRF and CORS for a stateless API). Everything from there stays as it was. **This tutorial:** all of module 04. **Next:** module 05, Role Based Authorization, which looks closely at what the `roles` claim lets a caller do.

### The reader's view

```mermaid
flowchart TB
    APP["The app: user name and password"] --> LOGIN["POST /api/auth/login"]
    LOGIN --> PAIR["200: access_token 15 min<br/>refresh_token 7 days"]
    PAIR --> CALL["API calls with<br/>Authorization: Bearer access_token"]
    CALL --> EXP{"401 The access<br/>token expired?"}
    EXP -- "no" --> CALL
    EXP -- "yes" --> REF["POST /api/auth/refresh<br/>refresh_token"]
    REF --> OK{"Refresh token<br/>accepted?"}
    OK -- "yes: a new pair" --> CALL
    OK -- "no: 400 invalid_grant" --> APP
    CALL --> OUT["POST /api/auth/logout"]
    OUT --> APP
```

*Figure 2.1 - Reader perspective. Log in once, refresh silently, log in again only when the server says no.*

The client sees the loop of module 03 with one addition. When the access token expires, it does not go back to the login screen: it sends the refresh token and gets a new pair. Only a refused refresh (expired, revoked, reused) sends the user to the login screen.

### High-level architecture

```mermaid
flowchart TB
    APP["Mobile app"] --> API
    SPA["SPA on localhost:5173"] --> API
    API["Bookshop API<br/>stateless SecurityFilterChain"] --> AUTH["Token endpoints<br/>login, refresh, logout"]
    API --> SHOP["Shop endpoints<br/>orders, tickets, users"]
    API --> SESS["Session endpoints<br/>my sessions, admin revoke"]
    AUTH --> USERS[("Users<br/>app_user")]
    AUTH --> RT[("Refresh sessions<br/>and token hashes")]
    SESS --> RT
    API --> DL[("Access token<br/>denylist")]
    RT --> DL
```

*Figure 2.2 - High-level architecture. Two new tables behind the token endpoints, one small table in front of every request.*

The shop endpoints are unchanged from module 03. What is new sits around them: the token endpoints that issue and rotate refresh tokens, the session endpoints that end logins early, and a denylist that every request consults after its signature has been checked.

> **Checkpoint #1**
>
> **Question.** Why can the server take back a refresh token at any moment, but not an access token?
>
> **Answer.** The server looks up every refresh token in its own table when the client uses it, so deleting or marking the row is enough to refuse it. An access token is accepted on its signature alone; nothing is looked up, so there is nothing to delete. That is why the access token stays short and why Step 6 adds a small lookup (the denylist) for the few access tokens that must stop early.

## 3. See the Final Result First

Start the application (`./mvnw spring-boot:run`) and follow alice through a week. All answers below are real output of the finished project, shortened where marked.

### Log in: two tokens

```bash
curl -s -H 'Content-Type: application/json' -H 'User-Agent: BookshopApp/2.1 (Android 15)' \
     -d '{"username":"alice","password":"alice-password"}' http://localhost:8080/api/auth/login
{
  "access_token": "eyJraWQiOi...rur1Uu-vuCVgghlnDHJ08calrL5nT_93yt21-vDSmBU",
  "token_type": "Bearer",
  "expires_in": 900,
  "expires_at": "2026-12-14T14:17:44Z",
  "refresh_token": "fLg6ADGjxmmv788Sv1Z7I5lHG_yEMpJcinNxKrP5Rg4",
  "refresh_token_expires_in": 604800
}
```

The access token is the JWT of module 03 (three parts). The refresh token is 43 characters without any dots: random bytes, nothing inside. 604800 seconds are 7 days. The access token has one new claim:

```text
{"sub":"alice","aud":"bookshop-clients","roles":["USER"],"iss":"http://localhost:8080",
 "exp":1797257864,"iat":1797256964,"jti":"efc73152-4135-4bcf-a728-b15d9b8ce77d",
 "sid":"3222e08a-d25c-4875-965e-8d1d2ded5ae0"}
```

`sid` is the **session id**: the login this token belongs to.

### Refresh: a new pair, no password

```bash
curl -s -H 'Content-Type: application/json' \
     -d '{"refresh_token":"fLg6ADGjxmmv788Sv1Z7I5lHG_yEMpJcinNxKrP5Rg4"}' http://localhost:8080/api/auth/refresh
{ "access_token": "eyJraWQiOi...9oy5WLzS5T3og9DgHA7LpFiwF79ZxWriZBXqKKwBb3M", "token_type": "Bearer",
  "expires_in": 900, "refresh_token": "vknZF4DeDhuJjnYLo5wG899glfaY5pZmYTq9h0xsj2k",
  "refresh_token_expires_in": 604800, ... }
```

Both tokens are new. The `sid` inside the new access token is the same: still the same login.

### The old refresh token again: the session ends

```bash
curl -s -i -H 'Content-Type: application/json' \
     -d '{"refresh_token":"fLg6ADGjxmmv788Sv1Z7I5lHG_yEMpJcinNxKrP5Rg4"}' http://localhost:8080/api/auth/refresh
HTTP/1.1 400
Cache-Control: no-store
Content-Type: application/problem+json

{"detail":"The refresh token is invalid, expired or revoked. Log in again.",
 "instance":"/api/auth/refresh","status":400,"title":"Bad Request","error":"invalid_grant"}
```

The server log tells the real story:

```text
WARN  RefreshTokenService : REFRESH reuse detected: user=alice sid=3222e08a-... token issued at
      2026-12-14T14:02:44Z was used at 2026-12-14T14:02:44Z. Revoking the session.
INFO  AccessTokenDenylist : TOKEN denylisted: user=alice jti=efc73152-... reason=REUSE_DETECTED
INFO  AccessTokenDenylist : TOKEN denylisted: user=alice jti=3138fd90-... reason=REUSE_DETECTED
INFO  RefreshTokenService : SESSION revoked: user=alice sid=3222e08a-... reason=REUSE_DETECTED
```

A refresh token works once. When a used one comes back, somebody has a copy, so the whole session ends. Even the *new* access token from a second ago stops working:

```bash
curl -s -i http://localhost:8080/api/me -H "Authorization: Bearer eyJraWQiOi...9oy5WLzS5T3og9DgHA7LpFiwF79ZxWriZBXqKKwBb3M"
HTTP/1.1 401
WWW-Authenticate: Bearer realm="bookshop", error="invalid_token", error_description="The access token was revoked"

{"type":"about:blank","title":"Unauthorized","status":401,"detail":"The access token was revoked","instance":"/api/me"}
```

### Where am I logged in?

```bash
curl -s http://localhost:8080/api/me/sessions -H "Authorization: Bearer $LAPTOP_ACCESS"
[ { "id": "ed3573bf-9edb-407e-a536-bb4117ca46e0", "client": "Mozilla/5.0 (Windows NT 10.0)",
    "createdAt": "2026-12-14T14:02:44Z", "lastUsedAt": "2026-12-14T14:02:44Z",
    "expiresAt": "2027-01-13T14:02:44Z", "current": true },
  { "id": "9b0e...", "client": "BookshopApp/2.1 (iPadOS 19)", ..., "current": false } ]

curl -s -X DELETE http://localhost:8080/api/me/sessions/9b0e... -H "Authorization: Bearer $LAPTOP_ACCESS"
HTTP/1.1 204
```

Every login is one session. The session ends 30 days after the login (`expiresAt`). alice can end the tablet's session from the laptop: the tablet's refresh token and its access token stop at once.

### Logout really logs out

```bash
curl -s -i -H 'Content-Type: application/json' -d "{\"refresh_token\":\"$LAPTOP_REFRESH\"}" \
     http://localhost:8080/api/auth/logout
HTTP/1.1 204

curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8080/api/orders -H "Authorization: Bearer $LAPTOP_ACCESS"
401
```

In module 03 the access token would have kept working for up to 15 minutes. Now it is on the denylist until its own `exp`.

### An administrator stops a stolen account

```bash
curl -s -X POST http://localhost:8080/api/admin/users/erin/revoke-sessions -H "Authorization: Bearer $BOB"
{"username":"erin","revokedSessions":1}

curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8080/api/orders -H "Authorization: Bearer $ERIN"
401
```

### What is refused, and how

| Request | Answer |
| --- | --- |
| Refresh with an expired, unknown, revoked or reused refresh token | `400`, `"error": "invalid_grant"`, always the same text |
| The refresh token sent as `Authorization: Bearer` | `401` "The access token is invalid": it is not a JWT |
| An access token of a revoked session | `401` "The access token was revoked" |
| An expired access token | `401` "The access token expired" (module 03): time to refresh |
| alice ending erin's session | `404`: nobody learns which session ids exist |
| erin calling the admin revocation | `403` |

### The whole picture

```mermaid
flowchart TB
    L["Login"] --> P1["Pair 1<br/>access 1 + refresh 1"]
    P1 -- "refresh 1" --> P2["Pair 2<br/>refresh 1 is used up"]
    P2 -- "refresh 2" --> P3["Pair 3"]
    P1 -. "refresh 1 again" .-> R["Reuse: session revoked,<br/>access tokens denied"]
    P3 -- "logout" --> E["Session revoked,<br/>access 3 denied"]
    P3 -- "30 days after login" --> X["Session expired:<br/>log in again"]
```

*Figure 3.1 - One login session from start to end: a chain of token pairs, ended by reuse, logout or its absolute lifetime.*

This chain is the whole tutorial. Steps 1 and 2 create the first link and store it, Step 3 makes each link usable once, Steps 4 and 5 end the chain on purpose, Step 6 makes sure the access tokens of an ended chain stop too.

## Part 2 · Build

Start from the finished module 03 project and add the token lifecycle step by step. After every step the tests pass and something new can be observed.

## 4. Project Setup

### Technology stack

- Java 21, Spring Boot 4.2, Spring Security 7, Maven (wrapper included).
- Spring MVC with Jackson 3, Bean Validation, springdoc-openapi for Swagger UI.
- `spring-security-oauth2-jose` (Nimbus) for the JWT access tokens, unchanged from module 03.
- H2 as a file database, Spring Data JPA and Flyway: since module 02 for the users, **new here** for refresh sessions, refresh token hashes and the denylist.
- Spring's scheduling support (`@EnableScheduling`) for the hourly cleanup. It is part of `spring-context`: no new dependency.
- JUnit 5, MockMvc, AssertJ and spring-security-test.

### Dependencies

The `pom.xml` is the one of module 03 with a new name. **No dependency is added.** Everything module 04 needs is already there:

| Dependency | What module 04 uses from it |
| --- | --- |
| `spring-boot-starter-data-jpa` | `@Entity` for `RefreshSession`, `StoredRefreshToken`, `DeniedAccessToken`; `@Modifying @Query` for the atomic "mark used" update |
| `spring-boot-starter-flyway` | the two new scripts `V3__create_refresh_tokens.sql` and `V4__create_access_token_denylist.sql` |
| `spring-security-oauth2-jose` | the access token, now with a `sid` claim and a required `jti` |
| the JDK | `SecureRandom` for the refresh token, `MessageDigest` (SHA-256) for its hash |

> **Why no library for refresh tokens?**
>
> Spring Security has no "refresh token" feature for a hand-written login API: refresh tokens belong to OAuth 2.0, and Spring implements them in Spring Authorization Server (module 10). Building them by hand here, with the same field names and the same rules, makes module 10 easy to understand.

### Configuration

```bash
# unchanged from module 03
bookshop.jwt.access-token-validity=15m
bookshop.jwt.clock-skew=30s

# new in module 04
bookshop.refresh.token-validity=7d            # one refresh token works 7 days
bookshop.refresh.session-max-lifetime=30d     # a login ends after 30 days, however active
bookshop.refresh.retention=7d                 # ended sessions stay 7 days for logs and support
bookshop.refresh.cleanup-cron=0 0 * * * *     # the cleanup job runs every hour

logging.level.com.snncoding.security.refresh.session=INFO
logging.level.com.snncoding.security.refresh.auth=INFO
logging.level.com.snncoding.security.refresh.denylist=INFO
```

The values are bound to a record, `RefreshProperties`, as the JWT values were bound to `JwtProperties` in module 03. `7d` becomes a `Duration` of seven days.

### Folder structure

```text
tutorial-04-01-RefreshTokens/
├── pom.xml                                  changed: name and description
├── src/main/java/com/snncoding/security/refresh/
│   ├── RefreshTokensApplication.java        changed: @EnableScheduling
│   ├── auth/            TokenPairService, TokenPair                    NEW: login, refresh, logout
│   ├── session/         RefreshSession, StoredRefreshToken, ...        NEW: refresh tokens
│   │                    RefreshTokenService, OpaqueTokens, RefreshProperties,
│   │                    InvalidRefreshTokenException, RevocationReason, repositories
│   ├── denylist/        AccessTokenDenylist, DeniedAccessToken, repo   NEW: revoked access tokens
│   ├── maintenance/     TokenCleanupJob                                NEW: hourly cleanup
│   ├── token/           AccessTokenService (sid), AccessTokenVerifier (denylist),
│   │                    InvalidAccessTokenException (REVOKED), JwtConfig (jti required)   changed
│   ├── web/             AuthController (refresh, logout), SessionController (NEW),
│   │                    dto/TokenResponse (refresh_token), RefreshRequest, SessionResponse
│   ├── config/          SecurityConfig: three more paths                changed
│   └── security/, errors/, events/, user/, shop/                       as in module 03
├── src/main/resources/
│   ├── application.properties               changed: bookshop.refresh.*
│   └── db/migration/V3__create_refresh_tokens.sql, V4__create_access_token_denylist.sql   NEW
├── src/test/java/.../refresh/
│   ├── fundamentals/ persistence/ rotation/ revocation/ logout/ blacklist/ complete/    NEW
│   └── module03/        the 105 tests of module 03, still green
├── postman/  docs/  database/schema/  browser-client/                   updated
└── Dockerfile, docker-compose.yml                                       new image name
```

Folder names follow the subtopics of the module, so each test package matches one step of Chapter 5. The module 03 tests moved into `module03/`: they prove that nothing of module 03 broke.

## 5. Step-by-Step Implementation

Seven steps, one per subtopic of module 04. Start from a copy of the module 03 project with the package renamed to `com.snncoding.security.refresh`.

### Step 1 · Refresh fundamentals: two tokens, two jobs (04.01)

- **Goal:** A login returns an access token and a refresh token; `POST /api/auth/refresh` exchanges the refresh token for a new pair.
- **Why it matters:** The access token can stay short (safe) while the user stays logged in (convenient).
- **Files created:** `session/OpaqueTokens.java`, `session/RefreshProperties.java`, `auth/TokenPairService.java`, `auth/TokenPair.java`, `web/dto/RefreshRequest.java`
- **Files changed:** `web/AuthController.java`, `web/dto/TokenResponse.java`, `config/SecurityConfig.java`, `application.properties`

#### Code

A refresh token is not a JWT. It is 32 random bytes, Base64URL-encoded:

```java
public final class OpaqueTokens {

    static final int TOKEN_BYTES = 32;                 // 256 bits
    private static final SecureRandom RANDOM = new SecureRandom();

    public static String generate() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);   // 43 characters
    }
}
```

The answer gets two new fields, with the names of the OAuth 2.0 token response:

```java
public record TokenResponse(@JsonProperty("access_token") String accessToken,
                            @JsonProperty("token_type") String tokenType,
                            @JsonProperty("expires_in") long expiresIn,
                            @JsonProperty("expires_at") Instant expiresAt,
                            @JsonProperty("refresh_token") String refreshToken,
                            @JsonProperty("refresh_token_expires_in") long refreshTokenExpiresIn) { ... }

public record RefreshRequest(@NotBlank @JsonProperty("refresh_token") String refreshToken) { }
```

The controller gets the refresh endpoint. It has no password and no Authorization header: the refresh token in the body is the credential.

```java
@PostMapping(SecurityConfig.REFRESH_ENDPOINT)                  // "/api/auth/refresh"
public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody RefreshRequest request) {
    return tokens(tokenPairs.refresh(request.refreshToken()));
}

@ExceptionHandler(InvalidRefreshTokenException.class)
ResponseEntity<ProblemDetail> refreshFailed(InvalidRefreshTokenException ex) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, REFRESH_FAILED);
    problem.setInstance(URI.create(SecurityConfig.REFRESH_ENDPOINT));
    problem.setProperty("error", "invalid_grant");             // RFC 6749, section 5.2
    return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).body(problem);
}
```

And the filter chain lets the refresh request in without a token:

```java
.requestMatchers(HttpMethod.POST, LOGIN_ENDPOINT, REFRESH_ENDPOINT, LOGOUT_ENDPOINT).permitAll()
.requestMatchers(HttpMethod.POST, LOGOUT_ALL_ENDPOINT).authenticated()
```

#### Explanation

- **Two jobs.** The access token is shown to the API on every request; the refresh token is shown only to `/api/auth/refresh`. A token that travels less leaks less.
- **Opaque.** Nobody but our server needs to read the refresh token, and our server looks it up anyway (Step 2). So it carries no claims: nothing to decode, no algorithm to attack.
- **Same error for every failure.** Expired, unknown, revoked, reused: the client can only log in again, so it gets one answer, `400 invalid_grant`, the error OAuth 2.0 defines for a refused refresh. The reason goes to the log.
- `TokenPairService` is the one place that knows the lifecycle: `login`, `refresh`, `logout`. Its `refresh` is shown in Step 3.

#### Expected result

```bash
curl -s -H 'Content-Type: application/json' -d '{"username":"bob","password":"bob-password"}' \
     http://localhost:8080/api/auth/login | jq '{expires_in, refresh_token_expires_in}'
{ "expires_in": 900, "refresh_token_expires_in": 604800 }
```

#### Verification

`RefreshFundamentalsTests`: `aLoginReturnsAnAccessTokenAndARefreshToken`, `theRefreshTokenIsOpaqueNotAJwt`, `afterTheAccessTokenExpiredTheRefreshTokenStillWorks` (moves the clock 16 minutes), `theRefreshTokenDoesNotOpenTheApi`, `theAccessTokenIsNotARefreshToken`, `afterSevenDaysTheUserMustLogInAgain`.

#### Common mistakes

- Making the refresh token a long-lived JWT that the server only checks by signature: then it cannot be revoked, and you are back at the 30-day access token.
- Accepting the refresh token as a Bearer token on the API. Two tokens only help if each one is accepted in exactly one place.
- Putting the refresh token into a URL (`/refresh?token=...`): URLs end up in logs and browser histories.

### Step 2 · Persistence: sessions and hashed tokens (04.02)

- **Goal:** The server remembers every refresh token it issued, as a hash, grouped into login sessions.
- **Why it matters:** Only a remembered token can be refused later (Steps 3 to 6). A hashed token is useless to whoever copies the table.
- **Files created:** `V3__create_refresh_tokens.sql`, `session/RefreshSession.java`, `session/StoredRefreshToken.java`, `session/RefreshSessionRepository.java`, `session/StoredRefreshTokenRepository.java`, `session/IssuedRefreshToken.java`, `session/RefreshTokenService.java` (first part)
- **Files changed:** `token/AccessTokenService.java` and `token/BookshopClaims.java` (`sid`), `security/JwtAuthentication.java`, `web/MeController.java`

#### Code

Two tables. A **session** is one login on one device. A **token** row is one refresh token of that session:

```text
create table refresh_session (
    id            varchar(36)  primary key,          -- UUID, the sid claim
    username      varchar(50)  not null,
    client        varchar(200),                      -- User-Agent of the login
    created_at    timestamp    not null,
    expires_at    timestamp    not null,             -- login + 30 days
    last_used_at  timestamp    not null,
    revoked_at    timestamp,
    revoke_reason varchar(30),
    constraint fk_refresh_session_user foreign key (username) references app_user (username) on delete cascade
);

create table refresh_token (
    id                      bigint generated by default as identity primary key,
    session_id              varchar(36) not null,
    token_hash              char(64)    not null,   -- SHA-256, hex. Never the token.
    issued_at               timestamp   not null,
    expires_at              timestamp   not null,   -- issue + 7 days
    used_at                 timestamp,              -- Step 3
    access_token_jti        varchar(36) not null,   -- Step 6
    access_token_expires_at timestamp   not null,
    constraint uk_refresh_token_hash unique (token_hash),
    constraint fk_refresh_token_session foreign key (session_id) references refresh_session (id) on delete cascade
);
```

Only the hash is stored:

```java
public static String hash(String token) {
    byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
    return HexFormat.of().formatHex(digest);
}
```

A login starts a session and issues the first token into it:

```java
public RefreshSession startSession(String username, String client) {
    Instant now = now();
    RefreshSession session = new RefreshSession(UUID.randomUUID().toString(), username, shorten(client), now,
            now.plus(properties.sessionMaxLifetime()));
    sessions.save(session);
    return session;
}

public IssuedRefreshToken issue(RefreshSession session, AccessToken accessToken) {
    Instant now = now();
    String value = OpaqueTokens.generate();
    Instant expiresAt = min(now.plus(properties.tokenValidity()), session.getExpiresAt());
    tokens.save(new StoredRefreshToken(session, OpaqueTokens.hash(value), now, expiresAt,
            accessToken.tokenId(), accessToken.expiresAt()));
    return new IssuedRefreshToken(value, session.getId(), expiresAt);   // the value leaves, the hash stays
}
```

The access token learns which session it belongs to:

```java
public AccessToken issue(Authentication authentication, String sessionId) {
    ...
            .claim(BookshopClaims.ROLES, rolesOf(authentication))
            .claim(BookshopClaims.SESSION_ID, sessionId)      // "sid"
            .build();
```

And the login puts the pieces together:

```java
public TokenPair login(Authentication authentication, String client) {
    RefreshSession session = refreshTokens.startSession(authentication.getName(), client);
    return issuePair(authentication, session);
}

private TokenPair issuePair(Authentication authentication, RefreshSession session) {
    AccessToken access = accessTokens.issue(authentication, session.getId());
    IssuedRefreshToken refresh = refreshTokens.issue(session, access);
    return new TokenPair(access, refresh);
}
```

#### Explanation

- **Why a hash.** Backups, read replicas, support queries and SQL injection all expose tables. A refresh token in plain text would let anybody who sees the table log in as the user. The hash cannot be turned back into the token, and sending the hash itself does not work: the server hashes it again.
- **Why SHA-256 and not BCrypt.** Passwords are short and guessable, so module 01 slowed guessing down with BCrypt. A refresh token has 256 random bits: nobody can guess it, there is nothing to slow down. And a fast hash without a salt can be *looked up*: hash what the client sends, find the row by the unique index.
- **Why a session.** Rotation (Step 3) creates a new token on every refresh. The session keeps them together: "alice's phone, logged in on Monday". It has the absolute end (30 days), the revocation and the device name.
- **Why `sid`.** With it, the access token knows its session: the session list can say "this device", and logs connect access tokens to logins. The name comes from OpenID Connect.

#### Expected result

```text
select token_hash, used_at, access_token_jti from refresh_token;
-- 3f0c9a...e81 (64 hex characters) | null | efc73152-4135-4bcf-a728-b15d9b8ce77d
```

Open the H2 file with any SQL client: no column contains the token the client received.

#### Verification

`PersistenceTests`: `onlyTheHashOfTheRefreshTokenIsStored`, `theHashIsSha256`, `theAccessTokenCarriesTheSessionIdAsSid`, `theSessionRowKnowsTheUserTheDeviceAndItsEnd`, `everyLoginStartsItsOwnSession`, `aStolenHashIsUseless`.

#### Common mistakes

- Storing the token itself "to make debugging easier". Debug with the session id and the access token's `jti`, which are not secrets.
- Hashing with BCrypt: every refresh would have to compare against every row of the user, slowly.
- Logging the refresh token. The log line names the session (`sid`), never the token.

> **Checkpoint #2**
>
> **Question.** In `aStolenHashIsUseless`, the test sends the hash from the table to `/api/auth/refresh` and gets 400. Why does that fail, when the hash is exactly what the table stores?
>
> **Answer.** The server never compares what the client sends with the table directly. It hashes what the client sends first. Hashing the hash gives a different value that matches no row. To get a working token from the table you would have to reverse SHA-256, which is not possible. That is the whole point of storing the hash.

### Step 3 · Rotation and reuse detection (04.03)

- **Goal:** Every refresh returns a new refresh token and uses up the old one. A used token that comes back ends the whole session.
- **Why it matters:** A refresh token that works many times can be stolen and used quietly for days. A token that works once turns theft into a visible event.
- **Files created:** `session/InvalidRefreshTokenException.java`, `session/RotatedRefreshToken.java`, `session/RevocationReason.java`
- **Files changed:** `session/RefreshTokenService.java` (`exchange`), `session/StoredRefreshTokenRepository.java` (`markUsed`), `auth/TokenPairService.java` (`refresh`)

#### Code

The exchange accepts a token exactly once:

```java
public RotatedRefreshToken exchange(String value) {
    Instant now = now();
    StoredRefreshToken token = tokens.findByTokenHash(OpaqueTokens.hash(value))
            .orElseThrow(() -> refused(Reason.UNKNOWN, null, "no refresh token with this hash"));
    RefreshSession session = token.getSession();

    if (session.isRevoked()) {
        throw refused(Reason.REVOKED, session, "session revoked: " + session.getRevokeReason());
    }
    if (token.isUsed()) {
        reuseDetected(session, token);                         // revokes the session, then throws
    }
    if (!now.isBefore(session.getExpiresAt())) {
        throw refused(Reason.SESSION_EXPIRED, session, "session ended at " + session.getExpiresAt());
    }
    if (token.isExpired(now)) {
        throw refused(Reason.EXPIRED, session, "token expired at " + token.getExpiresAt());
    }
    if (tokens.markUsed(token.getId(), now) == 0) {            // somebody was faster
        reuseDetected(session, token);
    }
    RefreshSession current = sessions.findById(session.getId()).orElseThrow();
    current.touch(now);
    return new RotatedRefreshToken(current);
}
```

"Mark used" is one SQL statement with a condition, so two requests with the same token cannot both win:

```java
@Modifying(flushAutomatically = true, clearAutomatically = true)
@Query("update StoredRefreshToken t set t.usedAt = :now where t.id = :id and t.usedAt is null")
int markUsed(Long id, Instant now);
```

Reuse ends the session for everybody who holds one of its tokens:

```java
private void reuseDetected(RefreshSession session, StoredRefreshToken token) {
    log.warn("REFRESH reuse detected: user={} sid={} token issued at {} was used at {}. Revoking the session.",
            session.getUsername(), session.getId(), token.getIssuedAt(), token.getUsedAt());
    revoke(session, RevocationReason.REUSE_DETECTED);
    throw new InvalidRefreshTokenException(Reason.REUSED, "refresh token reused");
}
```

The refresh in `TokenPairService` issues the next pair into the same session:

```java
public TokenPair refresh(String refreshToken) {
    RotatedRefreshToken rotated = refreshTokens.exchange(refreshToken);
    RefreshSession session = rotated.session();
    UserDetails user = ...;                                    // Step 4
    Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
            user.getUsername(), null, user.getAuthorities());
    return issuePair(authentication, session);                 // same sid, new tokens
}
```

Both services carry one important annotation:

```java
@Service
@Transactional(noRollbackFor = InvalidRefreshTokenException.class)
public class RefreshTokenService { ... }
```

#### Explanation

- **Rotation.** After a refresh the old token is marked used. The client must keep the new one; the old one is dead.
- **Reuse detection.** A used token can only come back if somebody kept a copy. Either mallory replays a stolen copy after alice refreshed, or alice's app comes back after mallory refreshed first. The server cannot know who is who, so it ends the session for both. alice logs in again with her password; mallory has nothing left. This is the recommendation of the OAuth 2.0 Security Best Current Practice (RFC 9700).
- **The race.** Two refreshes with the same token at the same millisecond both pass the `isUsed()` check. The conditional update lets the database decide: one gets "1 row changed", the other "0" and is treated as reuse.
- **The absolute lifetime.** Each new token lives 7 days, but never past the session's `expires_at`. Without this rule, a token that is refreshed every 6 days would live forever, and so would a stolen one.
- **`noRollbackFor`.** `reuseDetected` writes the revocation and then throws. By default Spring rolls a transaction back on every `RuntimeException`: the revocation would be undone and mallory's session would live on. The annotation keeps the write.

#### Expected result

```text
REFRESH rotated: user=alice sid=3222e08a-... new access jti=3138fd90-...
REFRESH reuse detected: user=alice sid=3222e08a-... Revoking the session.
SESSION revoked: user=alice sid=3222e08a-... reason=REUSE_DETECTED
```

#### Verification

`RotationTests`: `everyRefreshReturnsANewRefreshTokenAndUsesUpTheOldOne`, `aUsedRefreshTokenIsRefused`, `reuseEndsTheWholeSessionForTheThiefAndTheUser`, `reuseEndsOnlyThatSession`, `rotationNeverExtendsTheSessionBeyondThirtyDays`, `twoRefreshesWithTheSameTokenAtTheSameMomentCannotBothWin` (four threads, one token).

#### Common mistakes

- Deleting the old token row instead of marking it used: then a reused token is "unknown", and theft is never detected.
- Revoking only the reused token instead of the session: mallory's newer token keeps working.
- Read-then-write without a condition (`if (!token.isUsed()) token.setUsedAt(now)`): two parallel requests both win.

> **Checkpoint #3**
>
> **Question.** mallory steals alice's refresh token and uses it first. alice's app refreshes a minute later with the same token. Who is logged out, and why is that the right outcome?
>
> **Answer.** Both. alice's request presents a token that was already used, so the server revokes the whole session, including the new pair it gave mallory a minute earlier, and puts mallory's new access token on the denylist. alice only has to log in again; mallory loses everything. Without rotation, mallory and alice would both use the same valid token for days and nobody would notice.

### Step 4 · Revocation (04.04)

- **Goal:** Sessions can be ended before their time: by the user (one session), by an administrator (all sessions of a user), and by a changed account (disabled, locked).
- **Why it matters:** "I lost my phone" and "this account was taken over" need an answer in seconds, not in days.
- **Files created:** `web/SessionController.java`, `web/dto/SessionResponse.java`
- **Files changed:** `session/RefreshTokenService.java` (`revoke`, `revokeAll`, `activeSessions`), `session/RefreshSessionRepository.java`, `auth/TokenPairService.java` (account check at refresh)

#### Code

```java
public void revoke(RefreshSession session, RevocationReason reason) {
    RefreshSession managed = sessions.findById(session.getId()).orElseThrow();
    if (managed.isRevoked()) {
        return;
    }
    Instant now = now();
    managed.revoke(reason, now);                              // revoked_at, revoke_reason
    for (StoredRefreshToken token : tokens.findWithLiveAccessToken(managed.getId(), now)) {
        denylist.deny(token.getAccessTokenJti(), managed.getUsername(), token.getAccessTokenExpiresAt(), reason);
    }
}

public int revokeAll(String username, RevocationReason reason) {
    List<RefreshSession> open = sessions.findByUsernameAndRevokedAtIsNull(username);
    open.forEach(session -> revoke(session, reason));
    return open.size();
}
```

The endpoints:

```java
@GetMapping("/api/me/sessions")
public List<SessionResponse> mySessions(JwtAuthentication authentication) {
    return refreshTokens.activeSessions(authentication.getName()).stream()
            .map(session -> SessionResponse.of(session, authentication.getSessionId()))
            .toList();
}

@DeleteMapping("/api/me/sessions/{id}")
public ResponseEntity<Void> revoke(@PathVariable String id, JwtAuthentication authentication) {
    RefreshSession session = refreshTokens.session(id)
            .filter(s -> s.getUsername().equals(authentication.getName()))
            .filter(s -> !s.isRevoked())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such session"));
    refreshTokens.revoke(session, RevocationReason.USER_REVOKED);
    return ResponseEntity.noContent().build();
}

@PostMapping("/api/admin/users/{username}/revoke-sessions")     // /api/admin/** needs ADMIN
public Map<String, Object> revokeAll(@PathVariable String username) {
    int revoked = refreshTokens.revokeAll(username, RevocationReason.ADMIN_REVOKED);
    return Map.of("username", username, "revokedSessions", revoked);
}
```

And the refresh looks at the account again:

```java
UserDetails user;
try {
    user = users.loadUserByUsername(session.getUsername());
    accountStatus.check(user);                                 // AccountStatusUserDetailsChecker
}
catch (UsernameNotFoundException | AccountStatusException ex) {
    refreshTokens.revoke(session, RevocationReason.ACCOUNT_DISABLED);
    throw new InvalidRefreshTokenException(Reason.ACCOUNT_DISABLED, ex.getMessage());
}
Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
        user.getUsername(), null, user.getAuthorities());       // the CURRENT roles
```

#### Explanation

- **Revocation is a row update.** `revoked_at` is set; every later exchange checks it first. That is the power the database gives us.
- **Revocation also stops access tokens.** Each refresh token row remembers the `jti` of the access token issued with it. Revoking the session puts those that are still valid on the denylist (Step 6). Without that, a revoked session would keep working for up to 15 minutes.
- **404 for someone else's session.** A 403 would confirm that the id exists. The query is filtered by the caller, so another user's session is simply "not found".
- **The refresh re-reads the user.** No password check, but the account flags and the roles. A disabled account stops at the next refresh, at most 15 minutes later; a new role arrives at the next refresh. In module 03 both had to wait for a new login.

#### Expected result

```bash
curl -s -X DELETE http://localhost:8080/api/me/sessions/$TABLET_SID -H "Authorization: Bearer $LAPTOP"   # 204
curl -s -X DELETE http://localhost:8080/api/me/sessions/$ALICE_SID -H "Authorization: Bearer $ERIN"      # 404
curl -s -X POST http://localhost:8080/api/admin/users/erin/revoke-sessions -H "Authorization: Bearer $BOB"
{"username":"erin","revokedSessions":1}
```

#### Verification

`RevocationTests`: `theUserSeesEveryActiveSessionAndWhichOneIsThisOne`, `endingOneSessionStopsItsRefreshTokenAndItsAccessToken`, `nobodyCanEndTheSessionOfSomebodyElse`, `anAdministratorEndsEverySessionOfAUser`, `onlyAnAdministratorMayEndTheSessionsOfOthers`, `aDisabledAccountCannotRefresh`, `aLockedAccountCannotRefreshEither`, `aNewRoleArrivesWithTheNextRefresh`.

#### Common mistakes

- Copying the roles of the old access token into the new one. The refresh would then never notice a role change.
- Returning tokens or hashes in the session list. The list needs ids and dates, nothing secret.
- Answering 403 for another user's session: it leaks which ids exist.

### Step 5 · Logout (04.05)

- **Goal:** Logout on this device, and logout everywhere, that really end the login on the server.
- **Why it matters:** In module 03 "logout" meant "the app forgets the token". The token itself kept working.
- **Files created:** none
- **Files changed:** `auth/TokenPairService.java` (`logout`, `logoutEverywhere`), `web/AuthController.java` (two endpoints), `config/SecurityConfig.java`

#### Code

```java
public boolean logout(String refreshToken, String username) {
    Optional<RefreshSession> session = refreshTokens.sessionOf(refreshToken)
            .filter(s -> username == null || s.getUsername().equals(username))
            .filter(s -> !s.isRevoked());
    session.ifPresent(s -> refreshTokens.revoke(s, RevocationReason.LOGOUT));
    return session.isPresent();
}

public int logoutEverywhere(String username) {
    return refreshTokens.revokeAll(username, RevocationReason.LOGOUT_ALL);
}
```

```java
@PostMapping(SecurityConfig.LOGOUT_ENDPOINT)                   // permitAll
public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request, Authentication authentication) {
    String username = authentication instanceof JwtAuthentication jwt ? jwt.getName() : null;
    tokenPairs.logout(request.refreshToken(), username);
    return ResponseEntity.noContent().build();                 // always 204
}

@PostMapping(SecurityConfig.LOGOUT_ALL_ENDPOINT)               // authenticated
public ResponseEntity<Void> logoutEverywhere(Authentication authentication) {
    tokenPairs.logoutEverywhere(authentication.getName());
    return ResponseEntity.noContent().build();
}
```

#### Explanation

- **The refresh token identifies the session to end.** The access token may already be expired when the user presses "Log out" (the app was in the background for an hour), so logout is open and only needs the refresh token. Whoever holds the refresh token could refresh with it, so letting them end it is safe.
- **Always 204.** RFC 7009 (token revocation) says the same: an unknown or already revoked token is not an error. The client's goal, "this token must not work any more", is reached either way, and the answer does not reveal whether a token existed.
- **A signed-in caller can only end their own session.** If a valid access token comes along, the session must belong to that user. erin cannot log alice out by sending alice's refresh token with erin's access token.
- **Logout everywhere** needs a valid access token: it acts on the user, not on one token. It is the button a user presses after "I think somebody knows my password".

#### Expected result

```text
LOGOUT: user=alice sid=ed3573bf-...
TOKEN denylisted: user=alice jti=e4ffc068-... reason=LOGOUT until=2026-12-14T14:17:44Z
SESSION revoked: user=alice sid=ed3573bf-... reason=LOGOUT
```

#### Verification

`LogoutTests`: `logoutEndsTheSessionAndTheAccessToken`, `logoutWorksWithAnExpiredAccessToken`, `loggingOutTwiceIsFine`, `anUnknownTokenStillGets204`, `logoutOnOneDeviceKeepsTheOtherDevicesLoggedIn`, `aSignedInUserCannotLogOutSomebodyElse`, `logoutEverywhereEndsEverySession`, `logoutEverywhereNeedsAnAccessToken`.

#### Common mistakes

- A logout that only clears the client. It feels right in the UI and does nothing on the server.
- A logout that needs a valid access token: users with an expired access token cannot log out.
- Answering 404 for an unknown refresh token: an attacker learns which tokens exist.

### Step 6 · Blacklist: the access token denylist (04.06)

- **Goal:** An access token of a revoked session is refused at once, not when it expires.
- **Why it matters:** Without it, logout and revocation leave up to 15 minutes of access behind.
- **Files created:** `V4__create_access_token_denylist.sql`, `denylist/DeniedAccessToken.java`, `denylist/DeniedAccessTokenRepository.java`, `denylist/AccessTokenDenylist.java`, `maintenance/TokenCleanupJob.java`
- **Files changed:** `token/AccessTokenVerifier.java`, `token/InvalidAccessTokenException.java` (`REVOKED`), `token/JwtConfig.java` (`jti` required), `RefreshTokensApplication.java` (`@EnableScheduling`)

#### Code

```text
create table access_token_denylist (
    jti        varchar(36) primary key,
    username   varchar(50) not null,
    expires_at timestamp   not null,     -- the token's own exp
    reason     varchar(30) not null,
    denied_at  timestamp   not null
);
```

```java
@Transactional
public void deny(String jti, String username, Instant expiresAt, RevocationReason reason) {
    Instant now = clock.instant();
    if (!expiresAt.isAfter(now) || denied.existsById(jti)) {
        return;                                                // expired anyway, or listed already
    }
    denied.save(new DeniedAccessToken(jti, username, expiresAt, reason, now));
}

@Transactional(readOnly = true)
public boolean isDenied(String jti) {
    return jti != null && denied.existsById(jti);
}
```

The verifier asks the denylist *after* everything else:

```java
public Jwt verify(String token) {
    Jwt jwt = decode(token);                                   // alg, signature, exp, iss, aud, sub, jti
    if (denylist.isDenied(jwt.getId())) {
        throw new InvalidAccessTokenException(Reason.REVOKED, "jti " + jwt.getId() + " is on the denylist", null);
    }
    return jwt;
}
```

```text
REVOKED("The access token was revoked"),                       // new Reason, new error_description
```

A token without `jti` could never be denied, so it is now refused:

```text
new JwtClaimValidator<String>(JwtClaimNames.JTI, jti -> jti != null && !jti.isBlank())
```

And the denylist cleans itself:

```java
@Scheduled(cron = "${bookshop.refresh.cleanup-cron}")
public void cleanUp() {
    int denied = denylist.purgeExpired();                      // rows whose token expired
    int sessions = refreshTokens.purgeEnded();                 // sessions ended > 7 days ago
    log.info("CLEANUP: denylist rows deleted={} sessions deleted={}", denied, sessions);
}
```

#### Explanation

- **Why a list of what is forbidden, not of what is allowed.** An allowlist ("every valid access token") would make every token stateful again. A denylist only contains the few tokens revoked in the last 15 minutes. Most requests look up a key that is not there.
- **Why it stays small.** A row is only needed until the token's `exp`. After that, the signature check refuses the token anyway (module 03), and the cleanup job deletes the row.
- **Why the check is last.** A forged, expired or foreign token is refused before any database query. Only a genuine token costs one primary-key lookup.
- **Why remember the `jti` on the refresh token row.** Revocation must know which access tokens the session has. Each refresh token row knows the access token issued with it, so even the access tokens of earlier rotations are denied if they are still valid.
- **Why a new error description.** "Revoked" tells the client not to refresh: the refresh would fail too. It should show the login screen.

#### Expected result

```bash
curl -s -i http://localhost:8080/api/orders -H "Authorization: Bearer $LOGGED_OUT_ACCESS"
HTTP/1.1 401
WWW-Authenticate: Bearer realm="bookshop", error="invalid_token", error_description="The access token was revoked"
```

#### Verification

`DenylistTests`: `aRevokedAccessTokenGetsItsOwnErrorDescription`, `theDenylistStoresTheJtiUntilTheTokensOwnExpiry`, `theAccessTokensOfEarlierRefreshesAreDeniedToo`, `anExpiredAccessTokenIsNotListed`, `theCleanupJobForgetsTokensThatExpiredOnTheirOwn`, `theCleanupJobDeletesSessionsThatEndedLongAgo`, `aTokenWithoutJtiCannotBeRevokedSoItIsRefused`.

#### Common mistakes

- Never deleting denylist rows: the table grows forever, and so does every lookup.
- Checking the denylist before the signature: anybody can fill your database with lookups using random tokens.
- Denylisting by user name ("everything alice has is revoked"): that also kills her new login after the revocation.

> **Checkpoint #4**
>
> **Question.** After the cleanup job deleted the denylist row of a logged-out access token, the token is still refused, now with "The access token expired". Why is it safe to delete the row?
>
> **Answer.** The row's `expires_at` is the token's own `exp`. The job only deletes rows whose time has passed, and from that moment the signature check of module 03 refuses the token on its own. The denylist only has to cover the gap between revocation and expiry, at most 15 minutes.

### Step 7 · The complete app (04.07)

- **Goal:** All steps together in one story, the behaviour matrix as a test, Postman, Swagger, Docker and a browser client with silent refresh.
- **Why it matters:** Each step is simple; the value is in how they work together.
- **Files created:** `complete/TokenLifecycleJourneyTests.java`, `complete/LifecycleMatrixTests.java`, `complete/RealServerRefreshTests.java`
- **Files changed:** `postman/collection.json`, `browser-client/index.html`, `docs/*`, `database/schema/README.md`

#### Code

The journey test follows alice through a week:

```java
@Test
void alicesWeek() throws Exception {
    Tokens phone = loginFrom("alice", "BookshopApp/2.1 (Android 15)");
    Tokens laptop = loginFrom("alice", "Mozilla/5.0 (Windows NT 10.0)");

    clock.advance(Duration.ofMinutes(20));                          // the access token expired
    Tokens phone2 = refreshPair(phone.refresh());                   // silent refresh

    clock.advance(Duration.ofDays(1));
    Tokens thief = refreshPair(phone2.refresh());                   // malware uses the copy first
    assertThat(refresh(phone2.refresh()).getResponse().getStatus()).isEqualTo(400);   // reuse
    mockMvc.perform(get("/api/orders").with(bearer(thief.access())))
            .andExpect(jsonPath("$.detail").value("The access token was revoked"));
    ...
}
```

The browser client refreshes once when the API says "expired", and serialises refreshes so that two tabs do not look like a reuse:

```text
let refreshing = null;   // one refresh at a time
async function call(path, options) {
  let response = await send();
  if (response.status === 401 && challenge.includes('expired') && refreshToken) {
    await refresh();      // POST /api/auth/refresh, keep BOTH new tokens
    response = await send();
  }
  return response;
}
```

#### Explanation

- The project has **169 tests**: the 105 of module 03 (unchanged) and 64 new ones, one package per step.
- The Postman collection (32 requests, 69 assertions) plays the same story against a running server. Run it with the Collection Runner or `npx newman run postman/collection.json -e postman/environment.json`.
- Swagger UI (`/swagger-ui.html`) lists the new endpoints; paste the access token into "Authorize", and call `/api/auth/refresh` when it expires.

#### Expected result

```bash
./mvnw test
[INFO] Tests run: 169, Failures: 0, Errors: 0, Skipped: 0
```

#### Verification

`TokenLifecycleJourneyTests`, `LifecycleMatrixTests` (one row per lifecycle state, Chapter 6), `RealServerRefreshTests` (a running Tomcat), the Postman collection.

#### Common mistakes

- A client that keeps the old refresh token after a refresh: its next refresh is a reuse and logs the user out.
- Two parallel refreshes from one client (two tabs, two API calls that both got 401): the second one is a reuse. Serialise them.

## 6. Verify the Behaviour

A token lifecycle tutorial has one row per lifecycle state. Each row starts with a fresh login of alice, brings her session into the state, and then tries both tokens: the access token on `GET /api/me`, the refresh token on `POST /api/auth/refresh`. `LifecycleMatrixTests` runs exactly these rows.

### Behaviour matrix

| Scenario | Request | Expected | Observable evidence | Why |
| --- | --- | --- | --- | --- |
| Just logged in | access on /api/me; refresh | 200 / 200 | new pair, same `sid` | both tokens valid |
| Access token expired (16 min) | same | 401 / 200 | `error_description="The access token expired"` | the refresh token lives 7 days |
| Refresh token expired (8 days) | same | 401 / 400 | `invalid_grant`; log `reason=EXPIRED` | 7 days without use |
| Session older than 30 days | same, refreshed every 6 days | 401 / 400 | log `reason=SESSION_EXPIRED` | absolute lifetime |
| Refresh token reused | newest pair after the reuse | 401 / 400 | WARN `reuse detected`; "was revoked" | rotation, whole session revoked |
| Logged out | same | 401 / 400 | `reason=LOGOUT` in both tables | session revoked, jti denied |
| Logged out everywhere | same | 401 / 400 | `reason=LOGOUT_ALL` | all sessions revoked |
| Session ended by the user | same | 401 / 400 | `reason=USER_REVOKED` | DELETE /api/me/sessions/{id} |
| Sessions revoked by an admin | same | 401 / 400 | `reason=ADMIN_REVOKED` | bob's revoke-sessions |
| Account disabled after login | refresh | 400 | `reason=ACCOUNT_DISABLED` | the refresh re-reads the user |
| Refresh token as Bearer | /api/me | 401 | "The access token is invalid" | not a JWT |
| Access token as refresh token | refresh | 400 | `invalid_grant`, `reason=UNKNOWN` | no row with that hash |

### Why each row behaves as it does

**Just logged in.** The login created a session and two tokens. The access token passes the signature, the claims and the denylist; the refresh token's hash is found, unused, inside an active session. Chapter 9 shows the filter and the exchange in detail.

**Access token expired.** Nothing in the database is involved: the decoder of module 03 compares `exp` with the clock and refuses. The refresh token is a separate object with its own 7 days, so it still works. This row is the whole reason module 04 exists.

**Refresh token expired.** The access token died after 15 minutes, the refresh token after 7 days. The user did not open the app for a week, so a password is needed again. The answer is the same `invalid_grant` as for any other refusal; only the log says `EXPIRED`.

**Session older than 30 days.** Even an active user, refreshing every 6 days, reaches the absolute end of the session. Each new refresh token was cut to the session's `expires_at`, so on day 30 nothing is left. Without this row a stolen token could be kept alive forever.

**Refresh token reused.** The test refreshes once (the newer pair) and then sends the old token again. The old token is marked used, so the server revokes the session and denies every access token of the session that is still valid. The newer pair dies with it.

**Logged out, logged out everywhere, ended by the user, revoked by an admin.** Four ways to call the same method, `RefreshTokenService.revoke`, with four reasons. The session row gets `revoked_at`; every exchange checks it first. The access tokens go on the denylist, which the verifier checks after the signature.

**Account disabled.** The token is fine, the account is not. The refresh loads the user and runs the same account checks as the login; it revokes the session with `ACCOUNT_DISABLED`.

**Wrong token in the wrong place.** The refresh token is not a JWT, so the decoder refuses it as malformed. The access token is a JWT, but its hash is in no row, so the exchange finds nothing. Each token is accepted in exactly one place.

> **Checkpoint #5**
>
> **Question.** In the row "Access token expired" the access token gets 401 although nothing about the session changed, while in "Logged out" the access token gets 401 although it has not expired. Which component refuses it in each case?
>
> **Answer.** In the first case the `NimbusJwtDecoder` with its `JwtTimestampValidator`: `exp` is in the past, no database is touched. In the second case the decoder accepts the token, and the `AccessTokenVerifier` finds its `jti` on the denylist. Both end in the same entry point, with different `error_description` values: "expired" means "refresh", "revoked" means "log in".

## Part 3 · Understand

Now that the behaviour is visible and tested: the concepts behind it, the code that implements it, and what Spring Security does with each request.

## 7. Core Concepts

Concepts reused from earlier modules, in one line each: the **access token** is the signed JWT of module 03 (03.03), checked by signature and claims (03.04); the **JWT filter** reads it on every request (03.06); a **401 with `WWW-Authenticate: Bearer error="invalid_token"`** tells the client its token was refused (03.09); **stateless** means no `HttpSession` (03.07); the **account flags** enabled and locked are checked by the `DaoAuthenticationProvider` (01.07, 02.08).

### Refresh token

**What the developer sees:** a second string in the login answer, `refresh_token`, and one endpoint that accepts it. **What the server stores:** its SHA-256 hash in `refresh_token`, with an expiry and a "used" mark. **Why it matters:** it lets the access token stay short without logging the user out. **Common mistake:** treating it as a second access token, or making it a JWT that is never looked up.

The refresh token is a credential, like a password, with three differences: nobody types it, it expires, and it works only at one endpoint. Treat it with the same care: never in a URL, never in a log, never in plain text in a database. You observed this in Step 2: the table holds only 64 hex characters.

### Opaque token versus self-contained token

A **self-contained** token (the JWT) carries its meaning inside: who, which roles, until when. The server only checks that nobody changed it. An **opaque** token carries nothing: it is a random key into the server's table. The first is fast and cannot be revoked; the second needs a lookup and can be revoked at any moment. Module 04 uses each where its strength matters: self-contained for the hundreds of API calls, opaque for the one refresh every 15 minutes.

|  | Access token (JWT) | Refresh token (opaque) |
| --- | --- | --- |
| Content | claims, signed | 32 random bytes |
| Checked by | signature and claims, then the denylist | hash lookup in `refresh_token` |
| Lifetime | 15 minutes | 7 days, renewed on use, at most 30 days |
| Sent to | every API endpoint | `/api/auth/refresh`, `/api/auth/logout` |
| Revocable | only via the denylist, until `exp` | yes, by updating its session |
| Works how often | any number of times | once |

### Login session (token family)

**What the developer sees:** the `sid` claim and the list at `/api/me/sessions`. **What the server stores:** one `refresh_session` row per login, with the device, the absolute end and the revocation. **Why it matters:** rotation creates a new token every 15 minutes; the session is the stable thing a user, an administrator and a log can talk about. OAuth 2.0 texts call it a "refresh token family". **Common mistake:** revoking single tokens instead of the session: the newest token of the family survives.

### Rotation and reuse detection

**What the developer sees:** every refresh answer contains a new `refresh_token`; the old one gets `400`. **What the server stores:** `used_at` on the old row. **Why it matters:** a refresh token that works once makes theft detectable: the second use of a token is a signal that a copy exists. **Common mistake:** a client that keeps the old token, or refreshes twice in parallel, triggers reuse detection on itself.

### Revocation

**What the developer sees:** `DELETE /api/me/sessions/{id}`, logout, logout everywhere, the admin endpoint. **What the server stores:** `revoked_at` and `revoke_reason` on the session, plus denylist rows. **Why it matters:** a lost phone or a taken-over account needs an answer now. **Common mistake:** revoking the refresh token and forgetting the access token, which then works for up to 15 more minutes.

### Denylist (blacklist)

**What the developer sees:** `error_description="The access token was revoked"`. **What the server stores:** the `jti` and `exp` of each revoked access token, until `exp`. **Why it matters:** it is the smallest possible amount of state that makes a stateless token revocable. **Common mistake:** letting it grow forever, or checking it before the signature.

> **Denylist or blacklist?**
>
> The module plan calls this step "Blacklist". The code and this guide use "denylist", the term used by OWASP and most current documentation. They mean the same list.

### Absolute and idle lifetime

A session has two clocks. The **idle** clock is the refresh token's 7 days: not used for a week, the session dies. The **absolute** clock is the session's 30 days: however active, the session dies. The first logs out people who stopped using the app; the second limits what a thief can do with a stolen and diligently refreshed token. You saw both in Chapter 6.

### The life of a session

```mermaid
stateDiagram-v2
    [*] --> Active: login
    Active --> Active: refresh (rotation)
    Active --> Revoked: logout, logout everywhere
    Active --> Revoked: user or admin revocation
    Active --> Revoked: reuse detected
    Active --> Revoked: account disabled (at refresh)
    Active --> Idle: 7 days without refresh
    Active --> Expired: 30 days after login
    Idle --> Deleted: cleanup after retention
    Expired --> Deleted: cleanup after retention
    Revoked --> Deleted: cleanup after retention
    Deleted --> [*]
```

*Figure 7.1 - State diagram of a login session. Every path out of Active ends with "log in again".*

A session is *Active* from the login until one of three things happens: it is revoked (four reasons from the user's side, two from the server's side), its last refresh token expires unused (*Idle*), or it reaches its 30 days (*Expired*). Only revocation also writes denylist rows, because only revocation ends a session while its access tokens are still valid. The cleanup job deletes every ended session after the retention period.

### Session or token? An updated answer

Module 03 compared server sessions and tokens and found that tokens scale but cannot be revoked. Module 04 now has state again: a session table, consulted every 15 minutes, and a tiny denylist, consulted on every request. That is not a contradiction. The expensive part of a server session (a lookup with every request, memory per user on one server) is still gone. What came back is cheap and targeted: one lookup per refresh, and one primary-key check that almost always says "not there".

## 8. Source Code Deep Dive

### Components

```mermaid
flowchart TB
    AC["AuthController"] --> TPS["TokenPairService"]
    SC["SessionController"] --> RTS["RefreshTokenService"]
    TPS --> ATS["AccessTokenService"]
    TPS --> RTS
    TPS --> UDS["JpaUserDetailsService"]
    RTS --> SR["RefreshSessionRepository"]
    RTS --> TR["StoredRefreshTokenRepository"]
    RTS --> DL["AccessTokenDenylist"]
    RTS --> OT["OpaqueTokens"]
    DL --> DR["DeniedAccessTokenRepository"]
    JF["JwtAuthenticationFilter"] --> V["AccessTokenVerifier"]
    V --> DEC["JwtDecoder"]
    V --> DL
    JOB["TokenCleanupJob"] --> DL
    JOB --> RTS
```

*Figure 8.1 - Component diagram. The controllers stay thin; TokenPairService owns the lifecycle, RefreshTokenService owns the tables.*

Two paths meet in the `AccessTokenDenylist`: the write path (revocation, from `RefreshTokenService`) and the read path (every request, from `AccessTokenVerifier`). Everything else is either the module 03 filter or new code behind the token endpoints.

### Data model

```mermaid
erDiagram
    APP_USER ||--o{ REFRESH_SESSION : "logs in on"
    REFRESH_SESSION ||--|{ REFRESH_TOKEN : "rotates through"
    APP_USER {
        varchar username UK
        boolean enabled
        boolean account_locked
    }
    REFRESH_SESSION {
        varchar id PK "the sid claim"
        varchar username FK
        varchar client
        timestamp expires_at "login + 30 days"
        timestamp revoked_at
        varchar revoke_reason
    }
    REFRESH_TOKEN {
        bigint id PK
        varchar session_id FK
        char token_hash UK "SHA-256"
        timestamp expires_at "issue + 7 days"
        timestamp used_at
        varchar access_token_jti
        timestamp access_token_expires_at
    }
    ACCESS_TOKEN_DENYLIST {
        varchar jti PK
        timestamp expires_at "the token's exp"
        varchar reason
    }
```

*Figure 8.2 - ER diagram of the token tables. The denylist has no foreign key on purpose.*

A session belongs to a user and is deleted with them (`on delete cascade`). Tokens belong to a session and go with it. The denylist stands alone: a row must outlive the deletion of its session by the cleanup job, until the access token has expired.

### TokenPairService

**Purpose:** the token lifecycle as the outside world sees it: login, refresh, logout, logout everywhere. **Responsibilities:** start a session at login; issue an access token and a refresh token together; at refresh, re-check the account and take the current roles; translate logout into a revocation. **Dependencies:** `AccessTokenService`, `RefreshTokenService`, `UserDetailsService`. **Lifecycle:** a singleton; every public method runs in one transaction with `noRollbackFor = InvalidRefreshTokenException.class`.

- `login(Authentication, String client)`: called after the `AuthenticationManager` accepted the password. Starts a session, returns the first pair.
- `refresh(String)`: `exchange`, account check, new pair in the same session. Every failure is an `InvalidRefreshTokenException`.
- `logout(String, String)`: revokes the session of the token if it belongs to the caller (when known). Idempotent.
- `logoutEverywhere(String)`: `revokeAll` with `LOGOUT_ALL`.
- `issuePair` (private): the access token first, because the refresh token row records its `jti`.

**Design decision:** the refresh builds a fresh `Authentication` from the `UserDetails`, never from the old access token. The old token's roles may be out of date; the database is the truth.

### RefreshTokenService

**Purpose:** everything that touches the refresh tables. **Dependencies:** the two repositories, `AccessTokenDenylist`, `RefreshProperties`, the `Clock`.

- `startSession`: a UUID, the User-Agent (cut to 200 characters), `expires_at = now + 30 days`.
- `issue`: generates the token, stores the hash and the access token's `jti` and `exp`, returns the token once.
- `exchange`: the order of checks matters. Revoked first (a revoked session answers "revoked", even for a used token), then used (reuse), then the two expiries, then the atomic `markUsed`.
- `revoke` and `revokeAll`: set the reason once (a second revocation keeps the first reason: it tells what really happened), deny the live access tokens.
- `activeSessions`, `session`, `sessionOf`: read-only queries for the controllers.
- `purgeEnded`: for the cleanup job.

**Design decision:** all times are truncated to whole seconds, like the JWT times of module 03. The answers, the tables and the tokens then agree to the second, and the tests can compare them exactly.

### RefreshSession and StoredRefreshToken

Two JPA entities. `RefreshSession` has the business rules about time: `isActive(now)`, `revoke(reason, now)` (package-private, only the service may revoke), `touch(now)`. `StoredRefreshToken` knows `isUsed()` and `isExpired(now)`; its `session` is a lazy `@ManyToOne`, and the repository fetches it with a `join fetch` because the exchange always needs it.

### StoredRefreshTokenRepository

- `findByTokenHash`: the only way to find a token; uses the unique index on `token_hash`.
- `markUsed`: the conditional update. `clearAutomatically = true` empties the persistence context afterwards, so the service re-reads the session instead of trusting a stale copy.
- `findWithLiveAccessToken`: the rows whose access token has not expired, for the denylist.

### AccessTokenDenylist

**Purpose:** the list of revoked access tokens. `deny` ignores expired tokens and duplicates; `isDenied` is one `existsById`; `purgeExpired` is one delete. **Design decision:** it knows nothing about sessions or refresh tokens. It could be replaced by a Redis implementation (Chapter 11) without touching any other class.

### AccessTokenVerifier (changed)

Module 03's verifier with one more step: after `decoder.decode` succeeded, `denylist.isDenied(jwt.getId())`. A hit becomes `InvalidAccessTokenException(Reason.REVOKED)`, which the JWT filter and the entry point already know how to answer. The filter itself did not change.

### AuthController and SessionController

Thin: validation, the right status code, `Cache-Control: no-store` on every answer that contains a token, and the two exception handlers (401 for a failed login, 400 `invalid_grant` for a failed refresh). `SessionController` takes a `JwtAuthentication` parameter directly: Spring MVC injects the principal of the request, and only `JwtAuthentication` is ever authenticated in this API.

### TokenCleanupJob

A `@Scheduled` method, hourly by default. It is idempotent: two instances running it at once just delete the same rows. The tests call `cleanUp()` directly after moving the clock.

## 9. Spring Security Internals

### The filter chain

```mermaid
flowchart TB
    R["HTTP request"] --> D["DelegatingFilterProxy"]
    D --> F["FilterChainProxy"]
    F --> SCH["SecurityContextHolderFilter"]
    SCH --> H["HeaderWriterFilter"]
    H --> CO["CorsFilter"]
    CO --> JF["JwtAuthenticationFilter<br/>verify, then denylist"]
    JF --> RCA["RequestCacheAwareFilter,<br/>SecurityContextHolderAwareRequestFilter"]
    RCA --> AN["AnonymousAuthenticationFilter"]
    AN --> SM["SessionManagementFilter (STATELESS)"]
    SM --> ET["ExceptionTranslationFilter"]
    ET --> AZ["AuthorizationFilter<br/>permitAll: login, refresh, logout"]
    AZ --> MVC["DispatcherServlet: AuthController, SessionController, ..."]
```

*Figure 9.1 - Filter chain. The same chain as module 03; the denylist check lives inside the JWT filter's verifier.*

Module 04 adds no filter. The refresh token never reaches a filter as a credential: it travels in the body of a `permitAll` request and is checked by a controller and a service. That is deliberate. Filters decide "who is calling"; the refresh endpoint's caller is anonymous until the service has looked up the token, and even then it issues tokens instead of authenticating the request.

### Request flow: an API call after a logout

```mermaid
flowchart TB
    Q["GET /api/orders<br/>Bearer access token of a logged-out session"] --> JF["JwtAuthenticationFilter.doFilterInternal"]
    JF --> V["AccessTokenVerifier.verify"]
    V --> DEC["NimbusJwtDecoder.decode<br/>signature OK, exp OK, jti present"]
    DEC --> DL{"AccessTokenDenylist.isDenied(jti)"}
    DL -- "true" --> EX["InvalidAccessTokenException(REVOKED)"]
    EX --> CLR["clearContext, log TOKEN rejected"]
    CLR --> EP["JwtAuthenticationEntryPoint.commence"]
    EP --> R401["401, WWW-Authenticate error_description='The access token was revoked'"]
    DL -- "false" --> SC["SecurityContext = JwtAuthentication"]
    SC --> AZ["AuthorizationFilter"]
```

*Figure 9.2 - Request flow. A revoked token never reaches the AuthorizationFilter or a controller.*

The refusal happens inside the JWT filter, exactly like the refusal of an expired token in module 03. The `ExceptionTranslationFilter` is not involved: the filter calls the entry point itself and stops the chain.

### Security flow: inside the refresh

```mermaid
flowchart TB
    IN["POST /api/auth/refresh"] --> AZ["AuthorizationFilter: permitAll"]
    AZ --> CTRL["AuthController.refresh: @Valid body"]
    CTRL --> TX["TokenPairService.refresh<br/>transaction begins (noRollbackFor)"]
    TX --> EXC["RefreshTokenService.exchange<br/>hash, find, checks, markUsed"]
    EXC -- "reuse" --> RV["revoke session + deny jti<br/>(committed)"]
    RV --> ERR["InvalidRefreshTokenException"]
    EXC -- "ok" --> UDS["JpaUserDetailsService.loadUserByUsername"]
    UDS --> CHK["AccountStatusUserDetailsChecker"]
    CHK -- "disabled, locked" --> RV
    CHK -- "ok" --> PAIR["AccessTokenService.issue (sid)<br/>RefreshTokenService.issue"]
    PAIR --> COMMIT["commit"]
    COMMIT --> OUT["200 new pair, no-store"]
    ERR --> H["@ExceptionHandler: 400 invalid_grant"]
```

*Figure 9.3 - Security flow of a refresh. The security decisions happen in services, inside one transaction.*

The `AccountStatusUserDetailsChecker` is the same class the `DaoAuthenticationProvider` uses before it compares a password (module 01). Reusing it means the refresh refuses exactly the accounts the login refuses: disabled (which includes "email not verified", 02.11), locked, expired.

### Sequence: rotation and reuse

```mermaid
sequenceDiagram
    participant A as alice's app
    participant M as mallory
    participant C as AuthController
    participant S as RefreshTokenService
    participant DB as refresh tables
    participant D as AccessTokenDenylist
    A->>C: POST /refresh (R1)
    C->>S: exchange(R1)
    S->>DB: find hash(R1), markUsed
    C-->>A: 200 (A2, R2)
    Note over M: mallory copied R2
    M->>C: POST /refresh (R2)
    C->>S: exchange(R2)
    S->>DB: markUsed(R2)
    C-->>M: 200 (A3, R3)
    A->>C: POST /refresh (R2)
    C->>S: exchange(R2)
    S->>DB: R2 used: revoke session
    S->>D: deny jti of A2, A3
    C-->>A: 400 invalid_grant
    M->>C: POST /refresh (R3)
    C-->>M: 400 invalid_grant (session revoked)
```

*Figure 9.4 - Sequence diagram. The second use of R2 ends the session for both parties.*

### Exception handling: who writes which answer

| Situation | Thrown by | Answered by | Answer |
| --- | --- | --- | --- |
| Access token malformed, forged, expired | `AccessTokenVerifier` (decoder) | `JwtAuthenticationEntryPoint`, called by the JWT filter | 401 invalid / expired |
| Access token on the denylist | `AccessTokenVerifier` (denylist) | the same entry point | 401 "was revoked" |
| No token on `/api/auth/logout-all` | `AuthorizationFilter` | `ExceptionTranslationFilter` → entry point | 401 Bearer challenge |
| erin on `/api/admin/...` | `AuthorizationFilter` | `ProblemDetailsAccessDeniedHandler` | 403 |
| Refresh refused (any reason) | `RefreshTokenService`, `TokenPairService` | `AuthController.refreshFailed` (`@ExceptionHandler`) | 400 invalid_grant |
| Body without `refresh_token` | Bean Validation | Spring MVC problem details | 400 |
| Someone else's session id | `SessionController` | `ResponseStatusException` | 404 |

`InvalidRefreshTokenException` is deliberately *not* an `AuthenticationException`. It happens inside a controller, after the filter chain, and must not trigger the Bearer challenge: the request carried no access token to complain about. The OAuth 2.0 answer for a bad grant is a 400.

### Transactions and the reuse path

Spring's `TransactionInterceptor` decides at the end of a `@Transactional` method whether to commit or roll back. Its default rule: roll back on `RuntimeException` and `Error`. When the inner method (`RefreshTokenService.exchange`) throws, the interceptor of the *inner* method marks the shared transaction "rollback-only" even if the outer method would catch the exception. That is why both services declare `noRollbackFor = InvalidRefreshTokenException.class`: the revocation written just before the exception must survive. `reuseEndsTheWholeSessionForTheThiefAndTheUser` fails as soon as either annotation is removed (Exercise 3).

### What Spring Authorization Server does instead

Module 10 replaces all of this with Spring Authorization Server: the `/oauth2/token` endpoint with `grant_type=refresh_token`, an `OAuth2AuthorizationService` that stores tokens (in memory or with JDBC), refresh token rotation (`reuseRefreshTokens(false)`), and RFC 7009 revocation at `/oauth2/revoke`. The ideas are the ones you built here; the names change. The resource server side (module 09) then validates access tokens with `oauth2ResourceServer().jwt()` instead of our filter.

## Part 4 · Produce

What goes wrong with refresh tokens in real projects, what changes in production, and how to talk about it in an interview.

## 10. Common Mistakes

### 1 · Storing refresh tokens in plain text

> **❌ Wrong approach**
>
> ```text
tokens.save(new StoredRefreshToken(session, value, ...));            // the token itself
tokens.findByValue(request.refreshToken());
```

**Why it happens.** It works, and it is easy to debug. **Risk.** Every copy of the table (backup, replica, support export, SQL injection) is a list of working logins for 7 days.

> **✅ Correct approach**
>
> ```text
tokens.save(new StoredRefreshToken(session, OpaqueTokens.hash(value), ...));
tokens.findByTokenHash(OpaqueTokens.hash(request.refreshToken()));
```

**Verification.** `onlyTheHashOfTheRefreshTokenIsStored`, `aStolenHashIsUseless`.

### 2 · No rotation, or rotation without reuse detection

> **❌ Wrong approach**
>
> ```text
StoredRefreshToken token = tokens.findByTokenHash(hash).orElseThrow();
if (token.isExpired(now)) throw ...;
return issueAccessTokenOnly(token);                                  // same refresh token for 7 days
```

**Why it happens.** Rotation means the client must store a new token after every refresh, which feels like extra work. **Risk.** A stolen refresh token works in parallel with the real one for its whole lifetime, and nobody notices.

> **✅ Correct approach**
>
> ```text
if (token.isUsed()) reuseDetected(session, token);                  // revoke the whole session
if (tokens.markUsed(token.getId(), now) == 0) reuseDetected(session, token);
return issuePair(authentication, session);                           // new refresh token too
```

**Verification.** `aUsedRefreshTokenIsRefused`, `reuseEndsTheWholeSessionForTheThiefAndTheUser`.

### 3 · Rolling back the revocation

> **❌ Wrong approach**
>
> ```java
@Service
@Transactional                                                       // rolls back on every RuntimeException
public class RefreshTokenService {
    private void reuseDetected(...) {
        revoke(session, REUSE_DETECTED);
        throw new InvalidRefreshTokenException(REUSED, "...");         // revoke() is undone
    }
}
```

**Why it happens.** "Throw on error" and "roll back on error" are usually the same thing. Here they are not: the error *is* the reason to write. **Risk.** Reuse is detected, logged, answered with 400, and the thief's session lives on.

> **✅ Correct approach**
>
> ```java
@Transactional(noRollbackFor = InvalidRefreshTokenException.class)  // on BOTH services
```

**Verification.** Remove the attribute from one service and run `RotationTests`: `reuseEndsTheWholeSessionForTheThiefAndTheUser` fails.

### 4 · Check-then-act without a lock

> **❌ Wrong approach**
>
> ```text
if (!token.isUsed()) {
    token.setUsedAt(now);                                            // two threads both get here
    return issuePair(...);
}
```

**Why it happens.** In a single-threaded test it works. **Risk.** Two requests with the same stolen token at the same moment both receive a new pair: the thief gets a session of their own that reuse detection never sees.

> **✅ Correct approach**
>
> ```java
@Query("update StoredRefreshToken t set t.usedAt = :now where t.id = :id and t.usedAt is null")
int markUsed(Long id, Instant now);                                  // the database picks one winner
```

**Verification.** `twoRefreshesWithTheSameTokenAtTheSameMomentCannotBothWin`.

### 5 · Rotation that extends the session forever

> **❌ Wrong approach**
>
> ```text
Instant expiresAt = now.plus(properties.tokenValidity());           // always 7 more days
```

**Why it happens.** A sliding window feels user-friendly. **Risk.** A thief who refreshes once a week keeps a stolen session alive forever; even a password change does not end it unless you revoke explicitly.

> **✅ Correct approach**
>
> ```text
Instant expiresAt = min(now.plus(properties.tokenValidity()), session.getExpiresAt());   // max 30 days
```

**Verification.** `rotationNeverExtendsTheSessionBeyondThirtyDays`, matrix row "Session older than 30 days".

### 6 · Logout that only forgets the token on the client

> **❌ Wrong approach**
>
> ```java
// app
accessToken = null; refreshToken = null;   // "logged out"
```

**Why it happens.** In module 03 it was all you could do. **Risk.** A copy of either token (proxy log, malware, shared computer) keeps working: the refresh token for days.

> **✅ Correct approach**
>
> ```text
POST /api/auth/logout {"refresh_token": "..."}   // session revoked, access tokens denied
accessToken = null; refreshToken = null;
```

**Verification.** `logoutEndsTheSessionAndTheAccessToken`.

### 7 · Revoking the refresh token but not the access token

> **❌ Wrong approach**
>
> ```java
public void revoke(RefreshSession session, RevocationReason reason) {
    session.revoke(reason, now());                                   // and nothing else
}
```

**Why it happens.** The refresh token is the "long" one, so it feels like the only one that matters. **Risk.** After "log out everywhere" or an admin revocation, the attacker still has up to 15 minutes with the access token. That is enough to change the email address and request a password reset.

> **✅ Correct approach**
>
> ```text
for (StoredRefreshToken token : tokens.findWithLiveAccessToken(session.getId(), now)) {
    denylist.deny(token.getAccessTokenJti(), session.getUsername(), token.getAccessTokenExpiresAt(), reason);
}
```

**Verification.** `endingOneSessionStopsItsRefreshTokenAndItsAccessToken`, `theAccessTokensOfEarlierRefreshesAreDeniedToo`.

### 8 · A denylist that never forgets, or is checked first

> **❌ Wrong approach**
>
> ```java
public Jwt verify(String token) {
    if (denylist.contains(token)) throw ...;                         // before the signature, by the whole token
    return decoder.decode(token);
}                                                                    // and no cleanup job
```

**Why it happens.** "Cheapest check first" sounds right. **Risk.** Every random string sent by an attacker costs a database lookup; the table grows forever; full tokens are stored as if they were ids.

> **✅ Correct approach**
>
> ```text
Jwt jwt = decode(token);                                             // genuine first
if (denylist.isDenied(jwt.getId())) throw ...;                       // by jti; rows deleted after exp
```

**Verification.** `theCleanupJobForgetsTokensThatExpiredOnTheirOwn`, `aTokenWithoutJtiCannotBeRevokedSoItIsRefused`.

### 9 · Copying the old roles into the new access token

> **❌ Wrong approach**
>
> ```text
List<String> roles = oldAccessToken.getClaimAsStringList("roles");  // from the token
```

**Why it happens.** It saves a database query. **Risk.** A removed role, a disabled or locked account is never noticed; the session keeps its old rights for 30 days.

> **✅ Correct approach**
>
> ```java
UserDetails user = users.loadUserByUsername(session.getUsername());
accountStatus.check(user);                                           // and use user.getAuthorities()
```

**Verification.** `aDisabledAccountCannotRefresh`, `aNewRoleArrivesWithTheNextRefresh`.

## 11. Production Considerations

### Security risks and best practices

- **TLS everywhere.** Both tokens are bearer credentials. A refresh token seen once on the network is a login for 7 days.
- **Where the client keeps the refresh token.** Mobile apps: the platform's secure storage (Android Keystore, iOS Keychain). Browsers: never `localStorage`, which any injected script can read. Better: an `HttpOnly`, `Secure`, `SameSite=Strict` cookie restricted to `/api/auth`, or a backend for the frontend (BFF) that keeps tokens on the server. A cookie brings CSRF back: see modules 15 and 17.
- **Rate-limit the token endpoints.** Guessing a 256-bit token is hopeless, but the endpoint is open and does a database lookup: limit it per IP to keep it cheap (module 12).
- **Revoke on password change.** When a user changes or resets their password, call `revokeAll(username, ...)`: a password change usually means "I think somebody else is in".
- **Notify on reuse.** A reuse is a strong signal of theft. Production systems email the user or flag the account, not just log a line.
- **Grace period, carefully.** Mobile networks drop answers: the server rotated, the app never got the new token, and its retry looks like reuse. Some providers accept the just-used token again for a few seconds. It weakens reuse detection; if you add it, keep it short and only return the same new pair.

### Performance

- Every API request costs one extra primary-key lookup (`existsById`) in a table that holds at most 15 minutes of revocations. In most systems that is a few hundred rows.
- A cache in front of the denylist (a Bloom filter, or an in-memory set refreshed every few seconds) removes even that, at the cost of a few seconds of delay after a revocation.
- A refresh costs a hash lookup, an update, an insert and a user query: a few milliseconds, every 15 minutes per client.

### Scalability

The access token still scales like in module 03: any instance can verify it. The new state must be shared by every instance: the refresh tables and the denylist live in the database, not in memory, so a refresh can land on any instance. For high traffic the denylist moves to Redis: `SET deny:{jti} 1 EX {seconds until exp}`. Redis deletes the key by itself at `exp`, so the cleanup job is only needed for the session tables.

```mermaid
flowchart TB
    LB["Load balancer, TLS"] --> I1["API instance 1"]
    LB --> I2["API instance 2"]
    LB --> I3["API instance 3"]
    I1 --> DB[("PostgreSQL<br/>users, refresh_session, refresh_token")]
    I2 --> DB
    I3 --> DB
    I1 --> R[("Redis<br/>denylist with TTL")]
    I2 --> R
    I3 --> R
    JOB["Cleanup job<br/>one instance (ShedLock)"] --> DB
```

*Figure 11.1 - Deployment diagram. Shared state for refresh sessions and the denylist; any instance can serve any request.*

With several instances the `@Scheduled` cleanup runs on each of them. That is harmless here (the deletes are idempotent), but a lock such as ShedLock makes it run once.

### Observability, logging and monitoring

- Log: session started, refresh rotated, refresh refused (with the reason), reuse detected (WARN), session revoked (with the reason), token denylisted, cleanup counts. All lines name the user, the `sid` and the `jti`.
- **Never log** a refresh token, an access token or a token hash.
- Metrics worth an alert: reuse detections per hour (theft, or a buggy client), refused refreshes by reason, size of the denylist, sessions per user (an account with 300 sessions is being abused).

### Containerization and cloud deployment

Nothing changes in the image: one jar, a non-root user, `BOOKSHOP_JWT_SECRET` from the environment. H2 in a volume is enough for the tutorial; production uses a managed database, because losing the refresh tables logs every user out (an annoyance, not a breach), and losing the denylist re-enables revoked access tokens for up to 15 minutes (a breach).

### Configuration and secrets

- The lifetimes are business decisions: a banking app might use 5 minutes, 1 day and 7 days; a reading app 15 minutes, 30 days and 90 days. Keep them in configuration (`bookshop.refresh.*`).
- Refresh tokens need no key: they are random and looked up. Rotating the JWT signing key (module 30) does not affect them; a key rotation does invalidate all access tokens, which the refresh endpoint then replaces silently.

### Maintenance and upgrades

- Changing the hash algorithm makes every stored hash unfindable: all users are logged out. Plan it like a password hash migration, or accept the logout.
- When you move to an authorization server (module 10), run both for one refresh lifetime (7 days): old clients refresh at the old endpoint until their tokens expire.
- Flyway scripts V3 and V4 are additive. Rolling the application back to module 03 leaves the tables unused but harmless.

## 12. Interview Preparation

### Beginner questions

**1. What is a refresh token?**

**Short answer:** A long-lived credential that can only be exchanged for a new access token.

**Detailed explanation:** It is issued together with the access token at login and sent only to the token endpoint. The server looks it up on every use, so it can be revoked at any time.

**Real-world context:** Every OAuth 2.0 provider returns `refresh_token` next to `access_token`.

**2. Why not just make the access token live longer?**

**Short answer:** Because an access token cannot be revoked.

**Detailed explanation:** It is accepted on its signature alone, so a stolen long-lived token is a long breach. Short access tokens limit the damage; the refresh token keeps the user logged in.

**Real-world context:** Typical values: 5 to 15 minutes for access tokens, days to weeks for refresh tokens.

**3. What does the client do when the API answers 401 "expired"?**

**Short answer:** It calls the refresh endpoint and repeats the request with the new access token.

**Detailed explanation:** It must keep the new refresh token too (rotation). If the refresh fails with `invalid_grant`, it shows the login screen.

**Real-world context:** HTTP client interceptors (Axios, OkHttp, Angular's HttpInterceptor) implement exactly this "silent refresh".

### Intermediate questions

**4. How should refresh tokens be stored on the server?**

**Short answer:** As a hash (SHA-256), never in plain text.

**Detailed explanation:** A table copy must not contain working credentials. A fast unsalted hash is enough because the token is 256 random bits: it cannot be guessed, and it can be looked up by an index.

**Real-world context:** The same rule applies to API keys, password reset tokens and email verification tokens.

**5. What is refresh token rotation?**

**Short answer:** Every refresh returns a new refresh token and invalidates the old one.

**Detailed explanation:** A token works once. Combined with reuse detection, a stolen token is noticed at the moment the second party uses it.

**Real-world context:** Required for public clients (SPAs, mobile apps) by the OAuth 2.0 Security BCP unless tokens are sender-constrained.

**6. How does logout work with JWT access tokens?**

**Short answer:** Revoke the refresh session on the server and denylist the session's live access tokens by `jti`.

**Detailed explanation:** The denylist only needs entries until each token's `exp`; a cleanup job removes older rows. Without it, the access token works until it expires.

**Real-world context:** "Log out of all devices" buttons in Google, GitHub and banking apps.

### Senior questions

**7. Why revoke the whole family on reuse, and not just the reused token?**

**Short answer:** Because the server cannot tell the thief from the user.

**Detailed explanation:** If the thief refreshed first, the user's request is the "reuse"; revoking only that token would leave the thief's newer token alive. Ending the family is the only safe choice; the cost is one extra login for the real user.

**Real-world context:** Auth0 calls it "automatic reuse detection", Spring Authorization Server and Okta do the same.

**8. Two tabs refresh at the same moment with the same token. What happens, and how do you fix it?**

**Short answer:** One wins, the other looks like reuse and logs the user out. Serialise refreshes on the client.

**Detailed explanation:** The server must use an atomic compare-and-set so that only one wins. On the client, share one refresh promise (or use a lock across tabs with the BroadcastChannel or Web Locks API). Some servers add a few seconds of grace.

**Real-world context:** One of the most frequent production bugs after introducing rotation.

**9. Why does the refresh endpoint load the user again?**

**Short answer:** To notice disabled accounts and role changes.

**Detailed explanation:** The refresh is the moment the server may consult its source of truth without slowing every request. It turns "changes take effect at the next login" into "changes take effect within 15 minutes".

**Real-world context:** Authorization servers re-evaluate consent, account status and claims on every refresh grant.

### Architect questions

**10. Database or Redis for the denylist?**

**Short answer:** Whatever gives a fast key lookup shared by all instances; Redis with a TTL is the common choice at scale.

**Detailed explanation:** The denylist is small, write-rarely, read-always, and every entry has a natural expiry. Redis `SET ... EX` matches that exactly. A database works for moderate traffic and keeps one less system. An in-memory cache in each instance trades a few seconds of delay for zero lookups.

**Real-world context:** Large APIs often combine a local Bloom filter with a shared store.

**11. Can you avoid the denylist entirely?**

**Short answer:** Only by accepting that revocation takes up to one access token lifetime.

**Detailed explanation:** With 1 to 5 minute access tokens many systems accept that delay. Alternatives: token introspection on every request (module 09, fully stateful), sender-constrained tokens (DPoP, mTLS) that make stolen tokens useless, or a per-user "not before" timestamp.

**Real-world context:** Many identity providers offer no access token revocation at all and rely on short lifetimes.

**12. When would you not build refresh tokens yourself?**

**Short answer:** Whenever an authorization server is available.

**Detailed explanation:** Spring Authorization Server, Keycloak or a cloud identity provider implement rotation, revocation (RFC 7009), introspection (RFC 7662), sender-constrained tokens and consent, and are maintained by specialists. A hand-built version is fine for one API with its own login, and for learning.

**Real-world context:** Module 10 builds the same lifecycle with Spring Authorization Server.

## Part 5 · Practice

Change, break, fix and extend the project, then look back at what you learned and forward to module 05.

## 13. Hands-On Exercises

All exercises start from the finished project. Run `./mvnw test` before and after; undo the changes of an exercise before starting the next one.

#### Exercise 1 · A banking profile (Modify)

**Goal.** See every place that depends on the lifetimes.

**Hints.** Set `bookshop.jwt.access-token-validity=5m`, `bookshop.refresh.token-validity=1d`, `bookshop.refresh.session-max-lifetime=7d`. Log in and look at both `expires_in` values. Run the tests.

**Expected result.** `expires_in: 300`, `refresh_token_expires_in: 86400`. The tests that move the clock by days fail: they document the default rules. Update them or put the values back.

#### Exercise 2 · Turn off rotation (Break)

**Goal.** See what reuse detection protects against.

**Hints.** In `RefreshTokenService.exchange`, remove the `isUsed()` check and the `markUsed` call. Refresh twice with the same token.

**Expected result.** Both refreshes succeed: the token works like a password for 7 days. `aUsedRefreshTokenIsRefused` and `reuseEnds...` fail. Undo.

#### Exercise 3 · Lose the revocation (Break)

**Goal.** Watch mistake 3 of Chapter 10 happen.

**Hints.** Change `@Transactional(noRollbackFor = ...)` on `TokenPairService` to plain `@Transactional`. Run `RotationTests` and look at `revoke_reason` in the H2 console.

**Expected result.** `reuseEndsTheWholeSessionForTheThiefAndTheUser` fails: the log says "reuse detected", yet the thief's refresh token still works. Undo.

#### Exercise 4 · Revoke on password change (Extend)

**Goal.** A password change ends every other session.

**Hints.** Add `POST /api/me/password` with the current and the new password. Check the current one with the `AuthenticationManager`, encode the new one, save it, then call `revokeAll(username, ...)` with a new reason `PASSWORD_CHANGED`. Return a new pair for the current device.

**Expected result.** After the change, the old sessions' refresh tokens get 400, their access tokens 401 "revoked"; the device that changed the password keeps working with the new pair.

#### Exercise 5 · A grace period (Modify)

**Goal.** Tolerate a retry after a lost network answer.

**Hints.** In `exchange`, when a used token comes back less than 10 seconds after `used_at`, refuse it with `Reason.REUSED` but do *not* revoke the session. Write a test that moves the clock 5 and 15 seconds.

**Expected result.** Within 10 seconds: 400, session alive. After 10 seconds: 400, session revoked. Discuss: what does a thief gain from those 10 seconds?

#### Exercise 6 · The denylist in memory (Modify)

**Goal.** See that `AccessTokenDenylist` is replaceable.

**Hints.** Replace the repository with a `ConcurrentHashMap<String, Instant>`. `purgeExpired` removes entries whose value is in the past.

**Expected result.** All tests pass. Then start two instances on ports 8080 and 8081, log out on 8080 and call 8081 with the old access token: 200. That is why the denylist must be shared.

#### Exercise 7 · Fix a client that keeps the old token (Fix)

**Goal.** Find a typical client bug.

**Hints.** In `browser-client/index.html`, change `keep(tokens)` to update only `accessToken`. Log in, press "Refresh now" twice.

**Expected result.** The second refresh is a reuse: 400 and logged out; the server log shows `REFRESH reuse detected`. Fix the client by storing both tokens again.

#### Exercise 8 · Notify the user (Extend)

**Goal.** Make reuse visible to the user.

**Hints.** Publish a Spring application event `RefreshTokenReuseDetected(username, sid, client)` in `reuseDetected`. Add a listener that logs "would send an email to ...". Make sure the event is published even though the method throws.

**Expected result.** The journey test's reuse produces exactly one notification line.

### Solutions

**Exercise 4.** The key line is `refreshTokens.revokeAll(username, RevocationReason.PASSWORD_CHANGED)` *before* `tokenPairs.login(...)` for the current device; otherwise the new session would be revoked too. **Exercise 5.** Compare `Duration.between(token.getUsedAt(), now)` with the grace period before calling `reuseDetected`; a thief replaying within 10 seconds gets nothing (400), but a thief who used the copy first keeps a valid pair, because the real client's retry no longer revokes. **Exercise 6.** The map must be a singleton bean field, and `isDenied` must not depend on the cleanup having run. **Exercise 8.** Use `ApplicationEventPublisher.publishEvent` before the `throw`; a plain `@EventListener` runs synchronously, so the line appears before the 400 is written.

## 14. Summary

### What was learned

alice no longer types her password every 15 minutes, and the security team no longer fears a 30-day access token. The access token stayed short and stateless; a second, opaque, server-side token keeps the login alive. Because the server looks that token up, it can refuse it: after a logout, after "this is not my phone", after an administrator's decision, after an account change, and the moment a stolen copy is used twice. A tiny denylist closes the last gap, the 15 minutes an access token would otherwise survive its session.

### Key takeaways

- Two tokens, two jobs: short and stateless for every request, long and revocable for one endpoint.
- A refresh token is a credential: random, hashed in the database, never logged, never in a URL.
- Rotate on every refresh; a used token coming back ends the whole session.
- Give every session an absolute end, or rotation keeps stolen sessions alive forever.
- Revocation must reach the access tokens too: denylist their `jti` until `exp`, then forget them.
- Re-read the user at refresh: disabled accounts and new roles take effect within one access token lifetime.
- Write the revocation even when the request fails: `noRollbackFor`.

### Important classes

Ours: `TokenPairService`, `RefreshTokenService`, `RefreshSession`, `StoredRefreshToken`, `OpaqueTokens`, `AccessTokenDenylist`, `TokenCleanupJob`, `SessionController`. Spring: `AccountStatusUserDetailsChecker`, `UsernamePasswordAuthenticationToken`, `JwtClaimValidator`, `TransactionInterceptor` (through `@Transactional`). JDK: `SecureRandom`, `MessageDigest`.

### Important annotations

`@Transactional(noRollbackFor = ...)`, `@Modifying` with `@Query`, `@ManyToOne`, `@Enumerated`, `@EnableScheduling` and `@Scheduled`, `@ConfigurationProperties`, `@DeleteMapping`, `@PathVariable`, `@JsonProperty`.

### Important design patterns

- **Token family:** a session groups every token rotation creates, so it can be revoked as one.
- **Compare-and-set in the database:** a conditional update instead of read-then-write.
- **Self-expiring denylist:** state that is only needed for a bounded time, with its expiry in the row.
- **Uniform error:** one answer to the client (`invalid_grant`), the reason only in the log.
- **Facade:** `TokenPairService` hides sessions, hashes and denylists behind login, refresh and logout.

## 15. Further Reading

### Specifications

- RFC 6749, The OAuth 2.0 Authorization Framework, section 1.5 (Refresh Token), 5.1 (successful response), 5.2 (`invalid_grant`), 6 (Refreshing an Access Token): [www.rfc-editor.org/rfc/rfc6749#section-6](https://www.rfc-editor.org/rfc/rfc6749#section-6)
- RFC 9700, Best Current Practice for OAuth 2.0 Security, section 4.14 (Refresh Token Protection: rotation and reuse detection): [www.rfc-editor.org/rfc/rfc9700#section-4.14](https://www.rfc-editor.org/rfc/rfc9700#section-4.14)
- RFC 7009, OAuth 2.0 Token Revocation (why logout answers 200/204 for unknown tokens): [www.rfc-editor.org/rfc/rfc7009](https://www.rfc-editor.org/rfc/rfc7009)
- RFC 6750, Bearer Token Usage (the `invalid_token` error): [www.rfc-editor.org/rfc/rfc6750#section-3.1](https://www.rfc-editor.org/rfc/rfc6750#section-3.1)
- RFC 7519, JSON Web Token, the `jti` claim: [www.rfc-editor.org/rfc/rfc7519#section-4.1.7](https://www.rfc-editor.org/rfc/rfc7519#section-4.1.7)
- OAuth 2.0 for Browser-Based Applications (where an SPA should keep tokens): [datatracker.ietf.org/doc/draft-ietf-oauth-browser-based-apps/](https://datatracker.ietf.org/doc/draft-ietf-oauth-browser-based-apps/)

### OWASP

- JSON Web Token Cheat Sheet for Java, "Token explicit revocation by the user" (the denylist): [cheatsheetseries.owasp.org/cheatsheets/JSON_Web_Token_for_Java_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/JSON_Web_Token_for_Java_Cheat_Sheet.html)
- Session Management Cheat Sheet (idle and absolute timeouts): [cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html)
- OWASP ASVS 5.0, V7 Session Management and V9 Self-contained Tokens: [owasp.org/www-project-application-security-verification-standard/](https://owasp.org/www-project-application-security-verification-standard/)
- OWASP API Security Top 10, API2:2023 Broken Authentication: [owasp.org/API-Security/editions/2023/en/0xa2-broken-authentication/](https://owasp.org/API-Security/editions/2023/en/0xa2-broken-authentication/)

### Spring documentation

- Spring Authorization Server reference, token settings (`refreshTokenTimeToLive`, `reuseRefreshTokens`): [docs.spring.io/spring-authorization-server/reference/core-model-components.html](https://docs.spring.io/spring-authorization-server/reference/core-model-components.html)
- Spring Framework reference, Rollback rules of declarative transactions: [docs.spring.io/spring-framework/reference/data-access/transaction/declarative/rolling-back.html](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/rolling-back.html)
- Spring Framework reference, Task scheduling (`@Scheduled`): [docs.spring.io/spring-framework/reference/integration/scheduling.html](https://docs.spring.io/spring-framework/reference/integration/scheduling.html)
- Spring Data JPA reference, Modifying queries: [docs.spring.io/spring-data/jpa/reference/jpa/query-methods.html](https://docs.spring.io/spring-data/jpa/reference/jpa/query-methods.html)

### Other trusted resources

- Auth0 documentation, Refresh Token Rotation: [auth0.com/docs/secure/tokens/refresh-tokens/refresh-token-rotation](https://auth0.com/docs/secure/tokens/refresh-tokens/refresh-token-rotation)
- ShedLock, running a scheduled job on one instance only: [github.com/lukas-krecan/ShedLock](https://github.com/lukas-krecan/ShedLock)

## 16. Next Tutorial

**Next: module 05, Role Based Authorization**, starting with 05.01 Why Authorization.

Modules 03 and 04 answered *who is calling, and for how long*. The token says "alice, roles USER", the refresh keeps those roles current, and revocation ends access when it must. What the roles *allow* is still a handful of `hasRole` lines in `SecurityConfig`. Module 05 looks closely at that: roles versus authorities, `hasRole` and `hasAuthority`, endpoint and service-layer rules, role hierarchies, and permissions stored in the database.

It builds directly on this tutorial: because a refresh re-reads the user, a role granted or removed in module 05 reaches the access token within 15 minutes, without a new login.

> **A problem this project cannot solve yet**
>
> Bob is an administrator, so he can revoke anybody's sessions, including other administrators'. Dave from support would like to end a customer's sessions when the customer calls, but must not see the user list. With one `hasRole("ADMIN")` on `/api/admin/**` that is impossible. Fine-grained rules like "support may revoke sessions of customers only" are what modules 05 and 06 are about.

## Appendix A: Annotation Reference

#### @Transactional(noRollbackFor = ...)

- **Purpose:** Run a service method in one database transaction, and commit it even when a given exception is thrown.
- **Lifecycle:** A proxy opens or joins a transaction before the method and decides commit or rollback after it. Inner methods that join an outer transaction can mark it rollback-only.
- **Example:** `@Transactional(noRollbackFor = InvalidRefreshTokenException.class) public class RefreshTokenService`
- **Common mistake:** Setting it on the outer service only: the inner service's interceptor still marks the transaction rollback-only.
- **Related:** `rollbackFor`, `readOnly`, `propagation`.

#### @Modifying, @Query

- **Purpose:** Run a JPQL `update` or `delete` from a Spring Data repository and return the number of rows changed.
- **Lifecycle:** Executed directly in the database, bypassing the persistence context; `flushAutomatically` writes pending changes first, `clearAutomatically` empties the context afterwards.
- **Example:** `@Modifying @Query("update StoredRefreshToken t set t.usedAt = :now where t.id = :id and t.usedAt is null") int markUsed(Long id, Instant now);`
- **Common mistake:** Using the entity loaded before the update afterwards: it still shows the old values.
- **Related:** `@Lock`, `@Version` (optimistic locking).

#### @EnableScheduling, @Scheduled

- **Purpose:** Run `TokenCleanupJob.cleanUp` on a cron schedule.
- **Lifecycle:** `@EnableScheduling` registers a post-processor at startup; every `@Scheduled` method is then run by a task scheduler thread.
- **Example:** `@Scheduled(cron = "${bookshop.refresh.cleanup-cron}") public void cleanUp()`
- **Common mistake:** Forgetting `@EnableScheduling`: the method is never called, and nothing fails.
- **Related:** `fixedRate`, `fixedDelay`, ShedLock's `@SchedulerLock`.

#### @ManyToOne, @JoinColumn

- **Purpose:** Every `StoredRefreshToken` belongs to one `RefreshSession`.
- **Lifecycle:** Lazy: the session is loaded when first used, or at once with `join fetch`.
- **Example:** `@ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "session_id") private RefreshSession session;`
- **Common mistake:** Touching a lazy association outside a transaction (`LazyInitializationException`).
- **Related:** `@OneToMany`, `FetchType`.

#### @Enumerated(EnumType.STRING)

- **Purpose:** Store `RevocationReason` as its name (`REUSE_DETECTED`) instead of its position.
- **Lifecycle:** Converted on every read and write.
- **Example:** `@Enumerated(EnumType.STRING) @Column(name = "revoke_reason") private RevocationReason revokeReason;`
- **Common mistake:** The default `ORDINAL`: adding a value in the middle of the enum silently changes the meaning of every stored row.
- **Related:** `@Convert`.

#### @ConfigurationProperties, @ConfigurationPropertiesScan

- **Purpose:** Bind `bookshop.refresh.*` to `RefreshProperties` (and, as before, `bookshop.jwt.*` and `bookshop.cors.*`).
- **Lifecycle:** Bound once at startup; `7d` becomes a `Duration`.
- **Example:** `@ConfigurationProperties("bookshop.refresh") public record RefreshProperties(Duration tokenValidity, Duration sessionMaxLifetime, Duration retention)`
- **Common mistake:** A missing property gives `null`, and the first login fails with a `NullPointerException`.
- **Related:** `@Value`.

#### @RestController, @PostMapping, @GetMapping, @DeleteMapping, @PathVariable, @RequestBody

- **Purpose:** The endpoints: login, refresh, logout, logout-all, my sessions, end a session, admin revocation.
- **Lifecycle:** Reached only after the security filter chain passed the request.
- **Example:** `@DeleteMapping("/api/me/sessions/{id}") public ResponseEntity<Void> revoke(@PathVariable String id, JwtAuthentication authentication)`
- **Common mistake:** Accepting the refresh token as `@RequestParam`: it then may come in the URL.
- **Related:** `@ResponseStatus`, `ResponseEntity`.

#### @Valid, @NotBlank

- **Purpose:** A refresh or logout body without `refresh_token` is a 400 before any service runs.
- **Lifecycle:** Checked by Spring MVC while binding the body.
- **Example:** `public record RefreshRequest(@NotBlank @JsonProperty("refresh_token") String refreshToken)`
- **Common mistake:** Forgetting `@Valid` on the parameter: the constraint is never evaluated.
- **Related:** `@Validated`.

#### @ExceptionHandler

- **Purpose:** Turn `InvalidRefreshTokenException` into `400 invalid_grant`, and `AuthenticationException` at login into one 401.
- **Lifecycle:** Called by Spring MVC when a handler method of the same controller throws.
- **Example:** `@ExceptionHandler(InvalidRefreshTokenException.class) ResponseEntity<ProblemDetail> refreshFailed(...)`
- **Common mistake:** Making the refresh exception an `AuthenticationException` and expecting the entry point to answer: inside a controller, Spring Security's filters do not see it.
- **Related:** `@RestControllerAdvice`.

#### @JsonProperty

- **Purpose:** Use the OAuth 2.0 names: `access_token`, `refresh_token`, `expires_in`, `refresh_token_expires_in`.
- **Lifecycle:** Read by Jackson when the record is written or read.
- **Example:** `@JsonProperty("refresh_token") String refreshToken`
- **Common mistake:** camelCase names (`refreshToken`): standard OAuth clients do not find them.
- **Related:** `@JsonNaming`.

#### @Entity, @Table, @Id, @GeneratedValue, @Column

- **Purpose:** Map `RefreshSession`, `StoredRefreshToken` and `DeniedAccessToken` to the Flyway tables.
- **Lifecycle:** Hibernate validates the mapping against the schema at startup (`ddl-auto=validate`).
- **Example:** `@Column(name = "token_hash", nullable = false, length = 64, columnDefinition = "char(64)")`
- **Common mistake:** A column type that differs from the script: the application does not start.
- **Related:** Flyway migrations, `@Index`.

#### @AuthenticationPrincipal, @Service, @Component, @Configuration, @Bean, @EventListener, @SpringBootApplication

- **Purpose:** As in module 03: the user name from the token, beans found by the component scan, the filter chain and its collaborators, the security log lines, the application.
- **Lifecycle:** Unchanged.
- **Example:** `public List<Order> myOrders(@AuthenticationPrincipal String username)`
- **Common mistake:** See the reference cards of tutorial 03.01.
- **Related:** Tutorial 03.01, Appendix A.

#### @SpringBootTest, @AutoConfigureMockMvc, @ActiveProfiles, @Import, @ParameterizedTest, @CsvSource

- **Purpose:** The whole application with an in-memory database and a movable clock; one test per row of the behaviour matrix.
- **Lifecycle:** One application context, cached and shared by all test classes with the same configuration.
- **Example:** `@CsvSource({"just logged in, 200, 200", "refresh token reused, 401, 400"})`
- **Common mistake:** Forgetting that the cached context shares one database: a test that disables erin must enable her again.
- **Related:** `@DirtiesContext`.

## Appendix B: Class Reference

#### TokenPairService (ours)

- **Purpose:** The token lifecycle: login, refresh, logout, logout everywhere.
- **Methods:** `login(Authentication, String)`, `refresh(String)`, `logout(String, String)`, `logoutEverywhere(String)`.
- **Relationships:** Uses `AccessTokenService`, `RefreshTokenService`, `UserDetailsService`; used by `AuthController`.
- **Usage:** `TokenResponse.of(tokenPairs.refresh(request.refreshToken()))`

#### RefreshTokenService (ours)

- **Purpose:** Sessions and refresh tokens: start, issue, exchange (rotation and reuse detection), revoke, list, purge.
- **Methods:** `startSession`, `issue`, `exchange`, `revoke`, `revokeAll`, `activeSessions`, `session`, `sessionOf`, `purgeEnded`.
- **Relationships:** Uses both repositories and `AccessTokenDenylist`; used by `TokenPairService`, `SessionController`, `TokenCleanupJob`.
- **Usage:** `refreshTokens.revokeAll("erin", RevocationReason.ADMIN_REVOKED)`

#### RefreshSession, StoredRefreshToken (ours)

- **Purpose:** One login on one device; one refresh token of it, by hash.
- **Methods:** `isActive(now)`, `isRevoked()`, `getRevokeReason()`; `isUsed()`, `isExpired(now)`, `getAccessTokenJti()`.
- **Relationships:** `StoredRefreshToken` → `RefreshSession` (many to one); both stored by their repositories.
- **Usage:** `if (token.isUsed()) reuseDetected(session, token);`

#### OpaqueTokens (ours)

- **Purpose:** Generate a refresh token and hash it.
- **Methods:** `generate()` (32 bytes from `SecureRandom`, Base64URL), `hash(String)` (SHA-256, hex).
- **Relationships:** Used by `RefreshTokenService`.
- **Usage:** `tokens.findByTokenHash(OpaqueTokens.hash(value))`

#### AccessTokenDenylist, DeniedAccessToken (ours)

- **Purpose:** Revoked access tokens, by `jti`, until their `exp`.
- **Methods:** `deny(jti, username, expiresAt, reason)`, `isDenied(jti)`, `purgeExpired()`.
- **Relationships:** Written by `RefreshTokenService.revoke`, read by `AccessTokenVerifier`, cleaned by `TokenCleanupJob`.
- **Usage:** `if (denylist.isDenied(jwt.getId())) throw new InvalidAccessTokenException(Reason.REVOKED, ...)`

#### InvalidRefreshTokenException, RevocationReason (ours)

- **Purpose:** Why a refresh was refused (UNKNOWN, EXPIRED, SESSION_EXPIRED, REVOKED, REUSED, ACCOUNT_DISABLED); why a session ended (LOGOUT, LOGOUT_ALL, USER_REVOKED, ADMIN_REVOKED, REUSE_DETECTED, ACCOUNT_DISABLED).
- **Methods:** `getReason()`.
- **Relationships:** The exception is answered by `AuthController.refreshFailed`; the reason is stored on the session and in the denylist.
- **Usage:** `throw new InvalidRefreshTokenException(Reason.REUSED, "refresh token reused")`

#### TokenCleanupJob (ours)

- **Purpose:** Delete expired denylist rows and sessions that ended longer than the retention ago.
- **Methods:** `cleanUp()`.
- **Relationships:** Calls `AccessTokenDenylist.purgeExpired` and `RefreshTokenService.purgeEnded`.
- **Usage:** Scheduled hourly; tests call it directly.

#### AccessTokenService, AccessTokenVerifier, InvalidAccessTokenException (changed)

- **Purpose:** Issue access tokens with `sid`; verify them including the denylist; the new reason `REVOKED`.
- **Methods:** `issue(Authentication, String sessionId)`; `verify(String)`; `Reason.description()`.
- **Relationships:** As in module 03, plus `AccessTokenDenylist`.
- **Usage:** `accessTokens.issue(authentication, session.getId())`

#### AccountStatusUserDetailsChecker (Spring Security)

- **Purpose:** Throw `LockedException`, `DisabledException`, `AccountExpiredException` or `CredentialsExpiredException` for a `UserDetails` that may not log in.
- **Methods:** `check(UserDetails)`.
- **Relationships:** The same checks the `DaoAuthenticationProvider` runs at login; used by `TokenPairService.refresh`.
- **Usage:** `accountStatus.check(users.loadUserByUsername(name))`

#### UsernamePasswordAuthenticationToken (Spring Security)

- **Purpose:** At login: the unauthenticated request for the `AuthenticationManager`. At refresh: an authenticated `Authentication` with the current authorities, without a password.
- **Methods:** `unauthenticated(principal, credentials)`, `authenticated(principal, credentials, authorities)`.
- **Relationships:** Passed to `AccessTokenService.issue`, which reads the name and the roles.
- **Usage:** `UsernamePasswordAuthenticationToken.authenticated(user.getUsername(), null, user.getAuthorities())`

#### JwtClaimValidator (Spring Security)

- **Purpose:** Check one claim with a predicate; module 04 requires `jti`.
- **Methods:** `new JwtClaimValidator<>(claimName, predicate)`, `validate(Jwt)`.
- **Relationships:** Part of the `DelegatingOAuth2TokenValidator` of `JwtConfig`.
- **Usage:** `new JwtClaimValidator<String>(JwtClaimNames.JTI, jti -> jti != null && !jti.isBlank())`

#### SecureRandom, MessageDigest (JDK)

- **Purpose:** Unpredictable token bytes; the SHA-256 hash.
- **Methods:** `nextBytes(byte[])`; `MessageDigest.getInstance("SHA-256").digest(bytes)`.
- **Relationships:** Used by `OpaqueTokens`.
- **Usage:** `RANDOM.nextBytes(bytes)`
