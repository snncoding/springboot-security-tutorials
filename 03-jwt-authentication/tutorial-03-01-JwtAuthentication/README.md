# 03.01 - JWT Authentication

**Spring Security From Beginner To Architect** · Module 03 JWT Authentication · Step 1 of 1

Module 03 in one tutorial: what a JWT is, its claims, how the server generates and validates it, a login API that issues it, a filter that reads it, the SecurityContext built from it, expiration, error handling, and why a stateless API can switch CSRF off but needs CORS. Everything joins into the bookshop's API for apps.

| Material | Where |
|---|---|
| Guide (EN) | [docs/tutorial-03-01-guide.pdf](docs/tutorial-03-01-guide.pdf) |
| Guide (TR) | [docs/tutorial-03-01-guide-tr.pdf](docs/tutorial-03-01-guide-tr.pdf) |
| Postman | [postman/collection.json](postman/collection.json), [postman/environment.json](postman/environment.json) |
| Extra docs | [docs/](docs/) |

Quick start (users `alice` / `alice-password` (USER), `bob` / `bob-password` (USER, ADMIN), `dave` / `dave-password` (SUPPORT), `erin` / `bücher:2026` (USER), `carol` / `carol-password` (disabled), `frank` / `frank-password` (locked), `gina` / `gina-password` (email not verified); log in with `POST http://localhost:8080/api/auth/login` and send the token as `Authorization: Bearer <token>`; the database is the file `./data/bookshop.mv.db`, delete `data/` for a fresh start):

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

Before any code: why an API for apps cannot use the website's session, who calls the API, and what the finished API answers.

## 1. The Story

### The bookshop gets an app

At the end of module 02 the bookshop had a complete website for people: a login page, a session cookie, remember-me, users in a database, registration and password reset. Customers like it. Then the mobile team arrives with a request, and a little later the frontend team arrives with another one.

- **"We have no login page."** The mobile app draws its own login screen. It wants to send a user name and a password *once*, as JSON, and get "something" back that it can send with every following request.
- **"We have no cookie jar."** The app's HTTP client does not keep cookies the way a browser does. And the app must not ask the user for the password again on every request.
- **"We do not want a CSRF token."** The app has no HTML forms. A hidden `_csrf` field makes no sense in a native app.
- **"We run on another origin."** The new single-page application (SPA) is served from `http://localhost:5173` during development and from a CDN in production. Its JavaScript calls the API on `http://localhost:8080`, and the browser blocks the answers.
- **"We have ten instances."** The operations team runs the API on several servers behind a load balancer. A session lives in the memory of one server; the next request may land on another one.
- **"And when does it end?"** The security team asks how long "something" stays valid, what happens when it is stolen, and how the app learns that it must log in again.

The answer to all of these is a **token**: a short piece of text the server signs at login and the client sends in a header. The standard format for it is the JSON Web Token, JWT (pronounced "jot"). These are the eleven topics of module 03.

### Why the problems exist

A session is a promise kept by the *server*: "I remember that the browser with cookie `F294...` is alice". The browser only carries a random number; all the knowledge sits in the server's memory. That works for one server and one browser. It works less well for apps without cookies, for many servers, and for other origins.

A token turns the promise around. The server writes everything it needs to know into the token ("this is alice, she is a customer, valid until 12:03"), signs it, and gives it to the client. On every request the client brings the token back, and the server only checks the signature. The server remembers nothing. Any instance with the key can check any token. That is what **stateless** means.

> **An everyday analogy**
>
> A session is a coat check: you get a numbered ticket, and your coat stays at the counter. Only that counter can give it back. A JWT is a festival wristband: printed with your name, your ticket type ("VIP") and the date, and sealed so it cannot be opened and closed again. Every gate can read it and check the seal; no gate needs to call the box office. But a wristband cannot be taken back once it is on your wrist: it simply stops being valid after the festival day. That is why our tokens live for 15 minutes.

### What happens if we ignore it

- **Passwords on every request.** Without a token the app must send the password with every call (HTTP Basic, module 01) and keep it in its memory or storage. One leak exposes the password itself, for every system where the user reused it.
- **Forged tokens.** A token that is not signed, or whose signature is not checked, is a note anybody can write. "I am bob, the administrator" is one Base64 string away.
- **Tokens that never expire.** A stolen token without `exp` works forever. There is no session to invalidate.
- **Secrets in the payload.** A JWT is signed, not encrypted. Email addresses, internal ids or a password hash put into it are readable by anybody who sees the token.
- **Error messages that help attackers, or confuse clients.** "Invalid signature with key 2" helps an attacker; a plain 403 for an expired token leaves the app unsure whether to log in again.
- **CSRF disabled for the wrong reason, CORS opened too wide.** Turning CSRF off is right only when no cookie authenticates a request. Allowing every origin with `*` lets any website read the API's answers.

### Real-world examples

- **Mobile banking and shopping apps.** Log in once, then an access token in the `Authorization` header; after a few minutes the app silently gets a new one (module 04).
- **Single-page applications.** React, Angular or Vue frontends that call a REST API on another origin.
- **Microservices.** A gateway checks the token once, and the services behind it read the same claims (modules 09 and 19).
- **Identity providers.** Keycloak, Entra ID, Okta and Auth0 issue JWT access tokens and ID tokens; the format of this tutorial is the same one they use (modules 08 to 10).

### Common use cases

- A login endpoint that checks the password and answers with a signed access token.
- A filter that reads `Authorization: Bearer <token>`, verifies the token and sets the `SecurityContext`.
- Roles in a claim, checked with `hasRole(...)` exactly as before.
- Short expiry, and clear 401 answers that tell the client to log in again.
- A stateless filter chain: no session, CSRF off, CORS on for known browser clients.

### When NOT to use what we build here

> **Know the limits**
>
> A server-rendered website for people is better served by the session of module 02. A JWT in the browser has to be stored somewhere: in JavaScript memory it is lost on reload, in `localStorage` it can be read by any injected script (module 17), and in a cookie it brings CSRF back. Use a session when you can.
>
> This tutorial issues and checks its own tokens with one shared secret (HS256). That is right for one service that does both. As soon as other services must check the tokens, or a dedicated identity provider issues them, use asymmetric keys and Spring's resource server support: module 09 (OAuth2 Resource Server) and module 10 (Authorization Server). Do not build your own identity provider from this tutorial.
>
> The access tokens here cannot be revoked and are not refreshed: after 15 minutes the user logs in again. Refresh tokens, rotation, revocation and logout are module 04.

> **Teaser**
>
> alice receives her token, decodes it in her browser's console, and sees `"roles":["USER"]` in plain text. She changes it to `"roles":["ADMIN","USER"]`, encodes it again and sends it. The text is perfectly valid JSON, the format is perfectly valid JWT. What exactly stops her?

## 2. What We Are Building

### Learning objectives

After this tutorial you will be able to:

1. Take a JWT apart by hand, explain what the header, payload and signature are, and why "decoded" is not "verified".
2. Choose the claims of an access token (`iss`, `sub`, `aud`, `iat`, `exp`, `jti`, roles) and keep secrets out of it.
3. Generate signed tokens with Spring Security's `JwtEncoder` and validate them with a `JwtDecoder` that pins the algorithm and checks issuer, audience and expiry.
4. Build a login API that issues a token, and a `OncePerRequestFilter` that turns a Bearer token into an authenticated `SecurityContext` for one request.
5. Handle expiration with a configurable lifetime and clock skew, and answer every refusal with the right status, a problem+json body and the RFC 6750 `WWW-Authenticate` header.
6. Explain why CSRF protection can be switched off for this API, and configure CORS so a browser application on another origin can call it.

### Actors

| Actor | Who | What they do |
| --- | --- | --- |
| alice, erin | customers (USER) | log in in the app, read the catalogue, place and list orders |
| bob | administrator (USER, ADMIN) | everything, plus the list of users |
| dave | support (SUPPORT) | reads the support tickets; places no orders |
| carol, frank, gina | disabled, locked, not verified | cannot log in, and get no token |
| The mobile app | a client without cookies | sends the token in the `Authorization` header |
| The SPA | JavaScript on `http://localhost:5173` | calls the API from another origin: needs CORS |
| mallory | an attacker | edits tokens, signs them with her own key, removes the signature, replays expired tokens |

### Endpoints

| Method | Path | Who may call it | Step |
| --- | --- | --- | --- |
| POST | `/api/auth/login` | everybody; answers a token for a correct password | 03.05 |
| POST | `/api/public/jwt/decode` | everybody; decodes, never verifies | 03.01 |
| GET | `/api/public/books` | everybody |  |
| GET | `/api/me`, `/api/me/claims`, `/api/me/name` | any valid token | 03.02, 03.07 |
| GET, POST | `/api/orders` | role USER | 03.10 |
| GET | `/api/support/tickets` | role SUPPORT or ADMIN |  |
| GET | `/api/admin/users` | role ADMIN |  |

### Expected behaviour

- A correct login answers `200` with `access_token`, `token_type: Bearer` and `expires_in: 900`. A wrong password, an unknown user, a disabled, locked or unverified account all get the *same* `401`.
- A request with a valid token is authenticated as the token's user, with the token's roles. No session and no cookie are created.
- A request without a token is anonymous: public endpoints answer, protected endpoints answer `401` with `WWW-Authenticate: Bearer`.
- A request with a token that is forged, changed, unsigned, for another audience or expired answers `401` with `error="invalid_token"`, even on a public endpoint.
- A valid token without the needed role answers `403`.
- A POST needs no CSRF token. A browser on `http://localhost:5173` may call the API; a browser on any other origin may not read the answers.

### Where this tutorial sits

**Before:** module 01 (HTTP Basic, the filter chain, the AuthenticationManager, roles, the entry point and the access denied handler) and module 02 (form login, sessions, users in a database). **This tutorial:** all of module 03. **Next:** 04.01 Refresh Fundamentals, which keeps users logged in longer than 15 minutes without longer-lived access tokens.

### The reader's view

```mermaid
flowchart TB
    APP["The app: user name and password"] --> LOGIN["POST /api/auth/login"]
    LOGIN --> OK{"Password correct<br/>and account active?"}
    OK -- "no" --> E401["401 Invalid username or password."]
    OK -- "yes" --> TOKEN["200: access_token, valid 15 minutes"]
    TOKEN --> CALL["Every request:<br/>Authorization: Bearer access_token"]
    CALL --> CHECK{"Token genuine,<br/>not expired?"}
    CHECK -- "no" --> AGAIN["401 invalid_token:<br/>log in again"]
    CHECK -- "yes" --> ROLE{"Role allows<br/>the endpoint?"}
    ROLE -- "yes" --> R200["200 the data"]
    ROLE -- "no" --> R403["403"]
    AGAIN --> APP
```

*Figure 2.1 - Reader perspective. One login, then a token on every request until it expires.*

The client sees one exchange of a password for a token, then a loop: send the token, get the data. The loop ends with a 401 that says "invalid_token", and the client goes back to the login.

### High-level architecture

```mermaid
flowchart TB
    APP["Mobile app"] --> API
    SPA["SPA on localhost:5173"] --> API
    API["Bookshop API<br/>stateless SecurityFilterChain"] --> LOGIN["Login API<br/>checks the password, signs a token"]
    API --> FILTER["JWT filter<br/>verifies the token on every request"]
    LOGIN --> DB[("H2: users and roles")]
    LOGIN --> KEY["Signing key<br/>HS256 secret"]
    FILTER --> KEY
    FILTER --> CTRL["Controllers<br/>books, orders, support, admin"]
```

*Figure 2.2 - Architecture. The database is used at login only; every other request needs nothing but the key.*

Two parts use the key: the login API signs with it, the JWT filter verifies with it. Only the login talks to the database. Every instance of the API that has the key can serve any request.

## 3. See the Final Result First

Start the finished project with `./mvnw spring-boot:run`. The examples use curl; the token is long, so the snippets keep it in a shell variable. The same requests are in the Postman collection (`postman/collection.json`).

### Without a token, the API asks for one

```bash
curl -i http://localhost:8080/api/me
HTTP/1.1 401
WWW-Authenticate: Bearer realm="bookshop"
Content-Type: application/problem+json;charset=UTF-8

{"type":"about:blank","title":"Unauthorized","status":401,
 "detail":"Authentication is required. Send an access token: Authorization: Bearer <token>",
 "instance":"/api/me"}
```

No redirect to a login page, no cookie: a JSON answer and a challenge that names the scheme the API expects. The catalogue at `/api/public/books` answers without a token.

### Log in once, get a token

```bash
curl -i -H 'Content-Type: application/json' \
     -d '{"username":"alice","password":"alice-password"}' http://localhost:8080/api/auth/login
HTTP/1.1 200
Cache-Control: no-store
Pragma: no-cache
Content-Type: application/json

{"access_token":"eyJraWQiOiJXNk9r...IiwiYWxnIjoiSFMyNTYifQ.eyJzdWIiOiJhbGljZSIsImF1ZCI6...In0.PDy4hbokWq0lz3eg...",
 "token_type":"Bearer","expires_in":900,"expires_at":"2026-12-14T12:03:19Z"}
```

Three things to notice: the token is three dot-separated strings; it is valid for 900 seconds (15 minutes); and the answer has **no** `Set-Cookie` header. The server forgot alice the moment it sent the answer.

### Look inside: anybody can

```text
TOKEN=$(curl -s -H 'Content-Type: application/json' \
  -d '{"username":"alice","password":"alice-password"}' http://localhost:8080/api/auth/login | jq -r .access_token)
echo $TOKEN | cut -d. -f2 | base64 -d 2>/dev/null
{"sub":"alice","aud":"bookshop-clients","roles":["USER"],"iss":"http://localhost:8080",
 "exp":1797249799,"iat":1797248899,"jti":"29e36389-1788-4172-b72a-b7f65f69aa35"}
```

The payload is plain JSON. No key was needed to read it. The project has an endpoint that does the same, `POST /api/public/jwt/decode`; it answers with `"verified": false`, because decoding checks nothing.

### Send it back with every request

```bash
curl -s -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/me
{"username":"alice","authorities":["ROLE_USER"],"authenticationType":"JwtAuthentication",
 "tokenId":"29e36389-1788-4172-b72a-b7f65f69aa35","issuedAt":"2026-12-14T11:48:19Z","expiresAt":"2026-12-14T12:03:19Z"}

curl -s -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
     -d '{"isbn":"978-1-61729-875-6","quantity":1}' http://localhost:8080/api/orders
{"id":1001,"customer":"alice","isbn":"978-1-61729-875-6","quantity":1,"createdAt":"2026-12-14T11:48:25Z"}
```

The POST has no CSRF token, and it works. The customer of the order is alice: the server took the name from the token, not from the body.

### Wrong role, wrong password: 403 and 401

```bash
curl -i -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/admin/users
HTTP/1.1 403
{"type":"about:blank","title":"Forbidden","status":403,
 "detail":"You are authenticated, but you may not access this resource.","instance":"/api/admin/users"}

curl -i -H 'Content-Type: application/json' -d '{"username":"frank","password":"frank-password"}' \
     http://localhost:8080/api/auth/login
HTTP/1.1 401
{"detail":"Invalid username or password.","instance":"/api/auth/login","status":401,"title":"Unauthorized"}
```

frank's password is right, but his account is locked. The answer is the same as for a wrong password. The log is honest:

```text
LOGIN success: user=alice
TOKEN issued: user=alice jti=29e36389-1788-4172-b72a-b7f65f69aa35 expiresAt=2026-12-14T12:03:19Z
AUTHORIZATION denied: user=alice target=GET /api/admin/users
LOGIN failed: user=frank reason=LockedException
```

### mallory edits a token: refused

mallory takes alice's token, decodes the payload, changes `"roles":["USER"]` to `"roles":["ADMIN","USER"]`, encodes it again and keeps alice's signature. Or she signs her own token with her own key. Or she removes the signature and writes `"alg":"none"` into the header.

```bash
curl -i -H "Authorization: Bearer $TAMPERED" http://localhost:8080/api/admin/users
HTTP/1.1 401
WWW-Authenticate: Bearer realm="bookshop", error="invalid_token", error_description="The access token is invalid"
{"type":"about:blank","title":"Unauthorized","status":401,"detail":"The access token is invalid","instance":"/api/admin/users"}
```

All three get the same answer. The log has the detail that the client does not see:

```text
TOKEN rejected: reason=INVALID detail=An error occurred while attempting to decode the Jwt: Signed JWT rejected: Invalid signature target=GET /api/admin/users
TOKEN rejected: reason=INVALID detail=Unsupported algorithm of none target=GET /api/me
```

### Fifteen minutes later

```bash
curl -i -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/orders
HTTP/1.1 401
WWW-Authenticate: Bearer realm="bookshop", error="invalid_token", error_description="The access token expired"
{"type":"about:blank","title":"Unauthorized","status":401,"detail":"The access token expired","instance":"/api/orders"}
```

The app reads "expired" and shows the login screen again. (In module 04 it will quietly use a refresh token instead.) You do not have to wait 15 minutes to see this: `ExpirationTests` moves a clock forward.

### A browser on another origin

```bash
curl -i -X OPTIONS -H 'Origin: http://localhost:5173' -H 'Access-Control-Request-Method: POST' \
     -H 'Access-Control-Request-Headers: authorization, content-type' http://localhost:8080/api/orders
HTTP/1.1 200
Access-Control-Allow-Origin: http://localhost:5173
Access-Control-Allow-Methods: GET,POST,PUT,DELETE
Access-Control-Allow-Headers: authorization, content-type
Access-Control-Expose-Headers: WWW-Authenticate
Access-Control-Max-Age: 3600

curl -i -X OPTIONS -H 'Origin: https://evil.example' -H 'Access-Control-Request-Method: POST' \
     http://localhost:8080/api/orders
HTTP/1.1 403
Invalid CORS request
```

Before the SPA's JavaScript may send a request with an `Authorization` header, the browser asks the API with an `OPTIONS` "preflight". The API allows its own SPA and refuses everybody else. The preflight carries no token, and it does not need one.

> *Screenshot placeholder: browser-client/index.html served on http://localhost:5173, after "Log in" and "GET /api/me", showing the 200 answer with alice's user name.*

### The whole picture

The access matrix of the API. Every token comes from a real login (Step 11).

| Caller | /api/public/books | /api/me | /api/orders | /api/support/tickets | /api/admin/users |
| --- | --- | --- | --- | --- | --- |
| no token | 200 | 401 | 401 | 401 | 401 |
| alice, erin | 200 | 200 | 200 | 403 | 403 |
| bob | 200 | 200 | 200 | 200 | 200 |
| dave | 200 | 200 | 403 | 200 | 403 |
| expired token | 401 | 401 | 401 | 401 | 401 |
| forged token | 401 | 401 | 401 | 401 | 401 |

carol, frank and gina never get a token, so they are "no token". A broken or expired token is refused even on the public catalogue: the client believes it is logged in, and it must learn that it is not.

> **Checkpoint #1**
>
> **Question.** alice's token was readable with `base64 -d`, and mallory changed it with the same tool. Why did the changed token get a 401, while alice's own token keeps working?
>
> **Answer.** The third part of the token is a signature over the first two, computed with a key only the server knows. Changing one character of the payload makes the signature wrong, and mallory cannot compute a new one without the key. Reading needs no key; writing does. That is the whole security of a signed JWT, and it is why the key must stay secret.

## Part 2 · Build

From the website of module 02 to a stateless API: eleven steps, each one runnable.

## 4. Project Setup

Module 03 is about apps, so the project leaves the pages, forms, remember-me and mail of module 02 behind. What we keep: the users table with the same seven people and passwords, `JpaUserDetailsService`, `PasswordConfig`, `Roles`, the `SecurityEventLogger`, and the problem+json answers of 01.09. What is new: everything about the token.

### Technology stack

| Technology | Version | Role in this tutorial |
| --- | --- | --- |
| Java | 21 | Language; records for requests, answers and properties. |
| Spring Boot | 4.2 | Application, auto-configuration of MVC, JPA, Flyway, H2, Jackson 3. |
| Spring Security | 7.x | The filter chain, the AuthenticationManager, authorization. |
| spring-security-oauth2-jose | 7.x | **New.** `JwtEncoder`, `JwtDecoder`, `Jwt`, the claim validators. |
| Nimbus JOSE + JWT | 10.x | **New**, brought by the dependency above: the library that signs, parses and verifies. |
| H2, Flyway, Spring Data JPA |  | The users table of module 02, read at login. |
| springdoc-openapi | 3.2 | Swagger UI with an "Authorize" button for the Bearer token. |
| JUnit 5, MockMvc, spring-security-test |  | 105 tests; a movable clock for expiration. |

### Dependencies

One new dependency, and it is deliberately not a starter:

```xml
<!-- New in module 03: JwtEncoder, JwtDecoder, Jwt and the claim validators, on top of Nimbus JOSE + JWT.
     Only the token library: the resource server (oauth2ResourceServer) is module 09. -->
<dependency>
    <groupId>org.springframework.security</groupId>
    <artifactId>spring-security-oauth2-jose</artifactId>
</dependency>
```

It adds the classes in `org.springframework.security.oauth2.jwt`: `JwtEncoder` and `NimbusJwtEncoder` (sign), `JwtDecoder` and `NimbusJwtDecoder` (parse and verify), `Jwt` (a verified token with its claims), `JwtClaimsSet` and `JwsHeader` (what to sign), and validators such as `JwtTimestampValidator` and `JwtIssuerValidator`. Spring Boot auto-configures **nothing** from it on its own: we create the encoder and decoder ourselves, which is the point of this module.

> **Why not the resource server starter?**
>
> `spring-boot-starter-oauth2-resource-server` would give us a ready-made `BearerTokenAuthenticationFilter` with one line, `http.oauth2ResourceServer(o -> o.jwt(...))`. That is the right choice in production, and module 09 uses it. Here we build the same pieces by hand (the filter, the authentication, the entry point), so that you know what that one line does. Chapter 9 compares the two.

The rest of the `pom.xml` is module 02 without Thymeleaf: web, validation, security, JPA, Flyway, H2, springdoc, and the test starters.

### Configuration

```bash
# 03.02: who issued the token (iss) and who it is for (aud). Checked on every request (03.04).
bookshop.jwt.issuer=http://localhost:8080
bookshop.jwt.audience=bookshop-clients
# 03.03: the HS256 signing key, Base64, at least 32 bytes. Generate one with:  openssl rand -base64 32
# The default below is for development ONLY. In production BOOKSHOP_JWT_SECRET must be set (Chapter 11).
bookshop.jwt.secret=${BOOKSHOP_JWT_SECRET:ZGV2LW9ubHktc2VjcmV0LWNoYW5nZS1tZS1pbi1wcm9kdWN0aW9uLTAzLTAx}
# 03.08: an access token works for 15 minutes; 30 seconds of clock difference between servers are tolerated.
bookshop.jwt.access-token-validity=15m
bookshop.jwt.clock-skew=30s

# 03.10: the browser applications that may call the API. Comma-separated, exact origins.
bookshop.cors.allowed-origins=${BOOKSHOP_CORS_ALLOWED_ORIGINS:http://localhost:5173}
bookshop.cors.max-age=1h

# Validation errors and other MVC errors as problem+json, like the 401 and 403 of the filter chain
spring.mvc.problemdetails.enabled=true
```

Two records bind these values: `JwtProperties` (`bookshop.jwt.*`) and `CorsProperties` (`bookshop.cors.*`), found by `@ConfigurationPropertiesScan`. The datasource, Flyway and logging settings are those of module 02.

### Folder structure

```text
tutorial-03-01-JwtAuthentication/
├── pom.xml                                  changed: + spring-security-oauth2-jose, - Thymeleaf
├── src/main/java/com/snncoding/security/jwt/
│   ├── config/      SecurityConfig (new chain), AuthenticationConfig (new), CorsConfig (new),
│   │                CorsProperties (new), PasswordConfig, ClockConfig, OpenApiConfig (changed)
│   ├── token/       JwtConfig, JwtProperties, AccessTokenService, AccessToken, AccessTokenVerifier,
│   │                InvalidAccessTokenException, JwtInspector, BookshopClaims (all new)
│   ├── security/    JwtAuthenticationFilter (new), JwtAuthentication (new),
│   │                JpaUserDetailsService, Roles
│   ├── errors/      JwtAuthenticationEntryPoint (new), ProblemDetailsAccessDeniedHandler, ProblemResponses
│   ├── events/      SecurityEventLogger, SecurityEventsConfig
│   ├── user/        UserAccount, UserAccountRepository
│   ├── shop/        BookshopService, Book, Order (new, in memory)
│   └── web/         AuthController, MeController, ShopController, JwtDecodeController, dto/ (all new)
├── src/main/resources/
│   ├── application.properties               changed: bookshop.jwt.*, bookshop.cors.*
│   └── db/migration/V1, V2                   the users of module 02 (no new table)
├── src/test/java/...                         fundamentals, claims, generation, validation, api, filter,
│                                             context, expiration, errors, csrfcors, complete
├── browser-client/index.html                 new: a tiny SPA for the CORS demo
├── database/schema/README.md, docs/, postman/, Dockerfile, docker-compose.yml
```

## 5. Step-by-Step Implementation

Eleven steps, one per topic of module 03. Each step ends in a runnable state with its own tests. The order follows the life of a token: what it is, what it says, how it is made, how it is checked, how a client gets one, how a request uses it, how it ends, and how refusals look.

### Step 1 · JWT fundamentals: three parts, readable by everybody (03.01)

- **Goal:** Know what a JWT is made of before we make one.
- **Why it matters:** Every security decision about tokens follows from two facts: anybody can read a JWT, and only the key holder can write one.
- **Files created:** `token/JwtInspector.java`, `web/JwtDecodeController.java`, `web/dto/DecodeRequest.java`, `web/dto/DecodedToken.java`
- **Files changed:** none

#### Code

A JWT in compact form is `BASE64URL(header) . BASE64URL(payload) . BASE64URL(signature)`. The inspector takes it apart exactly like an attacker would: split at the dots, decode, read the JSON.

```java
public Parts inspect(String token) {
    // -1: keep an empty last part. An unsigned token ("alg": "none") ends with a dot.
    String[] parts = token.trim().split("\\.", -1);
    if (parts.length != 3) {
        throw new IllegalArgumentException("A JWT has three parts separated by dots, this one has "
                + parts.length);
    }
    return new Parts(json(parts[0]), json(parts[1]), Base64.getUrlDecoder().decode(parts[2]).length);
}

private Map<String, Object> json(String base64Url) {
    String json = new String(Base64.getUrlDecoder().decode(base64Url), StandardCharsets.UTF_8);
    return jsonMapper.readValue(json, JSON_OBJECT);
}
```

A public endpoint shows the result, with a warning in every answer:

```java
@PostMapping("/api/public/jwt/decode")
public DecodedToken decode(@Valid @RequestBody DecodeRequest request) {
    JwtInspector.Parts parts = inspector.inspect(request.token());
    return new DecodedToken(parts.header(), parts.payload(), parts.signatureBytes(), false, WARNING);
}
```

#### Explanation

- **Header:** how the token is protected. `{"alg":"HS256","typ":"JWT","kid":"W6Ok..."}`: HMAC with SHA-256, a JWT, and a key id.
- **Payload:** the claims, statements about the user and the token. `{"sub":"alice","roles":["USER"],"exp":1797249799,...}`.
- **Signature:** 32 bytes of HMAC-SHA256 over `header.payload`, computed with the server's secret. It cannot be "decoded" into anything readable; it can only be recomputed and compared, by somebody who has the key.
- **Base64URL** is Base64 with `-` and `_` instead of `+` and `/`, and without `=` padding, so a token fits into a header or a URL unchanged. It is an *encoding*, not encryption.

#### Expected result

```bash
curl -s -H 'Content-Type: application/json' -d "{\"token\":\"$TOKEN\"}" http://localhost:8080/api/public/jwt/decode
{"header":{"kid":"W6OksZOB4fWRngqilHXmmpv3dHpZIEzdxg_orGNDozU","typ":"JWT","alg":"HS256"},
 "payload":{"sub":"alice","aud":"bookshop-clients","roles":["USER"],"iss":"http://localhost:8080",
            "exp":1797249496,"iat":1797248596,"jti":"5e20e0a8-fd61-4b43-8352-1928f49efd0d"},
 "signatureBytes":32,"verified":false,
 "warning":"Decoded, NOT verified. Anybody can read a JWT; only the signature check of the server can tell whether it is genuine."}
```

#### Verification

```bash
./mvnw test -Dtest=JwtStructureTests
```

The tests decode a real token by hand, decode a token forged with another key (the endpoint happily shows `"roles":["ADMIN"]`), and then send that forged token to `/api/admin/users`: 401. Decoding is not verifying.

#### Common mistakes

- Believing a JWT is encrypted because it "looks random". It is Base64URL; `base64 -d` reads it.
- Using a decoded (not verified) token for a decision, for example reading the roles in a gateway with `JwtInspector`-style code. Only the decoder of Step 4 may say "genuine".

### Step 2 · Claims: what the token says (03.02)

- **Goal:** Decide what goes into the payload, and what never does.
- **Why it matters:** Every request will be authorized from these claims alone, and every holder of the token can read them.
- **Files created:** `token/BookshopClaims.java`, `token/JwtProperties.java`
- **Files changed:** `application.properties` (`bookshop.jwt.issuer`, `bookshop.jwt.audience`)

#### Code

```java
@ConfigurationProperties("bookshop.jwt")
public record JwtProperties(String issuer,              // iss
                            String audience,            // aud
                            String secret,              // Step 3
                            Duration accessTokenValidity, // Step 8
                            Duration clockSkew) {       // Step 8
}

public final class BookshopClaims {
    /** The roles of the user, without the ROLE_ prefix: ["USER", "ADMIN"]. */
    public static final String ROLES = "roles";
}
```

#### Explanation

| Claim | Value for alice | Meaning | Checked in Step 4? |
| --- | --- | --- | --- |
| `iss` | `http://localhost:8080` | issuer: who made the token | yes, must be ours |
| `sub` | `alice` | subject: whom the token is about | yes, must be present |
| `aud` | `bookshop-clients` | audience: who may accept it | yes, must contain ours |
| `iat` | 1797248899 | issued at, seconds since 1970 | no (informational) |
| `exp` | iat + 900 | expiration time | yes, present and in the future |
| `nbf` | not set | not before | yes, if present |
| `jti` | a random UUID | JWT id: names this one token | no (logs, module 04) |
| `roles` | `["USER"]` | private claim: what the user may do | read in Step 7 |

The first seven are **registered claims** of RFC 7519: short names every library knows. `roles` is a **private claim** of the bookshop. Times are **NumericDate**: whole seconds since 1970-01-01 UTC, not milliseconds.

The roles are written *without* the `ROLE_` prefix. The prefix is a Spring Security convention; a token is read by other programs too (the SPA shows "Admin" in its menu), and they should not depend on it. Step 7 adds the prefix back.

What is deliberately **not** in the token: the password or its hash, the email address, the user's database id, anything the client should not see. The rule is: put in the token what every request needs for authorization, and nothing that would hurt if the token were posted in a public chat.

#### Expected result

```bash
curl -s -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/me/claims
{"sub":"alice","aud":["bookshop-clients"],"roles":["USER"],"iss":"http://localhost:8080",
 "exp":"2026-12-14T11:58:16Z","iat":"2026-12-14T11:43:16Z","jti":"5e20e0a8-fd61-4b43-8352-1928f49efd0d"}
```

This endpoint shows the claims of the *verified* token. Spring's `Jwt` has converted `exp` and `iat` to `Instant` and `aud` to a list.

#### Verification

```bash
./mvnw test -Dtest=ClaimsTests
```

#### Common mistakes

- Putting personal data into the token "to save a database call". It is visible to every proxy, log and browser extension that sees the token.
- Leaving out `aud`. A token the bookshop issued for another of its services would then be accepted here too.
- Writing `exp` in milliseconds. Other libraries read it as seconds: a token valid until the year 57000.

### Step 3 · Token generation (03.03)

- **Goal:** Turn a successful login into a signed token.
- **Why it matters:** The signature is the only thing that makes the claims trustworthy. The key is the only thing that makes the signature trustworthy.
- **Files created:** `token/JwtConfig.java` (key and encoder), `token/AccessTokenService.java`, `token/AccessToken.java`
- **Files changed:** `application.properties` (`bookshop.jwt.secret`)

#### Code

The key: Base64 from the configuration, at least 256 bits, checked at startup.

```java
@Bean
SecretKey jwtSigningKey(JwtProperties properties) {
    byte[] secret = Base64.getDecoder().decode(properties.secret());
    if (secret.length < MIN_SECRET_BYTES) {     // 32 bytes = 256 bits
        // Fail at startup, not at the first login: a short key can be guessed by brute force offline.
        throw new IllegalStateException("bookshop.jwt.secret must be at least 256 bits (32 bytes) for HS256, "
                + "but is " + secret.length * 8 + " bits");
    }
    return new SecretKeySpec(secret, "HmacSHA256");
}

/** 03.03: signs tokens. HS256: the same key signs and verifies. */
@Bean
JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
    return NimbusJwtEncoder.withSecretKey(jwtSigningKey).algorithm(MacAlgorithm.HS256).build();
}
```

The service: claims in, signed token out.

```java
public AccessToken issue(Authentication authentication) {
    // JWT times are whole seconds (NumericDate). Truncating keeps exp - iat exactly the validity.
    Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
    Instant expiresAt = now.plus(properties.accessTokenValidity());
    String tokenId = UUID.randomUUID().toString();

    JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer(properties.issuer())                  // iss
            .subject(authentication.getName())             // sub
            .audience(List.of(properties.audience()))      // aud
            .issuedAt(now)                                 // iat
            .expiresAt(expiresAt)                          // exp
            .id(tokenId)                                   // jti
            .claim(BookshopClaims.ROLES, rolesOf(authentication))
            .build();
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();

    String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    log.info("TOKEN issued: user={} jti={} expiresAt={}", authentication.getName(), tokenId, expiresAt);
    return new AccessToken(value, tokenId, now, expiresAt);
}

static List<String> rolesOf(Authentication authentication) {
    return authentication.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .filter(authority -> authority != null && authority.startsWith(Roles.ROLE_PREFIX))
            .map(authority -> authority.substring(Roles.ROLE_PREFIX.length()))
            .sorted()
            .toList();
}
```

#### Explanation

- **HS256** is HMAC with SHA-256: a keyed hash. The same secret computes the signature at login and recomputes it on every request. Whoever has the secret can make tokens, so it never leaves the server.
- `NimbusJwtEncoder.withSecretKey(...)` wraps the key as a JSON Web Key (JWK). That is why the header contains a `kid`: the key's thumbprint, which lets a verifier pick the right key when there are several (key rotation, module 30).
- `rolesOf` keeps only `ROLE_` authorities. Spring Security 7 adds a `FACTOR_PASSWORD` authority to every password login; it says *how* the user logged in (module 13, multi-factor authentication), not what the user may do.
- The log line names the token by its `jti`. The token itself is a credential and is never logged.

#### Expected result

```text
TOKEN issued: user=alice jti=29e36389-1788-4172-b72a-b7f65f69aa35 expiresAt=2026-12-14T12:03:19Z
```

With a 12-byte secret (`BOOKSHOP_JWT_SECRET=c2hvcnQtc2VjcmV0`) the application refuses to start: `bookshop.jwt.secret must be at least 256 bits (32 bytes) for HS256, but is 96 bits`.

#### Verification

```bash
./mvnw test -Dtest=TokenGenerationTests,SigningKeyTests
```

#### Common mistakes

- A password-like secret (`"secret"`, `"bookshop"`). With one token, an attacker can try billions of keys per second offline, and never touches your server.
- Committing the production key to Git. The `application.properties` default is for development only; production sets `BOOKSHOP_JWT_SECRET`.
- Generating a new random key at every start. Every restart logs out every user, and two instances refuse each other's tokens.

### Step 4 · Validation (03.04)

- **Goal:** Accept only tokens we made, for us, that are still valid.
- **Why it matters:** This is the step that stops mallory. A token is only as safe as the strictest check of the decoder.
- **Files created:** `token/AccessTokenVerifier.java`, `token/InvalidAccessTokenException.java`
- **Files changed:** `token/JwtConfig.java` (the decoder and its validators)

#### Code

```text
/** 03.04: verifies tokens. The algorithm is pinned to HS256; the token cannot choose it. */
@Bean
JwtDecoder jwtDecoder(SecretKey jwtSigningKey, JwtProperties properties, Clock clock) {
    NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey)
            .macAlgorithm(MacAlgorithm.HS256)
            .build();
    decoder.setJwtValidator(accessTokenValidator(properties, clock));
    return decoder;
}

static OAuth2TokenValidator<Jwt> accessTokenValidator(JwtProperties properties, Clock clock) {
    JwtTimestampValidator timestamps = new JwtTimestampValidator(properties.clockSkew());
    timestamps.setClock(clock);
    return new DelegatingOAuth2TokenValidator<>(List.of(
            // JwtTimestampValidator accepts a token WITHOUT exp. A token without exp would never expire.
            new JwtClaimValidator<Object>(JwtClaimNames.EXP, Objects::nonNull),
            timestamps,
            new JwtIssuerValidator(properties.issuer()),
            new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                    aud -> aud != null && aud.contains(properties.audience())),
            new JwtClaimValidator<String>(JwtClaimNames.SUB, sub -> sub != null && !sub.isBlank())));
}
```

The verifier is the one door every incoming token goes through:

```java
public Jwt verify(String token) {
    try {
        return decoder.decode(token);
    }
    catch (JwtValidationException ex) {
        // The signature was correct, but a claim was not: expired, wrong issuer, wrong audience, ...
        Reason reason = isExpired(ex) ? Reason.EXPIRED : Reason.INVALID;
        throw new InvalidAccessTokenException(reason, ex.getMessage(), ex);
    }
    catch (JwtException ex) {
        // Not a JWT, not signed, wrong algorithm, wrong signature.
        throw new InvalidAccessTokenException(Reason.INVALID, ex.getMessage(), ex);
    }
}
```

#### Explanation

`decoder.decode(token)` runs the checks in this order, and stops at the first failure:

1. **Parse.** Three Base64URL parts with JSON? Otherwise "Malformed token".
2. **Algorithm.** The header must say `HS256`. `"alg":"none"` (no signature), `HS512` or `RS256` are refused before any key is used. The server decides the algorithm, never the token.
3. **Signature.** HMAC-SHA256 over `header.payload` with our key must equal the third part. A changed payload or another key fails here: "Invalid signature".
4. **Validators.** Only now are the claims trusted enough to be checked: `exp` present and not past (plus skew), `nbf` not future, `iss` ours, `aud` contains ours, `sub` present. All failing validators are collected in one `JwtValidationException`.

The result is a `Jwt`: the token value, the headers and the claims, converted to Java types. `AccessTokenVerifier` translates the many exceptions of the decoder into one of ours, with a reason the client may see (`EXPIRED` or `INVALID`) and a detail only the log sees (Step 9).

#### Expected result

| Token | Fails at | Answer |
| --- | --- | --- |
| made by `AccessTokenService` | nothing | 200 |
| built by hand with our key and correct claims | nothing | 200: the server trusts the key, not the code |
| signed with mallory's key | signature | 401 |
| `"alg":"none"`, empty signature | algorithm | 401 |
| HS384 or HS512 with our key | algorithm | 401 |
| RS256 | algorithm | 401 |
| alice's token with `bob` in `sub` | signature | 401 |
| wrong `iss`, wrong `aud`, no `exp`, no `sub`, `nbf` in 10 minutes | validators | 401 |

#### Verification

```bash
./mvnw test -Dtest=TokenValidationTests
```

The test class builds every token of this table by hand with Nimbus (`TestTokens`), the way an attacker or a buggy client would.

#### Common mistakes

- Letting the token choose the algorithm. Old libraries verified an `"alg":"none"` token as "valid, no signature needed", or verified an `HS256` token with an RSA *public* key as the HMAC secret.
- Trusting `JwtTimestampValidator` to require `exp`. It checks `exp` only if it is there; our extra `JwtClaimValidator` makes it mandatory.
- Checking the signature and forgetting `aud` and `iss`. A genuine token for another service is still a genuine token.

> **Checkpoint #2**
>
> **Question.** A token built by hand in a test, with our key and the right claims, was accepted. A token from our own `AccessTokenService`, with one letter of the payload changed, was refused. What does the server actually trust?
>
> **Answer.** The key, and nothing else. The server does not know or care which code made a token; it recomputes the signature with its key and compares. That is why the key is the crown jewel of the whole module: anybody who has it can issue a token for bob with the role ADMIN, and the server will accept it.

### Step 5 · The authentication API (03.05)

- **Goal:** A login endpoint for apps: JSON in, token out.
- **Why it matters:** This is the only place where the password is checked. Every later request proves itself with the token.
- **Files created:** `config/AuthenticationConfig.java`, `web/AuthController.java`, `web/dto/LoginRequest.java`, `web/dto/TokenResponse.java`
- **Files changed:** `config/SecurityConfig.java` (`POST /api/auth/login` permitted)

#### Code

The AuthenticationManager of 01.07, now a bean, because a controller calls it:

```java
@Bean
AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                            UserDetailsPasswordService userDetailsPasswordService,
                                            PasswordEncoder passwordEncoder,
                                            AuthenticationEventPublisher authenticationEventPublisher) {
    DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
    provider.setPasswordEncoder(passwordEncoder);
    provider.setUserDetailsPasswordService(userDetailsPasswordService);
    ProviderManager manager = new ProviderManager(provider);
    manager.setAuthenticationEventPublisher(authenticationEventPublisher);
    return manager;
}
```

The controller:

```java
@PostMapping(SecurityConfig.LOGIN_ENDPOINT)        // "/api/auth/login"
public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
    Authentication authentication = authenticationManager.authenticate(
            UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password()));

    AccessToken token = tokens.issue(authentication);
    long expiresIn = Duration.between(token.issuedAt(), token.expiresAt()).toSeconds();
    // RFC 6749 5.1: a response with a token must not be cached by the browser or a proxy.
    return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .header("Pragma", "no-cache")
            .body(new TokenResponse(token.value(), "Bearer", expiresIn, token.expiresAt()));
}

/** Wrong password, unknown user, disabled, locked: one answer for all. The reason is in the log. */
@ExceptionHandler(AuthenticationException.class)
ResponseEntity<ProblemDetail> loginFailed(AuthenticationException ex) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, LOGIN_FAILED);
    problem.setInstance(URI.create(SecurityConfig.LOGIN_ENDPOINT));
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problem);
}
```

```java
public record TokenResponse(@JsonProperty("access_token") String accessToken,
                            @JsonProperty("token_type") String tokenType,
                            @JsonProperty("expires_in") long expiresIn,
                            @JsonProperty("expires_at") Instant expiresAt) { }
```

#### Explanation

- The endpoint is `permitAll()` for `POST` only: nobody has a token before the login. A `GET /api/auth/login` is just another protected path and gets a 401.
- The same `DaoAuthenticationProvider` as in modules 01 and 02 checks the password, the `enabled` flag (which includes "email verified", 02.11) and the lock. The events still fire, so the log says `LOGIN failed: user=frank reason=LockedException`.
- The answer uses the field names of the OAuth 2.0 token response (RFC 6749): `access_token`, `token_type`, `expires_in`. Standard clients and Postman understand them; module 10 issues the same shape from a real authorization server.
- `Cache-Control: no-store` keeps the token out of browser and proxy caches.

#### Expected result

```bash
curl -s -H 'Content-Type: application/json' -d '{"username":"bob","password":"bob-password"}' \
     http://localhost:8080/api/auth/login | jq '{token_type, expires_in}'
{ "token_type": "Bearer", "expires_in": 900 }

curl -s -H 'Content-Type: application/json' -d '{"username":"gina","password":"gina-password"}' \
     http://localhost:8080/api/auth/login
{"detail":"Invalid username or password.","instance":"/api/auth/login","status":401,"title":"Unauthorized"}
```

#### Verification

```bash
./mvnw test -Dtest=LoginApiTests
```

A parameterized test sends a wrong password, an unknown user, and the disabled, locked and unverified accounts: five reasons, one identical answer. Another test proves that the login creates no session and sets no cookie.

#### Common mistakes

- Different messages for "user not found" and "wrong password". The login API is the easiest place on the internet to collect valid user names.
- Returning the token in a cookie "for convenience". Then the browser sends it automatically, and CSRF is back (Step 10).
- Calling `userDetailsService.loadUserByUsername` and `passwordEncoder.matches` by hand in the controller. You lose the account checks, the events, the timing protection for unknown users and the password upgrade.

### Step 6 · The JWT filter (03.06)

- **Goal:** Read `Authorization: Bearer <token>` on every request, before authorization.
- **Why it matters:** Without a filter, the token is just a header nobody looks at, and every protected endpoint answers 401.
- **Files created:** `security/JwtAuthenticationFilter.java`
- **Files changed:** `config/SecurityConfig.java` (`addFilterBefore`)

#### Code

```java
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (!isBearer(header)) {
            chain.doFilter(request, response);       // no token: not our business
            return;
        }
        try {
            Jwt jwt = verifier.verify(tokenOf(header));
            // Step 7: put the user into the SecurityContext
            ...
        }
        catch (InvalidAccessTokenException ex) {
            securityContextHolderStrategy.clearContext();
            log.info("TOKEN rejected: reason={} detail={} target={} {}", ex.getReason(), ex.getMessage(),
                    request.getMethod(), request.getRequestURI());
            entryPoint.commence(request, response, ex);   // Step 9: 401 invalid_token
            return;                                       // the request ends here
        }
        chain.doFilter(request, response);
    }

    static boolean isBearer(String header) {
        return header != null && header.regionMatches(true, 0, BEARER, 0, BEARER.length())
                && (header.length() == BEARER.length() || header.charAt(BEARER.length()) == ' ');
    }
}
```

In the chain, before the place where Spring's own "read the credentials" filters sit:

```text
.addFilterBefore(new JwtAuthenticationFilter(verifier, entryPoint),
        UsernamePasswordAuthenticationFilter.class)
```

#### Explanation

The filter makes one of three decisions:

1. **No Bearer header** (none at all, or `Basic ...`): continue untouched. The `AnonymousAuthenticationFilter` later marks the request as anonymous, and the `AuthorizationFilter` decides whether that is enough (public catalogue: yes; orders: no, 401).
2. **A token that verifies**: authenticate the request (Step 7) and continue.
3. **A token that does not verify**: stop with a 401, even on a public endpoint. A client that sends a token believes it is logged in; answering the catalogue as if nothing happened would hide the problem until the first order fails.

- `OncePerRequestFilter` guarantees one run per request, even when the request is forwarded internally.
- The filter is created with `new`, **not** as a `@Component`. Spring Boot registers every `Filter` bean as a servlet filter for all requests, so a bean would run twice: once outside the security chain, once inside.
- The token is read from the header only. RFC 6750 also allows `?access_token=` in the URL, but URLs end up in server logs, proxies and browser history.

#### Expected result

```bash
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8080/api/public/books                          # 200
curl -s -o /dev/null -w '%{http_code}\n' -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/orders  # 200
curl -s -o /dev/null -w '%{http_code}\n' -H "Authorization: Bearer broken" http://localhost:8080/api/public/books  # 401
curl -s -o /dev/null -w '%{http_code}\n' -u alice:alice-password http://localhost:8080/api/me                # 401
```

The last line is HTTP Basic, which module 03 switches off: the filter ignores the `Basic` header, the request stays anonymous.

#### Verification

```bash
./mvnw test -Dtest=JwtFilterTests
```

#### Common mistakes

- Annotating the filter with `@Component`. It runs twice, and on the first run there is no security context to fill.
- Catching the verification error and simply continuing. The request becomes anonymous, a public endpoint answers 200, and the client never learns that its token is broken.
- `header.startsWith("Bearer ")` only. The scheme name is case-insensitive (RFC 9110); `bearer eyJ...` is valid.

### Step 7 · SecurityContext integration (03.07)

- **Goal:** Make the rest of Spring Security see the token's user, for this request only.
- **Why it matters:** Everything after the filter (`hasRole`, `@AuthenticationPrincipal`, events) reads the `SecurityContext`, not the header.
- **Files created:** `security/JwtAuthentication.java`, `web/MeController.java`, `web/dto/MeResponse.java`
- **Files changed:** `security/JwtAuthenticationFilter.java`, `config/SecurityConfig.java` (STATELESS)

#### Code

```java
public class JwtAuthentication extends AbstractAuthenticationToken {

    private final Jwt token;

    public static JwtAuthentication of(Jwt verifiedToken) {
        return new JwtAuthentication(verifiedToken, authoritiesOf(verifiedToken));
    }

    /** "roles": ["USER", "ADMIN"] becomes ROLE_USER, ROLE_ADMIN. No roles claim, no roles. */
    static List<GrantedAuthority> authoritiesOf(Jwt token) {
        List<String> roles = token.hasClaim(BookshopClaims.ROLES)
                ? token.getClaimAsStringList(BookshopClaims.ROLES) : List.of();
        return roles.stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority(Roles.ROLE_PREFIX + role))
                .toList();
    }

    @Override public Object getPrincipal()   { return token.getSubject(); }      // "alice"
    @Override public Object getCredentials() { return token.getTokenValue(); }   // the token
    public Jwt getToken()                    { return token; }
}
```

In the filter, after a successful verification:

```text
JwtAuthentication authentication = JwtAuthentication.of(jwt);
authentication.setDetails(detailsSource.buildDetails(request));

// 03.07: a NEW context for this request. Never change the context another thread might share.
SecurityContext context = securityContextHolderStrategy.createEmptyContext();
context.setAuthentication(authentication);
securityContextHolderStrategy.setContext(context);
// Kept as a request attribute only (for an error dispatch), never in a session.
securityContextRepository.saveContext(context, request, response);
```

In the chain:

```text
.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
```

And in a controller, nothing about tokens:

```java
@GetMapping("/api/orders")
public List<Order> myOrders(@AuthenticationPrincipal String username) {
    return shop.ordersOf(username);
}
```

#### Explanation

- `JwtAuthentication` is our `Authentication`: principal = user name, credentials = the token, authorities = the roles with the `ROLE_` prefix added back, `isAuthenticated() == true`. It is only ever created from a verified `Jwt`.
- **A new, empty context** is created and set. Changing the existing context object with `getContext().setAuthentication(...)` can leak into other requests when contexts are shared.
- **STATELESS:** Spring Security never creates an `HttpSession` and never loads the context from one. After the request the `SecurityContextHolderFilter` clears the thread. The next request starts anonymous and must bring its token again.
- The `RequestAttributeSecurityContextRepository` keeps the context as a request attribute, so an error dispatch to `/error` within the same request still knows the user. Spring's own Bearer filter does the same.
- The user is *not* loaded from the database. The token's signature already vouches for the name and the roles. Chapter 11 discusses what that costs.

#### Expected result

```bash
curl -s -H "Authorization: Bearer $BOB" http://localhost:8080/api/me | jq '{username, authorities, authenticationType}'
{ "username": "bob", "authorities": ["ROLE_ADMIN", "ROLE_USER"], "authenticationType": "JwtAuthentication" }
```

#### Verification

```bash
./mvnw test -Dtest=SecurityContextIntegrationTests
```

The tests check the authentication class and authorities, the principal injected by `@AuthenticationPrincipal`, that no session exists, that the thread forgets the user after the request, and that an order's customer comes from the token even when the body says `"customer":"alice"`.

#### Common mistakes

- Forgetting STATELESS. The default policy creates a session when something asks for one; the context may then survive in a `JSESSIONID` cookie, and a request without a token is suddenly authenticated.
- Taking the user name from the request body or a path variable for "my" data. Always from the `Authentication`.
- Creating the authentication with the three-argument `UsernamePasswordAuthenticationToken` and a password-like credential. It works, but the logs and the code no longer say that this request was authenticated by a token.

> **Checkpoint #3**
>
> **Question.** bob's token was issued at 11:48 with the role ADMIN. At 11:50 an administrator removes ADMIN from bob in the database. What does bob's token give him at 11:55, and why?
>
> **Answer.** Still ADMIN, until 12:03. The filter builds bob's authorities from the `roles` claim of the signed token and does not read the database. That is the trade-off of a stateless token: no lookup per request, but changes take effect only when the token expires. Short lifetimes (Step 8) limit the window; refresh tokens and revocation (module 04) close it further.

### Step 8 · Expiration (03.08)

- **Goal:** Every token stops working after 15 minutes, measured with one clock.
- **Why it matters:** A token cannot be taken back. Its lifetime is the longest time a stolen token works.
- **Files created:** `config/ClockConfig.java`; in the tests `MutableClock`, `TestClockConfig`
- **Files changed:** `application.properties` (`access-token-validity`, `clock-skew`), `JwtConfig`, `AccessTokenService`

#### Code

```java
@Configuration
public class ClockConfig {
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
```

Both sides read that clock: `AccessTokenService` writes `iat` and `exp = iat + 15m`, and the validator compares `exp` with it, allowing 30 seconds of skew:

```text
JwtTimestampValidator timestamps = new JwtTimestampValidator(properties.clockSkew());   // 30s
timestamps.setClock(clock);
```

A test replaces the clock and moves it:

```java
@Test
void afterThatTheTokenIsExpired() throws Exception {
    String token = tokenFor("alice", "alice-password");

    clock.advance(Duration.ofMinutes(15).plusSeconds(31));

    mockMvc.perform(get("/api/me").with(bearer(token)))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string("WWW-Authenticate", EXPIRED))
            .andExpect(jsonPath("$.detail").value("The access token expired"));
}
```

#### Explanation

- **Lifetime.** 15 minutes is a common choice for access tokens: long enough that the app does not log in constantly, short enough that a stolen token is useless soon. The `expires_in` of the login answer tells the client.
- **Clock skew.** Server clocks differ by a few seconds. With several instances, one may check a token issued by another whose clock is ahead. 30 seconds of tolerance avoids refusing such tokens; Spring's default is 60.
- **One injected clock**, not `Instant.now()` scattered through the code. The tests move it 16 minutes forward in microseconds.
- The verifier recognises an expired token by the error of `JwtTimestampValidator` ("Jwt expired at ...") and gives it its own reason, `EXPIRED`: the client should log in again, not report a bug.

```mermaid
flowchart TB
    I["Issued<br/>iat = 11:48:19"] --> V["Valid<br/>until exp = 12:03:19"]
    V --> S["Tolerated<br/>12:03:19 to 12:03:49 (clock skew)"]
    S --> E["Expired<br/>401 The access token expired"]
    E --> L["Client logs in again<br/>new token, new jti"]
    L --> I
```

*Figure 5.1 - The life of an access token in module 03. There is no state "revoked" yet: module 04 adds it.*

#### Expected result

| Time after login | Answer |
| --- | --- |
| 14 min 59 s | 200 |
| 15 min 29 s | 200 (within the skew) |
| 15 min 31 s | 401, `error_description="The access token expired"` |
| 1 hour, on the public catalogue | 401 as well |

#### Verification

```bash
./mvnw test -Dtest=ExpirationTests
```

#### Common mistakes

- Access tokens valid for days "so users do not have to log in". A stolen token works for days, and nothing can stop it. Use short access tokens and refresh tokens (module 04).
- A huge clock skew (minutes or hours) to "fix" refused tokens. Fix the server clocks with NTP instead.
- Reading the expiry on the client from its own clock and the token's `exp` only. Use `expires_in` and still handle the 401: phones have wrong clocks.

### Step 9 · Error handling (03.09)

- **Goal:** Every refusal is a clear 401 or 403, in one format, telling the client what to do and the attacker nothing.
- **Why it matters:** A client must distinguish "send a token", "get a new token" and "you may not". An attacker must not learn why a forged token failed.
- **Files created:** `errors/JwtAuthenticationEntryPoint.java`
- **Files changed:** `config/SecurityConfig.java` (`exceptionHandling`); reused from 01.09: `ProblemResponses`, `ProblemDetailsAccessDeniedHandler`

#### Code

```java
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    public static final String REALM = "bookshop";

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        if (authException instanceof InvalidAccessTokenException invalid) {
            String description = invalid.getReason().description();   // "expired" or "invalid"
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer realm=\"" + REALM
                    + "\", error=\"invalid_token\", error_description=\"" + description + "\"");
            problems.write(request, response, HttpStatus.UNAUTHORIZED, description);
            return;
        }
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer realm=\"" + REALM + "\"");
        problems.write(request, response, HttpStatus.UNAUTHORIZED, MISSING);
    }
}
```

```text
.exceptionHandling(exceptions -> exceptions
        .authenticationEntryPoint(entryPoint)
        .accessDeniedHandler(new ProblemDetailsAccessDeniedHandler(problems)))
```

#### Explanation

| Situation | Who calls whom | Answer |
| --- | --- | --- |
| no token, protected endpoint | `ExceptionTranslationFilter` → entry point | 401, `WWW-Authenticate: Bearer realm="bookshop"` |
| invalid token, any endpoint | `JwtAuthenticationFilter` → entry point | 401, `error="invalid_token"`, `error_description="The access token is invalid"` |
| expired token, any endpoint | `JwtAuthenticationFilter` → entry point | 401, `error_description="The access token expired"` |
| valid token, wrong role | `ExceptionTranslationFilter` → access denied handler | 403, no challenge |
| wrong login | `AuthController`'s `@ExceptionHandler` | 401 "Invalid username or password." |

- The `WWW-Authenticate` header follows **RFC 6750**, Bearer Token Usage. A bare `Bearer` challenge means "authenticate"; `error="invalid_token"` means "the token you sent is no good". Clients and libraries understand these words.
- The client learns two things at most: expired or invalid. It never learns *why* a token is invalid (signature? algorithm? audience?): that would help mallory tune her forgeries. The detail goes to the log with `reason` and the decoder's message.
- All bodies are RFC 9457 problem+json, as in 01.09, written by `ProblemResponses` because these components run in filters, before Spring MVC.

#### Expected result

```text
TOKEN rejected: reason=INVALID detail=An error occurred while attempting to decode the Jwt: Malformed token target=GET /api/public/books
TOKEN rejected: reason=EXPIRED detail=An error occurred while attempting to decode the Jwt: Jwt expired at 2026-12-14T12:03:19Z target=GET /api/orders
```

#### Verification

```bash
./mvnw test -Dtest=ErrorHandlingTests
```

#### Common mistakes

- Answering an expired token with 403. A 403 says "a new token will not help"; the app shows "access denied" instead of the login screen.
- Echoing the exception message to the client: "Signed JWT rejected: Invalid signature" or a stack trace.
- An entry point that answers 401 without `WWW-Authenticate`. RFC 9110 expects the challenge with a 401, and the client cannot tell "send a token" from "your token is bad" without it.

> **Checkpoint #4**
>
> **Question.** Why do an expired token on `/api/public/books` and no token on `/api/orders` both answer 401, but with different `WWW-Authenticate` headers?
>
> **Answer.** They are different problems with different fixes. No token on a protected endpoint: the `AuthorizationFilter` refused an anonymous request, and the bare `Bearer` challenge says "send a token". An expired token: the JWT filter refused the token itself, before authorization, so even a public endpoint answers, and `error="invalid_token"` with "expired" says "the token you have is no longer good: get a new one".

### Step 10 · CSRF and CORS for a stateless API (03.10)

- **Goal:** Switch CSRF protection off for the right reason, and let exactly one browser application call the API.
- **Why it matters:** CSRF and CORS are both about browsers and other origins. One protects against cookies being used by other sites; the other lets a known site read our answers.
- **Files created:** `config/CorsConfig.java`, `config/CorsProperties.java`, `browser-client/index.html`, `shop/*`, `web/ShopController.java`
- **Files changed:** `config/SecurityConfig.java` (`csrf`, `cors`), `application.properties`

#### The problem: CSRF

In module 02 every form carried a hidden `_csrf` field. The reason: a page on `evil.example` can make the customer's browser send a POST to the bookshop, and the browser *automatically* adds the bookshop's session cookie. Without the token the forged request would be logged in (02.12).

#### Why this API does not need it

The bookshop API is authenticated by the `Authorization` header only. A browser never adds that header by itself; JavaScript must set it, and JavaScript on `evil.example` does not have alice's token (and the same-origin policy keeps it from reading anything of ours). A forged form from another site arrives with no credentials at all and gets a 401. There is no cookie to ride on, so there is nothing for a CSRF token to protect.

```java
// 03.10: CSRF attacks ride on cookies the browser adds by itself. This API has none.
.csrf(AbstractHttpConfigurer::disable)
```

> **The condition matters**
>
> "Stateless API, so CSRF off" is only true while **no cookie authenticates a request**. Put the JWT into a cookie, add a session, or turn on remember-me, and CSRF protection must come back. Module 15 (CSRF Protection) covers when disabling is safe in detail.

#### The problem: CORS

The SPA's JavaScript runs on `http://localhost:5173`. The browser's **same-origin policy** lets it *send* requests to `http://localhost:8080`, but not *read* the answers, unless the API says so with `Access-Control-Allow-*` headers. For a request with an `Authorization` header or a JSON body, the browser first asks with a **preflight**: an `OPTIONS` request without the token.

#### The protection

```java
@Bean
CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
    CorsConfiguration api = new CorsConfiguration();
    api.setAllowedOrigins(properties.allowedOrigins());                  // http://localhost:5173
    api.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
    api.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE));
    api.setExposedHeaders(List.of(HttpHeaders.WWW_AUTHENTICATE));       // the SPA may read WHY a 401 happened
    api.setAllowCredentials(false);                                     // no cookies
    api.setMaxAge(properties.maxAge());                                 // cache the preflight for 1 hour
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/api/**", api);
    return source;
}
```

```java
// 03.10: the CorsConfigurationSource bean (CorsConfig) answers preflights first.
.cors(Customizer.withDefaults())
```

#### What Spring does

`cors(withDefaults())` finds the `CorsConfigurationSource` bean and puts a `CorsFilter` early in the chain, before our JWT filter and before authorization. A preflight from an allowed origin is answered right there with 200 and the allow headers; nothing asks it for a token. A preflight from any other origin gets 403 "Invalid CORS request". The real request then carries the token and passes through the rest of the chain normally.

#### Expected result

Serve `browser-client/` on port 5173 (`python -m http.server 5173`), open `http://localhost:5173`, log in and call `/api/me`: it works. Serve the same folder on port 5174 and try again: the browser console shows "blocked by CORS policy", and the page reports the block.

#### Verification

```bash
./mvnw test -Dtest=CsrfAndCorsTests
```

The tests post an order with a token and no CSRF token (201), post a form-encoded order with no token (401), check that the API never sets a cookie, and send preflights from the SPA (200, no token needed) and from `evil.example` (403).

#### Common mistakes

- `allowedOrigins("*")` "to make it work". Any website may then read the answers of any user who gives it a token. With `allowCredentials(true)` Spring refuses `*` outright.
- Configuring CORS only in Spring MVC (`WebMvcConfigurer`) and not in the security chain. The preflight then hits the security filters first and gets a 401, because it has no token.
- Disabling CSRF in a project that also has a session-based website. The website's forms lose their protection. Use two chains (01.06) with different rules.

### Step 11 · The complete app (03.11)

- **Goal:** One API where every piece of module 03 works together, proven by an access matrix and a user journey.
- **Why it matters:** Each step had its own tests. The complete app shows that they do not get in each other's way.
- **Files created:** `complete/AccessMatrixTests.java`, `complete/UserJourneyTests.java`, `complete/RealServerTests.java`, `postman/collection.json`
- **Files changed:** `config/SecurityConfig.java` (final version)

#### Code

```java
@Bean
SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, AccessTokenVerifier verifier,
                                           ProblemResponses problems) throws Exception {
    AuthenticationEntryPoint entryPoint = new JwtAuthenticationEntryPoint(problems);
    http
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/error").permitAll()
            .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
            .requestMatchers("/api/public/**").permitAll()
            .requestMatchers(HttpMethod.POST, LOGIN_ENDPOINT).permitAll()
            .requestMatchers("/api/me/**").authenticated()
            .requestMatchers("/api/orders/**").hasRole(Roles.USER)
            .requestMatchers("/api/support/**").hasAnyRole(Roles.SUPPORT, Roles.ADMIN)
            .requestMatchers("/api/admin/**").hasRole(Roles.ADMIN)
            .anyRequest().authenticated())
        .addFilterBefore(new JwtAuthenticationFilter(verifier, entryPoint),
                UsernamePasswordAuthenticationFilter.class)                         // 03.06
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))  // 03.07
        .csrf(AbstractHttpConfigurer::disable)                                    // 03.10
        .cors(Customizer.withDefaults())                                          // 03.10
        .exceptionHandling(e -> e
            .authenticationEntryPoint(entryPoint)                                 // 03.09
            .accessDeniedHandler(new ProblemDetailsAccessDeniedHandler(problems)))
        // No form login, no HTTP Basic, no logout page: the token is the only way in.
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable);
    return http.build();
}
```

#### Expected result

The matrix of Chapter 3 and the journey of erin: the catalogue without a token, an order refused without a token, a login, an order with the token, a 403 on the admin endpoint, a 401 "expired" twenty minutes later, a new login, and her order is still there.

#### Verification

```bash
./mvnw test
[INFO] Tests run: 105, Failures: 0, Errors: 0, Skipped: 0
```

Swagger UI at `http://localhost:8080/swagger-ui.html`: call the login, click "Authorize", paste the token, and every endpoint is callable. The Postman collection runs 22 requests with 61 assertions; requests 18 and 19 build the tampered and the unsigned token in a pre-request script.

#### Common mistakes

- Leaving the default `logout` configurer on in a stateless API: `POST /logout` then answers with a redirect to a login page that does not exist.
- Rule order: `.requestMatchers("/api/**").authenticated()` before `/api/admin/**` makes the admin rule unreachable. The first matching rule wins (01.06).

## 6. Verify the Behaviour

### Behaviour matrix

| # | Scenario / request | Expected | Observable evidence | Why |
| --- | --- | --- | --- | --- |
| 1 | no token, `GET /api/public/books` | 200 | three books | `permitAll()` |
| 2 | no token, `GET /api/me` | 401 | `WWW-Authenticate: Bearer realm="bookshop"`; problem+json | anonymous on a protected path |
| 3 | alice, correct login | 200 | `access_token`, `expires_in: 900`, `no-store`, no cookie; log `TOKEN issued` | login API |
| 4 | wrong password, unknown user | 401 | "Invalid username or password."; log `BadCredentialsException` | no user enumeration |
| 5 | carol, gina (disabled, not verified) | 401 | same body; log `DisabledException` | account checks |
| 6 | frank (locked) | 401 | same body; log `LockedException` | account checks before password |
| 7 | alice's token, `GET /api/me` | 200 | `JwtAuthentication`, `ROLE_USER`, the token's `jti` | filter + SecurityContext |
| 8 | alice's token, `POST /api/orders`, no CSRF token | 201 | `"customer":"alice"` | CSRF off; principal from the token |
| 9 | alice's token, `GET /api/admin/users` | 403 | problem+json, no challenge; log `AUTHORIZATION denied` | wrong role |
| 10 | bob's token, `GET /api/admin/users` | 200 | seven users, no hashes | `hasRole(ADMIN)` |
| 11 | dave's token, `/api/support/tickets` and `/api/orders` | 200 / 403 |  | `hasAnyRole`; dave is not a USER |
| 12 | alice's payload changed to ADMIN | 401 | `invalid_token`; log `Invalid signature` | signature over the payload |
| 13 | token signed with another key | 401 | same | only our key verifies |
| 14 | `"alg":"none"`, HS512, RS256 | 401 | log `Unsupported algorithm` / `Another algorithm expected` | algorithm pinned |
| 15 | wrong `iss`, wrong `aud`, no `exp`, no `sub`, future `nbf` | 401 | `invalid_token` | validators |
| 16 | token 15 min 29 s old | 200 |  | clock skew |
| 17 | token 15 min 31 s old | 401 | `error_description="The access token expired"` | `exp` passed |
| 18 | broken token on `/api/public/books` | 401 | `invalid_token` | the filter refuses before authorization |
| 19 | `Authorization: Basic ...` | 401 | bare `Bearer` challenge | Basic is off; the filter ignores it |
| 20 | preflight from `http://localhost:5173` | 200 | `Access-Control-Allow-Origin`, `Allow-Headers: authorization` | CORS, before authentication |
| 21 | preflight from `https://evil.example` | 403 | "Invalid CORS request", no allow headers | origin not allowed |
| 22 | a second request without the token | 401 | no session was created | STATELESS |

### Why each row behaves as it does

**Rows 1 and 2.** No `Authorization` header, so the JWT filter steps aside and the request is anonymous. The `AuthorizationFilter` allows anonymous on `/api/public/**` and refuses it on `/api/me`; the `ExceptionTranslationFilter` then calls our entry point, which writes the bare challenge (Chapter 9).

**Row 3.** The login path is `permitAll()`, the controller calls the AuthenticationManager, and the `AccessTokenService` signs the claims. STATELESS means nothing is stored: hence no cookie.

**Rows 4 to 6.** The `DaoAuthenticationProvider` throws different exceptions (`BadCredentialsException`, `DisabledException`, `LockedException`); the controller's exception handler answers all of them identically. Only the event log tells them apart.

**Row 7.** The filter verified the token, built a `JwtAuthentication` and set a new `SecurityContext`. The controller reads it through the `Authentication` parameter.

**Row 8.** No `CsrfFilter` in the chain, and the customer comes from `@AuthenticationPrincipal`, which is the token's `sub`.

**Rows 9 to 11.** Authorization works exactly as in module 01: the rules compare the request's authorities with `hasRole` and `hasAnyRole`. Only the source of the authorities changed: a claim instead of a database row.

**Rows 12 to 15.** The decoder refuses the token at the algorithm check, the signature check or a validator. The filter catches the exception and calls the entry point before the request gets anywhere near authorization.

**Rows 16 and 17.** `JwtTimestampValidator` compares `exp` plus 30 seconds with the injected clock. The verifier labels this failure `EXPIRED`.

**Row 18.** The filter runs before the `AuthorizationFilter`, so a public path does not save a broken token from being refused.

**Row 19.** `httpBasic` is disabled; no filter reads Basic credentials. Our filter only reads the Bearer scheme.

**Rows 20 and 21.** The `CorsFilter` sits before every authentication filter and answers preflights itself.

**Row 22.** The `SecurityContextHolderFilter` cleared the context after the previous request, and STATELESS means it was never saved in a session.

```mermaid
flowchart TB
    R["Request"] --> C{"CorsFilter:<br/>preflight?"}
    C -- "yes" --> CP["200 or 403<br/>rows 20, 21"]
    C -- "no" --> J{"JwtAuthenticationFilter:<br/>Bearer header?"}
    J -- "no" --> AN["anonymous"]
    J -- "yes" --> V{"verifies?"}
    V -- "no" --> R401T["401 invalid_token<br/>rows 12 to 15, 17, 18"]
    V -- "yes" --> AU["JwtAuthentication<br/>rows 7, 8, 16"]
    AN --> AZ{"AuthorizationFilter"}
    AU --> AZ
    AZ -- "anonymous, protected" --> R401["401 Bearer<br/>rows 2, 19, 22"]
    AZ -- "role missing" --> R403["403<br/>rows 9, 11"]
    AZ -- "allowed" --> OK["200, 201<br/>rows 1, 7, 8, 10"]
```

*Figure 6.1 - Request flow. Every row of the matrix ends in one of these boxes.*

> **Checkpoint #5**
>
> **Question.** Rows 9 and 12 are both alice trying to reach `/api/admin/users`. Why is one a 403 and the other a 401?
>
> **Answer.** In row 9 alice sends her genuine token: the server knows she is alice, and alice is not an administrator, so a new token would not help: 403. In row 12 the token is changed and fails verification: the server does not know who sent it at all, so it answers "who are you?": 401 with `invalid_token`. The status code tells the client whether to log in again (401) or to give up (403).

## Part 3 · Understand

You have seen what the API does. Now the names of the concepts, the shape of the code, and what Spring Security does inside.

## 7. Core Concepts

Reused from earlier tutorials, in one line each: the `SecurityFilterChain` is an ordered list of filters for matching requests (01.06); the `AuthenticationManager` checks credentials through its providers (01.07); the `SecurityContext` holds the current `Authentication` (01.09); roles are authorities with the prefix `ROLE_` (01.09); the entry point answers 401 and the access denied handler 403 (01.09); users and their flags live in the database (02.07, 02.08).

#### JSON Web Token (03.01)

- **What you see:** A long string `eyJ...eyJ...xyz` in the login answer and in the `Authorization` header.
- **What it is:** Three Base64URL parts: a JSON header, a JSON payload of claims, and a signature over both. Defined by RFC 7519 (JWT) and RFC 7515 (JWS, the signed form).
- **Why it matters:** It carries the login from the client to every server, without a lookup. Anybody can read it; only the key holder can write it.
- **Common mistake:** Treating it as encrypted, or trusting a decoded token without verifying it.

#### Claims (03.02)

- **What you see:** `iss`, `sub`, `aud`, `iat`, `exp`, `jti`, `roles` in the payload; `Jwt.getClaims()` in the code.
- **What Spring creates:** A `JwtClaimsSet` to sign; after decoding, a `Jwt` whose time claims are `Instant` and whose `aud` is a list.
- **Why it matters:** The claims are the only facts the server has about the caller on every request after the login.
- **Common mistake:** Secrets or personal data in the payload; missing `aud`; `exp` in milliseconds.

#### Signing key and algorithm (03.03)

- **What you see:** `"alg":"HS256"` and a `kid` in the header; `bookshop.jwt.secret` in the configuration.
- **What Spring creates:** A `SecretKey`, wrapped by `NimbusJwtEncoder` as a JWK whose thumbprint becomes the `kid`.
- **Why it matters:** HMAC: one secret signs and verifies. Whoever has it can mint any token. At least 256 random bits.
- **Common mistake:** A short or guessable secret; the secret in Git; a new random secret at every start.

#### Validation (03.04)

- **What you see:** A genuine token works; a changed, foreign, unsigned or wrong-audience token gets 401.
- **What Spring creates:** A `NimbusJwtDecoder` with a JWS processor pinned to HS256 and our key, and an `OAuth2TokenValidator<Jwt>` chain.
- **Why it matters:** Order matters: algorithm, then signature, then claims. A claim is worth checking only once the signature is known to be ours.
- **Common mistake:** Letting the header choose the algorithm; not requiring `exp`; not checking `aud`.

#### Authentication API (03.05)

- **What you see:** `POST /api/auth/login` with JSON; `{access_token, token_type, expires_in}` back.
- **What Spring creates:** Nothing new: the `ProviderManager` and `DaoAuthenticationProvider` of 01.07 and 02.08, called by a controller instead of a filter.
- **Why it matters:** The password is checked once. After that, the token is the credential.
- **Common mistake:** Revealing why a login failed; returning the token in a cookie.

#### Bearer token and the JWT filter (03.06)

- **What you see:** `Authorization: Bearer eyJ...` on every request.
- **What Spring creates:** Our `JwtAuthenticationFilter` in the chain, before the `AnonymousAuthenticationFilter` and the `AuthorizationFilter`.
- **Why it matters:** "Bearer" means: whoever bears (holds) the token is treated as its owner (RFC 6750). There is no proof of possession; protect the token like a password.
- **Common mistake:** A filter bean registered twice; swallowing an invalid token and continuing anonymous.

#### Stateless SecurityContext (03.07)

- **What you see:** No `Set-Cookie`, no session; `@AuthenticationPrincipal` and `hasRole` work as before.
- **What Spring stores:** A `JwtAuthentication` in a new `SecurityContext` in the `SecurityContextHolder`, for the duration of one request; a copy as a request attribute. Nothing in a session.
- **Why it matters:** Any instance can answer any request; nothing to replicate, nothing to clean up.
- **Common mistake:** Forgetting STATELESS; modifying a shared context instead of creating a new one.

#### Expiration and clock skew (03.08)

- **What you see:** `expires_in: 900`; after 15 minutes, 401 "The access token expired".
- **What Spring creates:** A `JwtTimestampValidator` with a 30-second skew and our `Clock`.
- **Why it matters:** A JWT cannot be revoked in this module. Its lifetime is the damage window of a theft.
- **Common mistake:** Long-lived access tokens; a large skew instead of synchronized clocks.

#### Bearer error responses (03.09)

- **What you see:** `WWW-Authenticate: Bearer realm="bookshop"`, or with `error="invalid_token"` and an `error_description`; problem+json bodies.
- **What Spring creates:** Our `JwtAuthenticationEntryPoint` and the `ProblemDetailsAccessDeniedHandler`, called by our filter and the `ExceptionTranslationFilter`.
- **Why it matters:** The client needs to know: send a token, get a new token, or stop. The attacker must learn nothing more.
- **Common mistake:** 403 for an expired token; internal exception messages in the response.

#### CSRF and CORS for a stateless API (03.10)

- **What you see:** POST without `_csrf` works; a preflight from the SPA gets `Access-Control-Allow-*`; from other origins 403.
- **What Spring creates:** No `CsrfFilter`; a `CorsFilter` with our `CorsConfigurationSource`, early in the chain.
- **Why it matters:** CSRF needs credentials the browser sends by itself (cookies). CORS decides which other origins may read our answers.
- **Common mistake:** CSRF off while a cookie still authenticates; `allowedOrigins("*")`; CORS only in MVC so preflights get 401.

### The life of an access token

```mermaid
flowchart TB
    L["Login with password<br/>POST /api/auth/login"] --> I["Issued<br/>signed, iat and exp set, jti new"]
    I --> U["In use<br/>Bearer header on every request"]
    U --> U
    U --> T{"Tampered or forged?"}
    T -- "yes" --> X["Refused at once<br/>401 invalid_token"]
    U --> E["exp + skew passed"]
    E --> EX["Expired<br/>401 The access token expired"]
    EX --> L
    U --> D["Client discards it<br/>(logout in the app)"]
    D --> W["Still valid on the server<br/>until exp: no revocation yet"]
```

*Figure 7.1 - State diagram. A token is born at login and dies at exp; the server cannot kill it earlier (module 04).*

The last branch is the important limitation. When the app "logs out", it forgets the token. A copy of it, in a log file or with an attacker, still works until `exp`. Module 04 adds refresh tokens, revocation and a deny list.

### Session or token?

|  | Session (module 02) | JWT (module 03) |
| --- | --- | --- |
| Where the login lives | server memory (or a session store) | in the token the client holds |
| What the client sends | a random cookie | a signed token in a header |
| Cost per request | a session lookup | an HMAC computation, no lookup |
| Several instances | sticky sessions or a shared store | just the shared key |
| Logout, revoke | invalidate the session: immediate | wait for `exp`, or add state (module 04) |
| Changes to roles | next login, or immediately with a reload | next token |
| CSRF | needed (cookie) | not needed (header) |
| Best for | server-rendered websites | apps, SPAs, service-to-service |

## 8. Source Code Deep Dive

### Component diagram

```mermaid
flowchart TB
    AC["AuthController<br/>POST /api/auth/login"] --> AM["AuthenticationManager<br/>DaoAuthenticationProvider + JpaUserDetailsService"]
    AC --> ATS["AccessTokenService"]
    ATS --> ENC["JwtEncoder"]
    ENC --> KEY["SecretKey + Clock<br/>(JwtConfig, ClockConfig)"]
    SC["SecurityConfig<br/>the chain, CorsConfig"] --> JF["JwtAuthenticationFilter"]
    JF --> VER["AccessTokenVerifier"]
    VER --> DEC["JwtDecoder + validators"]
    DEC --> KEY
    JF --> JA["JwtAuthentication<br/>into the SecurityContext"]
    JF --> EP["JwtAuthenticationEntryPoint<br/>ProblemDetailsAccessDeniedHandler<br/>ProblemResponses"]
```

*Figure 8.1 - Components. Two paths share the key: the login path signs (left), the request path verifies (right).*

### Database ER diagram

```mermaid
erDiagram
    APP_USER ||--o{ APP_USER_AUTHORITY : has
    APP_USER {
        bigint id PK
        varchar username UK
        varchar password "bcrypt hash"
        boolean enabled
        boolean account_locked
        boolean email_verified
    }
    APP_USER_AUTHORITY {
        bigint user_id FK
        varchar authority "ROLE_USER, ROLE_ADMIN, ROLE_SUPPORT"
    }
```

*Figure 8.2 - The users table of module 02. Module 03 adds no table: tokens are not stored.*

### JwtConfig

**Purpose.** Creates the three beans every token operation depends on: the `SecretKey`, the `JwtEncoder` and the `JwtDecoder`. **Lifecycle.** At startup; the key bean throws if the secret is shorter than 256 bits, so a misconfigured server never starts. **Methods.** `jwtSigningKey` decodes the Base64 secret; `jwtEncoder` builds a `NimbusJwtEncoder` for HS256; `jwtDecoder` builds a `NimbusJwtDecoder` pinned to HS256 and sets the validators; `accessTokenValidator` lists them (required `exp`, timestamps with skew and clock, issuer, audience, subject). **Design decision.** All token cryptography in one class: switching to RS256 (module 30) changes this class only.

### AccessTokenService and AccessToken

**Purpose.** Turns an authenticated `Authentication` into a signed token. **Dependencies.** `JwtEncoder`, `JwtProperties`, `Clock`. **Methods.** `issue` builds the claims and the header and signs; `rolesOf` keeps the `ROLE_` authorities without the prefix. **Design decisions.** Times truncated to seconds so `exp - iat` is exactly the validity; a random `jti` per token for logs and for module 04's deny list; `AccessToken` is a record of the four facts the login answer needs, so the controller does not parse the token it just made.

### AccessTokenVerifier and InvalidAccessTokenException

**Purpose.** The single entrance for incoming tokens. **Methods.** `verify` calls the decoder and translates `JwtValidationException` and `JwtException` into `InvalidAccessTokenException`; `isExpired` recognises the timestamp validator's error. **Design decision.** `InvalidAccessTokenException` extends Spring's `AuthenticationException`, so it fits the entry point's signature; its `Reason` enum is the *only* information that reaches the client.

### JwtAuthenticationFilter

**Purpose.** Bridge between the HTTP header and the `SecurityContext`. **Lifecycle.** Created once in `SecurityConfig` (not a bean), runs once per request, inside the security chain only. **Dependencies.** `AccessTokenVerifier`, the entry point, a `SecurityContextHolderStrategy`, a `RequestAttributeSecurityContextRepository`, a `WebAuthenticationDetailsSource`. **Methods.** `doFilterInternal` (the three decisions of Step 6); `isBearer` (case-insensitive scheme, then a space or the end); `tokenOf` (an empty token is an invalid token, not anonymous); `setSecurityContextHolderStrategy` (for a non-default strategy, module 20). **Design decision.** Refuse invalid tokens immediately, like Spring's own `BearerTokenAuthenticationFilter`.

### JwtAuthentication

**Purpose.** The `Authentication` of a request with a verified token. **Methods.** `of` (the only way to create one, from a verified `Jwt`); `authoritiesOf` (roles claim to `ROLE_` authorities); `getPrincipal` and `getName` (the `sub`); `getCredentials` (the token value); `getToken` (the `Jwt` with all claims). **Design decision.** The principal is a plain `String`, so `@AuthenticationPrincipal String username` works without a custom user type; the full claims are one cast away. Spring's resource server has a similar class, `JwtAuthenticationToken` (module 09).

### JwtAuthenticationEntryPoint, ProblemDetailsAccessDeniedHandler, ProblemResponses

**Purpose.** Write every 401 and 403. **Methods.** `commence` picks the RFC 6750 challenge (bare or `invalid_token`) and the detail; `handle` writes the 403; `write` serialises a problem+json body with Jackson. **Relationships.** Called by our filter and by the `ExceptionTranslationFilter`. **Design decision.** Not beans: created in `SecurityConfig` for this chain, as in 01.09.

### AuthController, AuthenticationConfig

**Purpose.** The login API and its manager. **Methods.** `login` authenticates and issues; `loginFailed` maps every `AuthenticationException` to one 401. **Design decision.** The manager is built explicitly (a `ProviderManager` with one `DaoAuthenticationProvider`) and given the `AuthenticationEventPublisher`, so login events still reach the `SecurityEventLogger`.

### CorsConfig, CorsProperties

**Purpose.** One `CorsConfiguration` for `/api/**`. **Design decisions.** Exact origins from configuration (one per environment), only the two request headers the clients use, `WWW-Authenticate` exposed so the SPA can read the reason of a 401, credentials off because there are no cookies, preflights cached for an hour.

### Controllers and the shop

`MeController` (`/api/me`, `/api/me/claims`, `/api/me/name`) shows what the filter put into the context. `ShopController` has one endpoint per access rule; `OrderRequest` has no customer field, so the customer can only come from the token. `JwtDecodeController` is the teaching tool of Step 1. `BookshopService` keeps the catalogue, orders and tickets in memory: module 03 is not about the shop's data.

## 9. Spring Security Internals

### The filter chain

```mermaid
flowchart TB
    F1["DisableEncodeUrlFilter"] --> F2["WebAsyncManagerIntegrationFilter"]
    F2 --> F3["SecurityContextHolderFilter<br/>empty context in, cleared out"]
    F3 --> F4["HeaderWriterFilter"]
    F4 --> F5["CorsFilter<br/>03.10: answers preflights"]
    F5 --> F6["JwtAuthenticationFilter<br/>03.06: Bearer to SecurityContext"]
    F6 --> F7["RequestCacheAwareFilter"]
    F7 --> F8["SecurityContextHolderAwareRequestFilter"]
    F8 --> F9["AnonymousAuthenticationFilter<br/>no token: anonymous"]
    F9 --> F10["SessionManagementFilter<br/>STATELESS: never creates a session"]
    F10 --> F11["ExceptionTranslationFilter<br/>401 / 403 to our handlers"]
    F11 --> F12["AuthorizationFilter<br/>hasRole, hasAnyRole"]
    style F5 fill:#5fa035,color:#fff
    style F6 fill:#5fa035,color:#fff
```

*Figure 9.1 - The filter chain of module 03. No CsrfFilter, no LogoutFilter, no form login, no Basic filter.*

Compared with module 02, four filters are gone (`CsrfFilter`, `LogoutFilter`, `UsernamePasswordAuthenticationFilter`, `RememberMeAuthenticationFilter`) and two are new (`CorsFilter`, our `JwtAuthenticationFilter`). `addFilterBefore(..., UsernamePasswordAuthenticationFilter.class)` uses that class only as a position in Spring's filter order: the class itself is not in the chain. Set `logging.level.org.springframework.security=DEBUG` to see the list printed at startup:

```text
Will secure any request with filters: DisableEncodeUrlFilter, WebAsyncManagerIntegrationFilter,
SecurityContextHolderFilter, HeaderWriterFilter, CorsFilter, JwtAuthenticationFilter, RequestCacheAwareFilter,
SecurityContextHolderAwareRequestFilter, AnonymousAuthenticationFilter, SessionManagementFilter,
ExceptionTranslationFilter, AuthorizationFilter
```

With `TRACE` you also see every filter at work for each request.

### Request flow: from header to controller

```mermaid
flowchart TB
    A["GET /api/orders<br/>Authorization: Bearer eyJ..."] --> B["SecurityContextHolderFilter<br/>sets a deferred empty context"]
    B --> C["CorsFilter: no Origin header, nothing to do"]
    C --> D["JwtAuthenticationFilter.isBearer: yes"]
    D --> E["AccessTokenVerifier.verify<br/>NimbusJwtDecoder.decode"]
    E --> F["JwtAuthentication.of(jwt)<br/>ROLE_USER"]
    F --> G["new SecurityContext set in the holder<br/>and saved as a request attribute"]
    G --> H["AnonymousAuthenticationFilter:<br/>already authenticated, skips"]
    H --> I["AuthorizationFilter:<br/>/api/orders/** hasRole(USER)? yes"]
    I --> J["DispatcherServlet<br/>ShopController.myOrders(alice)"]
    J --> K["SecurityContextHolderFilter finally:<br/>clearContext()"]
```

*Figure 9.2 - Request flow for a valid token.*

### Security flow: inside NimbusJwtDecoder.decode

```mermaid
flowchart TB
    T["token text"] --> P{"JWTParser.parse:<br/>three Base64URL parts, JSON?"}
    P -- "no" --> M["BadJwtException<br/>Malformed token"]
    P -- "PlainJWT (alg none)" --> N["BadJwtException<br/>Unsupported algorithm of none"]
    P -- "SignedJWT" --> K{"JWSKeySelector:<br/>alg == HS256?"}
    K -- "no" --> AE["BadJwtException<br/>Another algorithm expected"]
    K -- "yes" --> S{"MACVerifier:<br/>HMAC(header.payload, key) == signature?"}
    S -- "no" --> IS["BadJwtException<br/>Invalid signature"]
    S -- "yes" --> CV["Claims converted:<br/>exp, iat to Instant, aud to List"]
    CV --> V{"OAuth2TokenValidator chain:<br/>exp present, timestamps, iss, aud, sub"}
    V -- "errors" --> VE["JwtValidationException<br/>all errors collected"]
    V -- "ok" --> J["Jwt"]
```

*Figure 9.3 - Security flow. Cheap structural checks first, the cryptographic check second, the claims last.*

Spring switches off Nimbus's own claim checks (`JWTClaimsSetVerifier`) so that only its `OAuth2TokenValidator` chain decides about the claims. That is why the injected `Clock` of `JwtTimestampValidator` controls expiry, and why a missing `exp` needs our extra validator.

### Sequence: login and the first call

```mermaid
sequenceDiagram
    participant App
    participant Auth as AuthController
    participant AM as AuthenticationManager
    participant TS as AccessTokenService
    participant JF as JwtAuthenticationFilter
    participant Ctl as ShopController
    App->>Auth: POST /api/auth/login (permitAll)
    Auth->>AM: authenticate(username, password)
    AM-->>Auth: Authentication (ROLE_USER, FACTOR_PASSWORD)
    Auth->>TS: issue(authentication)
    TS-->>Auth: AccessToken (signed HS256)
    Auth-->>App: 200 access_token, expires_in 900
    App->>JF: GET /api/orders, Bearer token
    JF->>JF: verify, JwtAuthentication, set context
    JF->>Ctl: hasRole(USER) passed
    Ctl-->>App: 200 orders of alice
```

*Figure 9.4 - Sequence. The AuthenticationManager is used once; the filter never calls it.*

### Exception handling: who writes which answer

```mermaid
flowchart TB
    subgraph IN_FILTER["Inside JwtAuthenticationFilter"]
        A["InvalidAccessTokenException"] --> EP1["entryPoint.commence<br/>401 invalid_token"]
    end
    subgraph IN_ETF["Inside ExceptionTranslationFilter"]
        B["AccessDeniedException from AuthorizationFilter"] --> Q{"anonymous?"}
        Q -- "yes" --> EP2["entryPoint.commence<br/>InsufficientAuthenticationException<br/>401 Bearer"]
        Q -- "no" --> AD["accessDeniedHandler.handle<br/>403"]
    end
    subgraph IN_MVC["Inside Spring MVC"]
        C["AuthenticationException in AuthController"] --> EH["@ExceptionHandler<br/>401 Invalid username or password."]
        D["MethodArgumentNotValidException"] --> PD["problem details<br/>400"]
    end
```

*Figure 9.5 - Three places produce refusals; all of them write problem+json.*

Our filter calls the entry point itself, because the `ExceptionTranslationFilter` only catches exceptions thrown *after* it in the chain, and our filter sits *before* it. The login failure is not a filter matter at all: the controller is reached (the path is public) and handles the exception inside Spring MVC.

### What oauth2ResourceServer() would do

Module 09 replaces most of this tutorial's security code with one line:

```java
http.oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.decoder(jwtDecoder)
        .jwtAuthenticationConverter(converter)));
```

| Our class | Spring's resource server equivalent |
| --- | --- |
| `JwtAuthenticationFilter` | `BearerTokenAuthenticationFilter` + `DefaultBearerTokenResolver` |
| `AccessTokenVerifier` | `JwtAuthenticationProvider` (calls the same `JwtDecoder`) |
| `JwtAuthentication` | `JwtAuthenticationToken`, built by `JwtAuthenticationConverter` |
| `JwtAuthenticationEntryPoint` | `BearerTokenAuthenticationEntryPoint` |
| `ProblemDetailsAccessDeniedHandler` | `BearerTokenAccessDeniedHandler` (`insufficient_scope`) |

The decoder and the validators of Step 4 stay the same. Knowing what each piece does is what makes the one-liner safe to use.

## Part 4 · Produce

What goes wrong with tokens in real projects, what to watch in production, and how to talk about it in an interview.

## 10. Common Mistakes

### 1 · Decoding instead of verifying

> **❌ Wrong approach**
>
> ```text
String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
List<String> roles = JsonPath.read(payload, "$.roles");      // "the token says ADMIN"
```

**Why it happens.** Decoding is easy and the payload "looks right". Gateways and quick helper methods often do it. **Risk.** mallory writes any payload she likes. Anybody becomes an administrator.

> **✅ Correct approach**
>
> ```text
Jwt jwt = verifier.verify(token);            // algorithm, signature, exp, iss, aud, sub
List<String> roles = jwt.getClaimAsStringList("roles");
```

**Verification.** `theDecodeEndpointHappilyDecodesAForgedToken` and `theSignatureProtectsThePayload`.

### 2 · Letting the token choose the algorithm

> **❌ Wrong approach**
>
> ```text
JWSAlgorithm alg = signedJwt.getHeader().getAlgorithm();     // whatever the token says
if (alg == JWSAlgorithm.NONE || signedJwt.verify(verifierFor(alg))) { ... }
```

**Why it happens.** Code that tries to support "all algorithms". **Risk.** The classic `alg: none` attack (no signature at all), and algorithm confusion: an `HS256` token verified with the server's RSA *public* key used as an HMAC secret.

> **✅ Correct approach**
>
> ```text
NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();   // pinned
```

**Verification.** `anUnsignedTokenWithAlgNoneIsRefused`, `anotherHmacAlgorithmIsRefusedEvenWithOurKey`, `anRsaSignedTokenIsRefused`.

### 3 · A weak or committed signing key

> **❌ Wrong approach**
>
> ```text
bookshop.jwt.secret=bXlzZWNyZXQ=          # "mysecret", and in Git
```

**Why it happens.** Tutorials use short keys, and configuration files get committed. **Risk.** One captured token is enough to brute-force a short key offline; a key in Git is readable by everyone with repository access, forever. With the key, anybody can mint ADMIN tokens.

> **✅ Correct approach**
>
> ```text
export BOOKSHOP_JWT_SECRET=$(openssl rand -base64 32)    # 256 random bits, from a secret store in production
```

**Verification.** `aKeyShorterThan256BitsStopsTheApplication`: a 96-bit key stops the application at startup.

### 4 · Not checking audience, issuer or the presence of exp

> **❌ Wrong approach**
>
> ```text
NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).build();   // default validators only
```

**Why it happens.** "The signature is checked, so the token is ours." **Risk.** A genuine token the company issued for another service (same key, different audience) is accepted here. A token without `exp` never expires, because the timestamp validator only checks `exp` when it is there.

> **✅ Correct approach**
>
> ```text
decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(List.of(
        new JwtClaimValidator<Object>(JwtClaimNames.EXP, Objects::nonNull),
        timestamps, new JwtIssuerValidator(issuer),
        new JwtClaimValidator<List<String>>(JwtClaimNames.AUD, aud -> aud != null && aud.contains(audience)),
        new JwtClaimValidator<String>(JwtClaimNames.SUB, sub -> sub != null && !sub.isBlank()))));
```

**Verification.** `aWrongAudienceIsRefused`, `aWrongIssuerIsRefused`, `aTokenWithoutExpIsRefused`.

### 5 · The JWT filter as a @Component

> **❌ Wrong approach**
>
> ```java
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter { ... }
// and in SecurityConfig: .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
```

**Why it happens.** Many online examples do it, and it seems to work. **Risk.** Spring Boot also registers the bean as a servlet filter for every request, outside the security chain. It runs twice; on the outer run it may write a 401 for paths the chain would have allowed, or set a context that the chain then replaces.

> **✅ Correct approach**
>
> ```text
.addFilterBefore(new JwtAuthenticationFilter(verifier, entryPoint), UsernamePasswordAuthenticationFilter.class)
// or keep the bean and disable its servlet registration with a FilterRegistrationBean(enabled = false)
```

**Verification.** With DEBUG logging, `JwtAuthenticationFilter` appears once, inside "Will secure any request with filters".

### 6 · Swallowing an invalid token

> **❌ Wrong approach**
>
> ```text
try { authenticate(token); } catch (Exception ex) { /* ignore, continue anonymous */ }
chain.doFilter(request, response);
```

**Why it happens.** "The authorization rules will refuse it anyway." **Risk.** On public endpoints the client gets 200 and never learns its token is broken; on protected ones it gets the bare challenge instead of `invalid_token`, so it cannot tell "send a token" from "get a new one". Catching `Exception` also hides bugs.

> **✅ Correct approach**
>
> ```text
catch (InvalidAccessTokenException ex) {
    securityContextHolderStrategy.clearContext();
    entryPoint.commence(request, response, ex);
    return;
}
```

**Verification.** `aBrokenTokenIsRefusedEvenOnAPublicEndpoint`.

### 7 · Forgetting STATELESS

> **❌ Wrong approach**
>
> ```java
http.csrf(AbstractHttpConfigurer::disable)
    .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);   // no sessionManagement
```

**Why it happens.** The token "obviously" makes the API stateless. **Risk.** Anything that asks for a session (a request cache, a library, an error page) creates one, and the context may be saved in it. A later request with only the `JSESSIONID` cookie is authenticated without a token, and with CSRF off, that cookie is open to CSRF.

> **✅ Correct approach**
>
> ```text
.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
```

**Verification.** `theLoginCreatesNoSessionAndNoCookie`, `theNextRequestWithoutTheTokenIsAnonymousAgain`, and `RealServerTests` (no `Set-Cookie` on a real Tomcat).

### 8 · CORS with a wildcard, or only in Spring MVC

> **❌ Wrong approach**
>
> ```java
@Override
public void addCorsMappings(CorsRegistry registry) {          // WebMvcConfigurer only
    registry.addMapping("/**").allowedOrigins("*").allowedHeaders("*");
}
```

**Why it happens.** The browser shows a CORS error and the quickest fix is a star. **Risk.** Any website may read the answers of the API for any user whose token it gets. And the preflight still fails: it reaches the security chain first, without a token, and gets 401.

> **✅ Correct approach**
>
> ```java
http.cors(Customizer.withDefaults());       // uses the CorsConfigurationSource bean
api.setAllowedOrigins(List.of("http://localhost:5173"));   // exact origins, per environment
```

**Verification.** `thePreflightNeedsNoToken`, `aPreflightFromAnotherOriginIsRefused`.

### 9 · Long-lived access tokens

> **❌ Wrong approach**
>
> ```text
bookshop.jwt.access-token-validity=30d     # "users hate logging in"
```

**Why it happens.** Without refresh tokens, a short lifetime means frequent logins. **Risk.** A token copied from a log, a proxy or a stolen phone works for a month, and module 03 has no way to revoke it. Removing a user's ADMIN role takes a month to take effect.

> **✅ Correct approach**
>
> ```text
bookshop.jwt.access-token-validity=15m     # plus refresh tokens (module 04) for long sessions
```

**Verification.** `afterThatTheTokenIsExpired`; `expires_in` in the login answer.

## 11. Production Considerations

### Security risks and best practices

- **TLS everywhere.** A Bearer token is as good as a password while it lives. Over plain HTTP anybody on the network can copy and replay it. Terminate TLS in front of the API and set HSTS (module 23).
- **Short access tokens.** 5 to 15 minutes. Longer sessions come from refresh tokens with rotation and revocation (module 04), not from longer access tokens.
- **Minimal claims.** Only what authorization needs. No personal data beyond the user name; no internal ids an attacker could use elsewhere.
- **Pinned algorithm, all validators.** `exp` required, `iss` and `aud` checked, `sub` present. Review the decoder configuration like you review SQL.
- **Token storage in browsers.** In-memory is safest against XSS but lost on reload; `localStorage` is readable by any injected script; an `HttpOnly` cookie protects against XSS but needs CSRF protection again. Module 17 compares them; many teams use the Backend-for-Frontend pattern (module 19).
- **Stale authority.** A disabled user keeps access until `exp`. If that is unacceptable for some operations (payments, admin actions), check the database there, or shorten the token for those users.

### Performance

Verifying an HS256 token is one HMAC-SHA256 computation over a few hundred bytes plus JSON parsing: microseconds, no I/O. That is the main performance win over a session store or a token introspection call. RS256 verification is slower (an RSA operation, still well under a millisecond) but lets other services verify without the secret. The login is the expensive request: BCrypt is slow on purpose (01.04).

### Scalability

Every instance with the same key can verify every token; no sticky sessions, no session replication, no shared cache. Scaling out is "start another container with the same `BOOKSHOP_JWT_SECRET`". The same property makes key distribution the critical part: every instance needs the key, and rotating it needs a plan (module 30: JWK sets and `kid`).

### Observability, logging and monitoring

- **Log:** logins (user, result, exception class), issued tokens (user, `jti`, `exp`), rejected tokens (reason, decoder detail, method and path), authorization denials.
- **Never log:** the token, the `Authorization` header, the password, the signing key. A logged token is a usable credential until `exp`. Check that access logs of proxies and load balancers do not record the header.
- **Monitor:** the rate of `TOKEN rejected reason=INVALID`; a spike means a forging attempt or a key mismatch between instances after a deployment. A spike of `EXPIRED` right after a deployment can mean a clock problem.

### Containerization and cloud deployment

The jar-only image of every tutorial runs unchanged. The container needs `BOOKSHOP_JWT_SECRET` (from Docker secrets, Kubernetes secrets or a vault, never baked into the image) and `BOOKSHOP_CORS_ALLOWED_ORIGINS`. Keep the containers' clocks synchronised (they use the host's clock; make sure the hosts run NTP).

```bash
./mvnw package
export BOOKSHOP_JWT_SECRET=$(openssl rand -base64 32)
docker compose up --build
```

### Configuration and secrets

- One secret per environment; never share the production key with test or development.
- `bookshop.jwt.issuer` should be the public URL of the API in each environment; `bookshop.jwt.audience` names the clients this API serves.
- CORS origins per environment: `http://localhost:5173` in development, the real SPA domain in production. Never `*`.
- Disable Swagger UI in production or protect it (`springdoc.swagger-ui.enabled=false`).

### Maintenance and upgrades

Keep Spring Security and Nimbus JOSE + JWT up to date; JWT libraries have had serious vulnerabilities (algorithm confusion, parsing bugs). The tests of this tutorial pin the behaviour: an upgrade that changes the decoder's error messages fails `ExpirationTests` immediately. When the API grows into several services, move from this hand-built filter to `oauth2ResourceServer()` (module 09) and from HS256 to RS256 or ES256 with a JWK set (modules 09, 10, 30).

## 12. Interview Preparation

### Beginner questions

**1. What is a JWT made of?**

**Short answer:** A header, a payload and a signature, each Base64URL-encoded and joined by dots.

**Detailed explanation:** The header names the algorithm (`HS256`) and type; the payload holds claims such as `sub` and `exp`; the signature is a MAC or digital signature over the first two parts.

**Real-world context:** Every OAuth2 and OpenID Connect provider issues tokens in this format.

**2. Can a client read the payload of its token?**

**Short answer:** Yes. A signed JWT is encoded, not encrypted.

**Detailed explanation:** Base64URL is reversible without a key. The signature protects integrity (nobody can change it), not confidentiality (everybody can read it).

**Real-world context:** jwt.io and browser developer tools show any token's claims.

**3. How does the client send the token?**

**Short answer:** In the `Authorization: Bearer <token>` header.

**Detailed explanation:** RFC 6750 defines the Bearer scheme. Whoever holds the token is treated as its owner, so it must travel only over TLS and never in URLs.

**Real-world context:** Mobile apps, SPAs, Postman's "Bearer Token" auth type.

**4. What is the difference between 401 and 403 in this API?**

**Short answer:** 401: no valid token. 403: a valid token without the needed role.

**Detailed explanation:** 401 comes with `WWW-Authenticate: Bearer` and tells the client to (re-)authenticate; 403 means a new token will not help.

**Real-world context:** Apps show the login screen on 401 and an "access denied" message on 403.

### Intermediate questions

**5. Which claims must the server validate, and in which order?**

**Short answer:** First algorithm and signature, then `exp` (and `nbf`), `iss`, `aud`, and the presence of `sub`.

**Detailed explanation:** Claims of an unverified token are attacker input. Only after the signature is confirmed do the claims become facts worth checking. `NimbusJwtDecoder` runs the validators after the signature.

**Real-world context:** Misconfigured audience checks have let tokens for one service open another.

**6. Why is CSRF protection disabled for this API, and when would that be wrong?**

**Short answer:** Because no cookie authenticates a request; it is wrong as soon as one does.

**Detailed explanation:** CSRF exploits credentials the browser attaches automatically. The `Authorization` header is set by JavaScript and cannot be set by another site. A JWT in a cookie, a session, or remember-me brings CSRF back.

**Real-world context:** SPAs that store the token in an HttpOnly cookie must keep CSRF protection on (module 15).

**7. How does a token become an authenticated request in Spring Security?**

**Short answer:** A filter verifies it, builds an `Authentication` with the token's authorities, and sets a new `SecurityContext`.

**Detailed explanation:** The filter sits before the `AnonymousAuthenticationFilter` and the `AuthorizationFilter`; with STATELESS the context is never saved in a session and is cleared after the request by the `SecurityContextHolderFilter`.

**Real-world context:** `BearerTokenAuthenticationFilter` of the resource server does the same (module 09).

**8. Why does a browser need CORS to call this API, and why must the preflight work without a token?**

**Short answer:** The same-origin policy hides cross-origin answers; the preflight never carries credentials.

**Detailed explanation:** A request with `Authorization` or a JSON body triggers an `OPTIONS` preflight. `http.cors()` answers it in a `CorsFilter` before authentication; otherwise it would get 401 and the browser would block the real request.

**Real-world context:** The most common "it works in Postman but not in the browser" problem.

### Senior questions

**9. What are the security consequences of not loading the user on each request?**

**Short answer:** Fast and stateless, but disabled users and removed roles stay effective until `exp`.

**Detailed explanation:** The token is a cached authorization decision. Mitigations: short lifetimes, refresh tokens checked against the database (module 04), a deny list by `jti`, or a database check for high-risk operations only.

**Real-world context:** Incident response: "we disabled the account, why is it still calling the API?"

**10. Explain the alg: none and algorithm-confusion attacks.**

**Short answer:** Both trick a verifier that trusts the token's header to skip or weaken the signature check.

**Detailed explanation:** `none`: the token claims to be unsigned. Confusion: an attacker signs with HMAC using the server's public RSA key as the secret; a verifier that picks the algorithm from the header accepts it. Defence: the server pins algorithm and key type.

**Real-world context:** Several JWT libraries had CVEs for exactly these.

**11. How would you rotate the HS256 key without logging everybody out?**

**Short answer:** Sign with the new key, verify with both for one token lifetime, then drop the old one.

**Detailed explanation:** The `kid` header tells the decoder which key to use; a JWK set with two keys and a JWK-source-based decoder selects by `kid`. After `validity + skew`, no token signed with the old key is valid anyway.

**Real-world context:** Module 30 implements key rotation with JWK sets.

### Architect questions

**12. When would you choose sessions over JWTs for a new system?**

**Short answer:** For server-rendered or same-site browser applications that need instant logout and simple, safe storage.

**Detailed explanation:** Sessions give revocation for free and keep the credential in an HttpOnly cookie. JWTs shine for non-browser clients, several services and many instances. Many architectures combine them: a session between browser and a Backend-for-Frontend, tokens from there to the APIs.

**Real-world context:** The BFF pattern recommended for SPAs by the OAuth 2.0 for Browser-Based Apps guidance.

**13. HS256 or RS256 for a platform of ten services?**

**Short answer:** Asymmetric (RS256 or ES256), issued by one authorization server.

**Detailed explanation:** With HS256 every service that verifies can also mint tokens; one compromised service compromises all. With a private key in one place and public keys published as a JWK set, services verify but cannot issue, and rotation is a JWK set update.

**Real-world context:** Keycloak, Entra ID and Spring Authorization Server publish `/.well-known/jwks.json` (modules 09, 10).

**14. How do you design the claims of an access token for many APIs?**

**Short answer:** Standard claims plus coarse permissions (scopes or roles), one audience per API, no personal data.

**Detailed explanation:** Fine-grained rules belong in the services; tokens grow with every claim and travel with every request. Use `aud` so a token for the order service cannot open the admin service; prefer scopes for what a client may do and roles for who the user is.

**Real-world context:** Token bloat and over-broad audiences are common findings in security reviews.

## Part 5 · Practice

Change it, break it, fix it, extend it. Then the summary, further reading, and what comes next.

## 13. Hands-On Exercises

All exercises start from the finished project. Run `./mvnw test` before and after; undo the changes of an exercise before starting the next one.

#### Exercise 1 · Accept an unverified token (Break)

**Goal.** See mistake 1 of Chapter 10 succeed.

**Hints.** In `JwtAuthenticationFilter`, replace `verifier.verify(...)` with a `Jwt` built from `JwtInspector`'s decoded parts (`Jwt.withTokenValue(token).headers(h -> h.putAll(parts.header())).claims(c -> c.putAll(parts.payload())).build()`). Send alice's token with the payload changed to `"roles":["ADMIN","USER"]` to `/api/admin/users`.

**Expected result.** 200 and the list of users for alice. `theSignatureProtectsThePayload` and most of `TokenValidationTests` fail. Undo.

#### Exercise 2 · A five-minute token (Modify)

**Goal.** Change the lifetime and see every place that depends on it.

**Hints.** Set `bookshop.jwt.access-token-validity=5m`. Log in and look at `expires_in`. Run `ExpirationTests`.

**Expected result.** `expires_in: 300`. The expiration tests that move the clock by 14 minutes now fail: they document the 15-minute rule. Update them to the new value, or put the old value back.

#### Exercise 3 · Forget the audience (Break)

**Goal.** See why `aud` matters.

**Hints.** Remove the audience validator from `JwtConfig.accessTokenValidator`. In a test, sign a token with the test key and `aud = "reporting-service"`, and call `/api/me`.

**Expected result.** 200: a token meant for another service of the same company opens this one. `aWrongAudienceIsRefused` fails. Undo.

#### Exercise 4 · The filter that runs twice (Fix)

**Goal.** Recognise and fix mistake 5.

**Hints.** Turn `JwtAuthenticationFilter` into a `@Component` with constructor injection and inject it into `SecurityConfig`. Add a log line at the start of `doFilterInternal` and call `/api/me` with a token.

**Expected result.** The log line appears twice per request. Fix it with a `FilterRegistrationBean<JwtAuthenticationFilter>` whose `setEnabled(false)`, or go back to `new`. Then it appears once.

#### Exercise 5 · An email claim, done right (Extend)

**Goal.** Decide what belongs in a token.

**Hints.** The SPA wants to show the user's email address. Option A: add an `email` claim in `AccessTokenService`. Option B: add `GET /api/me/profile` that reads the `UserAccount` by `authentication.getName()`. Implement B, and write one sentence on why.

**Expected result.** The profile endpoint returns the address; the token stays free of personal data, and a changed address is visible at once instead of after the next login.

#### Exercise 6 · Log out, on the server (Extend)

**Goal.** Feel the limit of stateless tokens, and prepare module 04.

**Hints.** Add `POST /api/auth/logout` that stores the caller's `jti` with its `exp` in a `ConcurrentHashMap`. Add a validator to the decoder (or a check in the filter) that refuses a listed `jti`. Remove entries after `exp`.

**Expected result.** After the logout, the same token gets 401. Then ask: what happens with two instances of the API? (Answer in module 04: a shared store, or short tokens plus refresh-token revocation.)

#### Exercise 7 · Let a second SPA in (Modify)

**Goal.** Change CORS through configuration only.

**Hints.** Serve `browser-client/` on port 5174 and see the browser block it. Start the API with `BOOKSHOP_CORS_ALLOWED_ORIGINS=http://localhost:5173,http://localhost:5174`.

**Expected result.** Both origins work; `https://evil.example` still gets 403 for its preflight.

#### Exercise 8 · RS256 (Extend)

**Goal.** Separate "who may issue" from "who may verify".

**Hints.** Generate an RSA key pair at startup (`KeyPairGenerator.getInstance("RSA")`, 2048 bits). Encoder: `NimbusJwtEncoder.withKeyPair(publicKey, privateKey).build()`; decoder: `NimbusJwtDecoder.withPublicKey(publicKey).signatureAlgorithm(SignatureAlgorithm.RS256).build()`. Header: `JwsHeader.with(SignatureAlgorithm.RS256)`.

**Expected result.** All tests that use real logins pass; the test tokens signed with the HMAC test key are now refused (update `TestTokens`). The header says `RS256`, and the signature is 256 bytes instead of 32.

### Solutions

**Exercise 1.** The decoded parts contain whatever the sender wrote. Without `verifier.verify`, the signature is never computed, so the changed payload is accepted. This is why only `AccessTokenVerifier` may produce the `Jwt` that the filter uses.

**Exercise 2.** `expires_in` is computed from `iat` and `exp`, which come from the property. The validator does not need a change: it compares `exp` with the clock, wherever `exp` came from.

**Exercise 3.** The signature is still correct: the same key signed it. Only the audience check tells "for us" from "for somebody else". Companies that share one signing key across services depend on it completely.

**Exercise 4.** Spring Boot's `ServletContextInitializerBeans` registers every `Filter` bean in the servlet container. The `FilterChainProxy` also calls it. `FilterRegistrationBean.setEnabled(false)` keeps the bean but removes the container registration.

**Exercise 5.** Option B: the token travels with every request and is readable by everybody who sees it; the email is needed by one screen. Personal data in a token is also stale until the next login.

**Exercise 6.** A sketch of the validator: `new JwtClaimValidator<String>(JwtClaimNames.JTI, jti -> !denyList.containsKey(jti))`. With two instances, each has its own map; the logout only works on the instance that received it. That is the start of module 04.

**Exercise 7.** `CorsProperties.allowedOrigins` is a `List<String>`; Spring Boot splits a comma-separated value. No code change.

**Exercise 8.** With RS256 the API could publish its public key, and other services could verify tokens without being able to create them. Module 09 consumes such keys from a JWK set URL; module 30 rotates them.

## 14. Summary

### Back to the bookshop

The mobile team got their login endpoint: JSON in, token out, and the token in a header on every request. The SPA on another origin calls the API, because CORS allows exactly that origin. The operations team runs ten instances; each one verifies any token with the shared key, and none of them keeps a session. The security team got their answers: a token lives 15 minutes, a forged or changed token is refused, the reason goes to the log and not to the attacker, and the app knows from `error_description` when to show the login again. And alice's edited `"roles":["ADMIN"]`? The signature did not match. Reading a token is free; writing one takes the key.

### What was learned

- **03.01** A JWT is header, payload and signature in Base64URL. Decoded is not verified.
- **03.02** Registered claims (`iss`, `sub`, `aud`, `iat`, `exp`, `jti`) and one private claim (`roles`); nothing secret.
- **03.03** `NimbusJwtEncoder` signs with HS256 and a 256-bit key checked at startup.
- **03.04** `NimbusJwtDecoder` pins the algorithm, checks the signature, then the validators.
- **03.05** `POST /api/auth/login` checks the password once, with the AuthenticationManager, and answers an OAuth-style token response.
- **03.06** A `OncePerRequestFilter` reads the Bearer header; no token is anonymous, a bad token is a 401.
- **03.07** A new `SecurityContext` with a `JwtAuthentication`, for one request; STATELESS.
- **03.08** 15 minutes, 30 seconds of skew, one injected `Clock`.
- **03.09** RFC 6750 challenges and problem+json; the client learns "expired" or "invalid", the log learns why.
- **03.10** CSRF off because no cookie authenticates; CORS on for exact origins, preflights before authentication.
- **03.11** One chain, 105 tests, a 22-request Postman collection.

### Key takeaways

1. The key is everything. Protect it, make it long and random, keep it out of Git.
2. The server decides the algorithm, never the token.
3. Check `exp`, `iss` and `aud` on every request, and require `exp`.
4. A token is a cached decision: short lifetimes, and module 04 for revocation.
5. CSRF off is a consequence of "no cookies", not of "it is an API".

### Important classes

Spring: `JwtEncoder`, `NimbusJwtEncoder`, `JwtDecoder`, `NimbusJwtDecoder`, `Jwt`, `JwtClaimsSet`, `JwsHeader`, `JwtTimestampValidator`, `JwtIssuerValidator`, `JwtClaimValidator`, `DelegatingOAuth2TokenValidator`, `OncePerRequestFilter`, `AbstractAuthenticationToken`, `SecurityContextHolderStrategy`, `RequestAttributeSecurityContextRepository`, `CorsConfigurationSource`. Project: `JwtConfig`, `AccessTokenService`, `AccessTokenVerifier`, `JwtAuthenticationFilter`, `JwtAuthentication`, `JwtAuthenticationEntryPoint`, `CorsConfig`.

### Important annotations

`@ConfigurationProperties`, `@AuthenticationPrincipal`, `@ExceptionHandler`, `@JsonProperty`, `@Valid` and `@NotBlank`, `@SecurityScheme`, and in the tests `@TestConfiguration` with `@Primary` for the movable clock.

### Important design patterns

- **Stateless authentication:** the credential carries the state; the server keeps none.
- **Single entrance:** one class (`AccessTokenVerifier`) may say "genuine".
- **Fail closed:** an invalid token ends the request, even on a public path; a short key ends the startup.
- **Translate at the boundary:** library exceptions become one domain exception with a client-safe reason.
- **Injectable time:** a `Clock` bean makes expiry testable.

## 15. Further Reading

### Official Spring documentation

- Spring Security reference, OAuth 2.0 Resource Server JWT (the decoder, validators and what `oauth2ResourceServer` does): [docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)
- Spring Security reference, Bearer Token Resolution and Failure: [docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/bearer-tokens.html](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/bearer-tokens.html)
- Spring Security reference, Architecture (filters, `SecurityContextHolder`): [docs.spring.io/spring-security/reference/servlet/architecture.html](https://docs.spring.io/spring-security/reference/servlet/architecture.html)
- Spring Security reference, CORS: [docs.spring.io/spring-security/reference/servlet/integrations/cors.html](https://docs.spring.io/spring-security/reference/servlet/integrations/cors.html)
- Spring Security reference, CSRF, "When to use CSRF protection": [docs.spring.io/spring-security/reference/features/exploits/csrf.html](https://docs.spring.io/spring-security/reference/features/exploits/csrf.html)
- Spring Security reference, Session Management (stateless): [docs.spring.io/spring-security/reference/servlet/authentication/session-management.html](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html)

### OWASP

- JSON Web Token Cheat Sheet for Java: [cheatsheetseries.owasp.org/cheatsheets/JSON_Web_Token_for_Java_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/JSON_Web_Token_for_Java_Cheat_Sheet.html)
- REST Security Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/REST_Security_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/REST_Security_Cheat_Sheet.html)
- Cross-Site Request Forgery Prevention Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html)
- OWASP API Security Top 10, API2 Broken Authentication: [owasp.org/API-Security/editions/2023/en/0xa2-broken-authentication/](https://owasp.org/API-Security/editions/2023/en/0xa2-broken-authentication/)
- ASVS, V3 Session Management and V51 OAuth and OIDC (self-contained tokens): [owasp.org/www-project-application-security-verification-standard/](https://owasp.org/www-project-application-security-verification-standard/)

### RFCs and standards

- RFC 7519, JSON Web Token (JWT): [datatracker.ietf.org/doc/html/rfc7519](https://datatracker.ietf.org/doc/html/rfc7519)
- RFC 7515, JSON Web Signature (JWS): [datatracker.ietf.org/doc/html/rfc7515](https://datatracker.ietf.org/doc/html/rfc7515)
- RFC 7518, JSON Web Algorithms (HS256 key length, section 3.2): [datatracker.ietf.org/doc/html/rfc7518#section-3.2](https://datatracker.ietf.org/doc/html/rfc7518#section-3.2)
- RFC 8725, JSON Web Token Best Current Practices: [datatracker.ietf.org/doc/html/rfc8725](https://datatracker.ietf.org/doc/html/rfc8725)
- RFC 6750, Bearer Token Usage (the `WWW-Authenticate` errors): [datatracker.ietf.org/doc/html/rfc6750#section-3](https://datatracker.ietf.org/doc/html/rfc6750#section-3)
- RFC 6749, section 5.1, the token response: [datatracker.ietf.org/doc/html/rfc6749#section-5.1](https://datatracker.ietf.org/doc/html/rfc6749#section-5.1)
- RFC 9457, Problem Details for HTTP APIs: [datatracker.ietf.org/doc/html/rfc9457](https://datatracker.ietf.org/doc/html/rfc9457)
- Fetch Standard, CORS protocol: [fetch.spec.whatwg.org/#http-cors-protocol](https://fetch.spec.whatwg.org/#http-cors-protocol)

### Other trusted resources

- Nimbus JOSE + JWT, examples and algorithm selection: [connect2id.com/products/nimbus-jose-jwt/examples](https://connect2id.com/products/nimbus-jose-jwt/examples)
- MDN, Cross-Origin Resource Sharing: [developer.mozilla.org/en-US/docs/Web/HTTP/Guides/CORS](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/CORS)
- IETF draft, OAuth 2.0 for Browser-Based Applications (token storage, BFF): [datatracker.ietf.org/doc/draft-ietf-oauth-browser-based-apps/](https://datatracker.ietf.org/doc/draft-ietf-oauth-browser-based-apps/)

## 16. Next Tutorial

### 04.01 Refresh Fundamentals

Module 03 is complete. The bookshop has a stateless API: a login that issues a signed access token, a filter that verifies it on every request, roles from claims, clear 401 and 403 answers, and CORS for its SPA. All of it rests on one idea: the server trusts a token because of its signature, and forgets everything else.

That idea has two open problems, both visible in this tutorial. First, every 15 minutes the app must ask for the password again; customers will not accept that. Second, the server cannot take a token back: "log out", "disable this account" and "this phone was stolen" all wait for `exp`. Module 04 solves both with a second kind of token: a **refresh token**, long-lived, stored by the server, exchanged for new access tokens, rotated on every use and revocable. Tutorial 04.01 starts with why refresh tokens exist and how they differ from access tokens.

```mermaid
flowchart TB
    M2["Module 02<br/>Form Login<br/>02.01"] --> A["03.01 JWT Authentication<br/>the whole module 03"]
    A --> B["04.01 Refresh Fundamentals"]
    B --> C["04.02 Persistence"] --> D["04.03 Rotation"]
    style A fill:#5fa035,color:#fff
    style B fill:#eef3ef,stroke:#5fa035,stroke-width:3px
```

*Figure 16.1 - Module 03 is complete; module 04 begins.*

> **A problem this project cannot handle yet**
>
> erin reports her phone stolen at 12:00. Support disables her account at 12:01. The thief's app still has a token issued at 11:55, valid until 12:10, and it keeps placing orders until then. The bookshop can see every request in the log, and cannot stop a single one. Module 04 can.

## Appendix A: Annotation Reference

#### @ConfigurationProperties, @ConfigurationPropertiesScan

- **Purpose:** Bind a group of properties (`bookshop.jwt.*`, `bookshop.cors.*`) to a record.
- **Lifecycle:** Bound once at startup; `15m` becomes a `Duration`, a comma-separated list a `List<String>`.
- **Example:** `@ConfigurationProperties("bookshop.jwt") public record JwtProperties(String issuer, ...)`
- **Common mistake:** Forgetting `@ConfigurationPropertiesScan` (or `@EnableConfigurationProperties`): the record is never created.
- **Related:** `@Value` for single values.

#### @Configuration, @Bean

- **Purpose:** Declare the key, the encoder, the decoder, the CORS source, the AuthenticationManager, the clock and the filter chain.
- **Lifecycle:** Called once at startup; the results are singletons shared by every request.
- **Example:** `@Bean JwtDecoder jwtDecoder(SecretKey key, JwtProperties p, Clock clock)`
- **Common mistake:** Declaring the JWT filter as a `@Bean` or `@Component`: it is then also registered as a servlet filter.
- **Related:** `@Component`, `@Service`.

#### @RestController, @PostMapping, @GetMapping, @RequestBody

- **Purpose:** The JSON endpoints: login, decode, me, books, orders, tickets, users.
- **Lifecycle:** Reached only after the whole security filter chain has passed the request.
- **Example:** `@PostMapping("/api/auth/login") public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest r)`
- **Common mistake:** Reading the `Authorization` header in a controller. The filter has done it; use the `Authentication`.
- **Related:** `@ExceptionHandler`, `@AuthenticationPrincipal`.

#### @AuthenticationPrincipal

- **Purpose:** Inject `Authentication.getPrincipal()` into a controller method.
- **Lifecycle:** Resolved per request from the `SecurityContext` the JWT filter filled.
- **Example:** `public List<Order> myOrders(@AuthenticationPrincipal String username)`
- **Common mistake:** Declaring a type the principal is not (for example `UserDetails`): the parameter is `null`. For `JwtAuthentication` the principal is a `String`.
- **Related:** An `Authentication` parameter, `@CurrentUser` (01.09, a meta-annotation).

#### @ExceptionHandler

- **Purpose:** Turn a failed login (`AuthenticationException`) into one 401, and a non-JWT into a 400.
- **Lifecycle:** Called by Spring MVC when a method of the same controller throws.
- **Example:** `@ExceptionHandler(AuthenticationException.class) ResponseEntity<ProblemDetail> loginFailed(...)`
- **Common mistake:** Expecting it to handle exceptions of the filter chain. Filters run before MVC; that is what the entry point is for.
- **Related:** `@ControllerAdvice`, `ProblemDetail`.

#### @Valid, @NotBlank, @Min, @Max

- **Purpose:** Reject a login without user name or password, and an order with a silly quantity, with 400.
- **Lifecycle:** Checked by Spring MVC before the controller method runs.
- **Example:** `public record LoginRequest(@NotBlank String username, @NotBlank String password)`
- **Common mistake:** Forgetting `@Valid` on the parameter: the constraints are never checked.
- **Related:** `spring.mvc.problemdetails.enabled=true` for problem+json answers.

#### @JsonProperty

- **Purpose:** Write the OAuth 2.0 field names `access_token`, `token_type`, `expires_in`.
- **Lifecycle:** Read by Jackson when the record is serialised.
- **Example:** `@JsonProperty("access_token") String accessToken`
- **Common mistake:** camelCase names (`accessToken`) that standard OAuth clients do not recognise.
- **Related:** Jackson 3 keeps its annotations in `com.fasterxml.jackson.annotation`.

#### @OpenAPIDefinition, @SecurityScheme, @SecurityRequirements, @Operation

- **Purpose:** Swagger UI with an "Authorize" button for a Bearer JWT; the login and public endpoints marked as needing no token.
- **Lifecycle:** Read by springdoc when it builds `/v3/api-docs`.
- **Example:** `@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")`
- **Common mistake:** Forgetting to permit `/swagger-ui/**` and `/v3/api-docs/**` in the chain: Swagger UI gets 401.
- **Related:** `@Tag`, `@ApiResponse`.

#### @Entity, @Table, @Column, @ElementCollection, @Transactional

- **Purpose:** The users table of module 02, read at login and by the admin endpoint.
- **Lifecycle:** Validated against the Flyway schema at startup (`ddl-auto=validate`).
- **Example:** `@Entity @Table(name = "app_user") public class UserAccount`
- **Common mistake:** Loading the user from the database in the JWT filter "to be safe" on every request, and losing the point of a stateless token without saying so.
- **Related:** Spring Data `JpaRepository`.

#### @EventListener

- **Purpose:** One log line per login success, login failure and authorization refusal.
- **Lifecycle:** Called synchronously when the `AuthenticationEventPublisher` or the `AuthorizationEventPublisher` publishes.
- **Example:** `@EventListener public void onAuthenticationFailure(AbstractAuthenticationFailureEvent event)`
- **Common mistake:** A hand-built `ProviderManager` without `setAuthenticationEventPublisher`: no login events.
- **Related:** `AuthenticationSuccessEvent`, `AuthorizationDeniedEvent`.

#### @SpringBootTest, @AutoConfigureMockMvc, @ActiveProfiles, @Import, @TestConfiguration, @Primary, @ParameterizedTest

- **Purpose:** The whole application in tests, with an in-memory database, a test key and a clock the test can move.
- **Lifecycle:** One application context per distinct configuration, cached between test classes.
- **Example:** `@TestConfiguration class TestClockConfig { @Bean @Primary MutableClock testClock() {...} }`
- **Common mistake:** Tests that sleep 15 minutes, or that compare `exp` with `Instant.now()` and fail at second boundaries.
- **Related:** `@CsvSource`, `@LocalServerPort`.

## Appendix B: Class Reference

#### JwtEncoder, NimbusJwtEncoder, JwtClaimsSet, JwsHeader, JwtEncoderParameters

- **Purpose:** Build and sign a JWT.
- **Methods:** `NimbusJwtEncoder.withSecretKey(key).algorithm(HS256).build()`; `JwtClaimsSet.builder().issuer().subject().audience().issuedAt().expiresAt().id().claim()`; `JwsHeader.with(alg).type("JWT")`; `encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue()`.
- **Relationships:** Used by `AccessTokenService`; the key comes from `JwtConfig`.
- **Usage:** `encoder.encode(JwtEncoderParameters.from(header, claims))`

#### JwtDecoder, NimbusJwtDecoder, Jwt

- **Purpose:** Parse, verify and validate a token; represent a verified token.
- **Methods:** `NimbusJwtDecoder.withSecretKey(key).macAlgorithm(HS256).build()`; `setJwtValidator`; `decode(token)`; on `Jwt`: `getSubject`, `getId`, `getIssuedAt`, `getExpiresAt`, `getAudience`, `getClaimAsStringList`, `getClaims`, `getHeaders`, `getTokenValue`.
- **Relationships:** Used by `AccessTokenVerifier`; throws `BadJwtException` and `JwtValidationException` (both `JwtException`).
- **Usage:** `Jwt jwt = decoder.decode(token)`

#### OAuth2TokenValidator, DelegatingOAuth2TokenValidator, JwtTimestampValidator, JwtIssuerValidator, JwtClaimValidator

- **Purpose:** Check the claims of a token whose signature is already verified.
- **Methods:** `validate(Jwt)` returns an `OAuth2TokenValidatorResult` with errors; `JwtTimestampValidator(Duration skew)` and `setClock`; `JwtClaimValidator(claim, predicate)`.
- **Relationships:** Set on the decoder; failures become a `JwtValidationException` with all errors.
- **Usage:** `new JwtClaimValidator<Object>(JwtClaimNames.EXP, Objects::nonNull)`

#### OncePerRequestFilter

- **Purpose:** Base class for a filter that must run once per request.
- **Methods:** `doFilterInternal`; `shouldNotFilter`, `shouldNotFilterErrorDispatch` (true by default).
- **Relationships:** Our `JwtAuthenticationFilter` extends it; added with `HttpSecurity.addFilterBefore`.
- **Usage:** `public class JwtAuthenticationFilter extends OncePerRequestFilter`

#### AbstractAuthenticationToken, SecurityContextHolderStrategy, SecurityContext, RequestAttributeSecurityContextRepository

- **Purpose:** Represent and store the authenticated caller for one request.
- **Methods:** `setAuthenticated`, `setDetails`; `createEmptyContext`, `setContext`, `clearContext`; `saveContext`.
- **Relationships:** `JwtAuthentication` extends `AbstractAuthenticationToken`; the `SecurityContextHolderFilter` clears the holder after the request.
- **Usage:** `SecurityContext c = strategy.createEmptyContext(); c.setAuthentication(a); strategy.setContext(c);`

#### AuthenticationEntryPoint, AccessDeniedHandler, ExceptionTranslationFilter

- **Purpose:** Write 401 and 403 answers.
- **Methods:** `commence(request, response, AuthenticationException)`; `handle(request, response, AccessDeniedException)`.
- **Relationships:** The `ExceptionTranslationFilter` calls them for refusals of the `AuthorizationFilter`; our JWT filter calls the entry point directly.
- **Usage:** `.exceptionHandling(e -> e.authenticationEntryPoint(ep).accessDeniedHandler(adh))`

#### CorsConfiguration, CorsConfigurationSource, UrlBasedCorsConfigurationSource, CorsFilter

- **Purpose:** Answer preflights and add `Access-Control-*` headers for allowed origins.
- **Methods:** `setAllowedOrigins`, `setAllowedMethods`, `setAllowedHeaders`, `setExposedHeaders`, `setAllowCredentials`, `setMaxAge`; `registerCorsConfiguration(pattern, config)`.
- **Relationships:** `http.cors(withDefaults())` finds the `CorsConfigurationSource` bean and adds a `CorsFilter` before authentication.
- **Usage:** `source.registerCorsConfiguration("/api/**", api)`

#### JwtConfig, JwtProperties, AccessTokenService, AccessToken (project)

- **Purpose:** Key, encoder, decoder and validators; settings; issuing tokens.
- **Methods:** `jwtSigningKey`, `jwtEncoder`, `jwtDecoder`, `accessTokenValidator`; `issue(Authentication)`, `rolesOf`.
- **Relationships:** `AuthController` calls `issue`; `AccessTokenVerifier` uses the decoder.
- **Usage:** `AccessToken token = tokens.issue(authentication)`

#### AccessTokenVerifier, InvalidAccessTokenException, JwtInspector (project)

- **Purpose:** Verify incoming tokens with a client-safe reason; decode tokens for teaching only.
- **Methods:** `verify(token)`, `isExpired`; `getReason()` (`EXPIRED`, `INVALID`), `Reason.description()`; `inspect(token)`.
- **Relationships:** The filter calls `verify`; the entry point reads the reason; `JwtDecodeController` calls `inspect`.
- **Usage:** `Jwt jwt = verifier.verify(token)`

#### JwtAuthenticationFilter, JwtAuthentication, JwtAuthenticationEntryPoint (project)

- **Purpose:** Read the Bearer token, authenticate the request, answer 401s.
- **Methods:** `doFilterInternal`, `isBearer`, `tokenOf`; `of(Jwt)`, `authoritiesOf`, `getToken`; `commence`.
- **Relationships:** Wired together in `SecurityConfig.apiSecurityFilterChain`.
- **Usage:** `.addFilterBefore(new JwtAuthenticationFilter(verifier, entryPoint), UsernamePasswordAuthenticationFilter.class)`

#### AuthController, AuthenticationConfig, CorsConfig (project)

- **Purpose:** The login API, its AuthenticationManager, and the CORS rules.
- **Methods:** `login`, `loginFailed`; `authenticationManager`; `corsConfigurationSource`.
- **Relationships:** `DaoAuthenticationProvider` with `JpaUserDetailsService`; `CorsProperties`.
- **Usage:** `authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(u, p))`
