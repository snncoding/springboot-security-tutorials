# 01.04 - PasswordEncoder

**Spring Security From Beginner To Architect** · Module 01 Basic Authentication · Step 4 of 15

Store hashes, not passwords. Why a password hash must be slow and salted, how BCrypt and DelegatingPasswordEncoder work, and how Spring Security upgrades old passwords while users log in.

| Material | Where |
|---|---|
| Full guide (PDF, English) | [pdf/tutorial-01-04-guide.pdf](pdf/tutorial-01-04-guide.pdf) |
| Full guide (PDF, Turkish) | [pdf/tutorial-01-04-guide-tr.pdf](pdf/tutorial-01-04-guide-tr.pdf) |
| Postman | [postman/collection.json](postman/collection.json), [postman/environment.json](postman/environment.json) |
| Extra docs | [docs/](docs/) |

Quick start (users `alice` / `alice-password`, `bob` / `bob-password`, `carol` / `carol-password` (disabled), `dave` / `dave-password` (legacy, upgraded at first login)):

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
- [Part 4 · Run and Test](#part-4--run-and-test)
  - [10. Swagger/OpenAPI Guide](#10-swaggeropenapi-guide)
  - [11. Database and H2 Guide](#11-database-and-h2-guide)
  - [12. Docker Guide](#12-docker-guide)
  - [13. Testing Guide](#13-testing-guide)
- [Part 5 · Produce](#part-5--produce)
  - [14. Common Mistakes](#14-common-mistakes)
  - [15. Production Considerations](#15-production-considerations)
  - [16. Interview Preparation](#16-interview-preparation)
- [Part 6 · Practice](#part-6--practice)
  - [17. Hands-On Exercises](#17-hands-on-exercises)
  - [18. Summary](#18-summary)
  - [19. Further Reading](#19-further-reading)
  - [20. Next Tutorial](#20-next-tutorial)
- [Appendix A: Annotation Reference](#appendix-a-annotation-reference)
- [Appendix B: Class Reference](#appendix-b-class-reference)

## Part 1 · Discover

Before any code: the problem, the people involved, and what the finished application does.

## 1. The Story

### The laptop on the train

The bookshop now has a real user store. Bob reads the sales report, Alice works in support, and Carol's account is switched off. Everything works, and the team is proud of it.

On Tuesday a developer leaves a laptop on the train. The laptop holds a copy of the code. Nobody worries at first: the code contains no customer data. Then somebody opens `UserConfig.java` and reads the line `.password("{noop}bob-password")`. Bob's password is in the code, in plain text. It is also in the Git history, in every jar the build has ever produced, and in every heap dump of the running application.

The same afternoon a second worry arrives. The bookshop is taking over a small partner shop. Its old system stores passwords in plain text too, and its users must keep logging in with the passwords they already have. Nobody knows these passwords, and nobody wants to.

The team needs two things: passwords that are useless to whoever reads them, and a way to move old passwords into the new format without asking anybody to reset theirs.

### Why the problem exists

A login only has to answer one question: "is this the right password?". To answer it, the application does not need to know the password. It needs something it can *check* a password against. That something is a **password hash**: the result of a one-way function. The application stores the hash; at login it hashes what the client sent and compares the two. Whoever reads the hash cannot turn it back into the password.

Until now the series stored passwords as `{noop}...`: "no operation", the password itself. Spring Security made this visible on purpose. The prefix `{noop}` was always a placeholder, waiting for this tutorial.

A hash on its own is not enough, though. Fast hash functions such as SHA-256 can be computed billions of times per second on a graphics card, so an attacker with a stolen list of hashes simply tries every likely password. Password hashes must therefore be **slow** on purpose, and **salted**, so that each one has to be attacked separately. BCrypt is such a function, and it is Spring Security's default.

> **An everyday analogy**
>
> A hotel does not keep a copy of your room key at reception. It keeps a lock that only your key opens. A thief who steals the lock learns nothing about the key. BCrypt is a lock that also takes a while to try each key, so even a thief with a whole box of keys gets nowhere.

### What happens if we ignore it

- **One leak exposes everybody.** A copied repository, a backup, a log file or a memory dump reveals every password at once.
- **Passwords are reused.** People use the same password for their email and their bank. A leak at the bookshop becomes a leak everywhere else.
- **Insiders see everything.** Every developer and administrator who can read the code or the database knows every password.
- **Fast hashes are not much better.** Unsalted MD5 or SHA-256 hashes are cracked with precomputed tables or a GPU in hours.
- **Migrations stall.** Without a way to upgrade, old formats stay in the store for years.

### Real-world examples

- **LinkedIn, 2012.** About 6.5 million unsalted SHA-1 hashes were published; most were cracked within days. Later it turned out that over 100 million accounts were affected.
- **Adobe, 2013.** Passwords were *encrypted* with one key instead of hashed. Identical passwords produced identical values, and the password hints next to them did the rest.
- **Company mergers.** Systems with MD5 or plain-text passwords are taken over regularly. The usual answer is the one in this tutorial: accept the old format, upgrade each user at the next login.

### Common use cases

- Storing the passwords of users and technical accounts.
- Checking a password at login, whatever format it was stored in.
- Moving from an old hash format to a new one without forcing a reset.
- Raising the cost of BCrypt as computers get faster.

### When NOT to use what we build here

> **This tutorial is still a teaching setup**
>
> The hashes now live in `UserConfig`. That is far better than plain text, but users still cannot change their password without a new build. Module 02 moves users and hashes into a database, where registration (02.09) and password reset (02.10) create hashes at runtime.

Password encoders are for *passwords*. They are the wrong tool for data you must read back later, such as an API key you send to another system or a credit card number. That data needs encryption with proper key management (module 30). Hashing is one-way by design.

> **Teaser**
>
> If BCrypt produces a different hash every time for the same password, as you will see in Chapter 3, how can the login ever compare them?

## 2. What We Are Building

### Learning objectives

After this tutorial you will be able to:

1. Explain the difference between hashing and encryption, and why passwords are hashed.
2. Explain why a password hash must be slow and salted, and read a BCrypt hash: version, cost, salt, hash.
3. Declare a `PasswordEncoder` bean and explain what `DelegatingPasswordEncoder` does with the `{id}` prefix.
4. Create hashes offline and store only hashes in the user store.
5. Explain how Spring Security upgrades an old password format at login through `UserDetailsPasswordService`.
6. Explain why an unknown user takes as long to reject as a wrong password.
7. Prove with tests that no password and no hash leaves the application.

### Actors

| User | Password | Stored as | Roles | Purpose |
| --- | --- | --- | --- | --- |
| `alice` | `alice-password` | `{bcrypt}$2a$10$...` | USER | the normal user |
| `bob` | `bob-password` | `{bcrypt}$2a$10$...` | USER, ADMIN | the administrator |
| `carol` | `carol-password` | `{bcrypt}$2a$10$...` | USER, disabled | a switched-off account, as in 01.03 |
| `dave` | `dave-password` | `{noop}dave-password` | USER | **new:** a user taken over from the partner shop, still in the old format |

| Other caller | Credentials | In the story |
| --- | --- | --- |
| Anonymous visitor | none | Anyone without a login. |
| mallory | `mallory` / anything | Somebody guessing user names. No such user exists. |
| Wrong password | `alice` / `wrong` | A typo, or somebody guessing. |

### Endpoints

| Method | Path | Who may call it | Returns |
| --- | --- | --- | --- |
| GET | `/api/public/whoami` | Everybody, even without a login | Who the application thinks you are |
| GET | `/api/hello` | Anybody who is logged in | A greeting |
| GET | `/api/user/profile` | Role `USER` | A profile message |
| GET | `/api/admin/report` | Role `ADMIN` | The sales report |
| GET | `/api/admin/users/{username}` | Role `ADMIN` | **Changed:** also the storage format of the password (`bcrypt`, `noop`), never the hash |

The endpoints and the access rules are those of 01.03. This tutorial changes only how passwords are stored and checked.

### Expected behaviour, in plain words

- Every user logs in with exactly the same password as before. Clients notice nothing.
- The code, the jar and the memory of the running application contain hashes only.
- Hashing the same password twice gives two different hashes, and both are accepted.
- dave logs in with his old password. After that first login his stored password is a BCrypt hash.
- A wrong password for dave changes nothing.
- Bob can see in which format each password is stored, but never the hash itself.
- An unknown user, a wrong password and a disabled account all take about the same time and give the same 401.

### Where this tutorial sits

|  | Tutorial | What it adds |
| --- | --- | --- |
| Previous | 01.03 InMemoryUserDetailsManager | Several users in code, account flags, the user store contract. |
| **This** | **01.04 PasswordEncoder** | **BCrypt hashes, DelegatingPasswordEncoder, password upgrade at login.** |
| Next | 01.05 HTTP Basic | HTTP Basic in depth: the header, the realm, the entry point, and why it needs HTTPS. |

### The reader's view

```mermaid
flowchart TB
    subgraph YOU ["What you do"]
        A["Log in with the same<br/>password as before"]
    end
    subgraph APP ["What the application does"]
        L["Load the stored password<br/>{bcrypt}$2a$10$... or {noop}..."]
        P["Read the prefix,<br/>pick the encoder"]
        M{"Does the password<br/>match?"}
        U{"Old format?"}
        S["Save a new<br/>BCrypt hash"]
    end
    subgraph SEE ["What you see"]
        R401["401<br/>log in first"]
        R200["200<br/>as before"]
    end
    A --> L --> P --> M
    M -- "no" --> R401
    M -- "yes" --> U
    U -- "yes: dave" --> S --> R200
    U -- "no" --> R200
```

*Figure 2.1 - Reader perspective. Nothing changes for the client; everything changes in storage.*

Read the diagram from the top. The prefix decides how the password is checked. Only a user whose password is still in an old format takes the extra path on the right, and only after a correct password.

### High-level architecture

```mermaid
flowchart TB
    Client["Client<br/>curl, Postman, browser"] -->|HTTP| FCP["FilterChainProxy"]
    FCP --> AUTHN["Authentication filters<br/>Basic, form login"]
    AUTHN --> DAO["DaoAuthenticationProvider"]
    DAO -. "loadUserByUsername" .-> IM["InMemoryUserDetailsManager<br/>hashes only"]
    DAO -. "matches, upgradeEncoding, encode" .-> PE["PasswordEncoder bean<br/>DelegatingPasswordEncoder"]
    DAO -. "updatePassword" .-> IM
    PC["PasswordConfig<br/>@Bean"] -. "creates" .-> PE
    UC["UserConfig<br/>@Bean"] -. "creates" .-> IM
    AUTHN --> AUTHZ["AuthorizationFilter<br/>rules of SecurityConfig"]
    AUTHZ --> AUC["AdminUserController<br/>shows the format"]
```

*Figure 2.2 - Architecture. The new piece is the PasswordEncoder bean, used by DaoAuthenticationProvider for every login.*

The access rules and the filters do not change. The login asks the same user store as in 01.03; the difference is the encoder that compares the passwords and, for dave, the write back into the store.

## 3. See the Final Result First

This is what the finished application does. You will run the same commands in Chapter 5; for now, read the answers.

### What succeeds

```bash
# Alice logs in exactly as before: the stored value is a BCrypt hash now
curl -u alice:alice-password http://localhost:8080/api/public/whoami
{"name":"alice","authenticated":true,
 "authorities":["FACTOR_PASSWORD","ROLE_USER"],"type":"UsernamePasswordAuthenticationToken"}

# Bob looks at dave before dave's first login: the old format
curl -u bob:bob-password http://localhost:8080/api/admin/users/dave
{"username":"dave","authorities":["ROLE_USER"],"passwordFormat":"noop","enabled":true, ...}

# dave logs in with his old password
curl -i -u dave:dave-password http://localhost:8080/api/hello
HTTP/1.1 200
{"message":"Hello, you are authenticated!"}

# ... and his password has been upgraded
curl -u bob:bob-password http://localhost:8080/api/admin/users/dave
{"username":"dave","authorities":["ROLE_USER"],"passwordFormat":"bcrypt","enabled":true, ...}
```

### What is rejected

```bash
# Wrong password: the BCrypt comparison fails
curl -i -u alice:wrong http://localhost:8080/api/public/whoami
HTTP/1.1 401
WWW-Authenticate: Basic realm="Realm", charset="UTF-8"

# Disabled carol and unknown mallory: the same 401
curl -i -u carol:carol-password http://localhost:8080/api/hello
HTTP/1.1 401
curl -i -u mallory:secret http://localhost:8080/api/hello
HTTP/1.1 401
```

### The same password, a new hash every time

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=encode-password -Dspring-boot.run.arguments=bob-password
bob-password -> {bcrypt}$2a$10$GuGyUSzhXMqsu4pJUCpmMOnsezmZ136QhzXMhc9YCad3F4D1nXsKK

./mvnw spring-boot:run -Dspring-boot.run.profiles=encode-password -Dspring-boot.run.arguments=bob-password
bob-password -> {bcrypt}$2a$10$NUxcyFOiWfVnwZflaNIoX.wCLFyw7qj1XeONs27F8HbC61VT7FKgG
```

Two runs, two different hashes, and both match `bob-password`. The second one is the hash stored in `UserConfig`. The difference is the random *salt*; Chapter 7 shows where it hides.

### What the log says

```text
AUTHENTICATION success: user=alice authorities=[ROLE_USER, FactorGrantedAuthority [authority=FACTOR_PASSWORD, ...]]
AUTHENTICATION success: user=dave authorities=[ROLE_USER, FactorGrantedAuthority [authority=FACTOR_PASSWORD, ...]]
AUTHENTICATION failure: user=dave reason=BadCredentialsException
AUTHENTICATION failure: user=carol reason=DisabledException
AUTHENTICATION failure: user=mallory reason=BadCredentialsException
```

The log looks exactly like 01.03. Look at the timestamps of the real log instead: every line, success or failure, is roughly 90 milliseconds after the previous request started. That is the price of BCrypt, paid on purpose, even for mallory who does not exist.

### The whole picture

| Endpoint | Rule | Anonymous | alice | bob | carol | dave | Wrong password |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `GET /api/public/whoami` | `permitAll()` | 200 | 200 | 200 | 401 | 200 | 401 |
| `GET /api/hello` | `authenticated()` | 401 | 200 | 200 | 401 | 200 | 401 |
| `GET /api/user/profile` | `hasRole("USER")` | 401 | 200 | 200 | 401 | 200 | 401 |
| `GET /api/admin/report` | `hasRole("ADMIN")` | 401 | 403 | 200 | 401 | 403 | 401 |
| `GET /api/admin/users/{name}` | `hasRole("ADMIN")` | 401 | 403 | **200 + format** | 401 | 403 | 401 |

Compare with 01.03: every status code is the same. That is the point. Hashing is invisible from outside; the only new column, *dave*, behaves like Alice. The one visible difference is the `passwordFormat` field that Bob can read.

> **Checkpoint #1**
>
> **Question.** No status code in the matrix changed compared to 01.03. So what exactly did this tutorial protect against?
>
> **Answer.** Against anybody who reads the stored passwords: a copied repository, a jar, a backup or a memory dump. Before, they found `bob-password`; now they find a slow, salted BCrypt hash that cannot be turned back into the password. Password storage protects the data at rest, not the HTTP conversation; that is why nothing in the matrix moves.

## Part 2 · Build

Build the application in ten small steps, see progress after each one, and check every row of the behaviour matrix.

## 4. Project Setup

The project starts from the end state of 01.03 and adds no dependency. Every encoder used here lives in `spring-security-crypto`, which the security starter already brings.

### Technology stack

| Technology | Version | Role in this tutorial |
| --- | --- | --- |
| Java | 21 | Language. |
| Spring Boot | 4.2 | Application, profiles (for the hash tool), auto-configuration. |
| Spring Security | 7.2 (managed by Boot) | `PasswordEncoder`, `BCryptPasswordEncoder`, `DelegatingPasswordEncoder`, `DaoAuthenticationProvider`. |
| springdoc-openapi | 3.2.1 | Swagger UI. |
| Maven wrapper | 3.9 | Build. |

### Dependencies

| Dependency | What it adds | Why we need it |
| --- | --- | --- |
| `spring-boot-starter-webmvc` | Spring MVC, Tomcat, Jackson | The REST endpoints. |
| `spring-boot-starter-security` | Spring Security, including `spring-security-crypto` | Login, rules, and every password encoder of this tutorial. |
| `springdoc-openapi-starter-webmvc-ui` | Swagger UI | Trying the API with four users (Chapter 10). |
| `spring-boot-starter-webmvc-test` | JUnit 5, AssertJ, MockMvc | Unit and integration tests (Chapter 13). |

> **Argon2 and SCrypt need one more library**
>
> `DelegatingPasswordEncoder` knows the ids `argon2` and `scrypt`, but these encoders need Bouncy Castle (`org.bouncycastle:bcprov-jdk18on`) on the class path. BCrypt needs nothing extra, which is one reason it is the default. Exercise 6 adds Argon2.

### Configuration

```properties
spring.application.name=tutorial-01-04-password-encoder
# USERS: defined in code, in config/UserConfig.java, with BCrypt hashes.
# No password, hashed or not, belongs in this file.
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.api-docs.path=/v3/api-docs
logging.level.com.snncoding.security.passwordencoder.events=INFO
```

### Folder structure

```text
tutorial-01-04-PasswordEncoder/
├── README.md                       this guide in Markdown (same chapters)
├── pom.xml                         same dependencies as 01.03
├── mvnw, mvnw.cmd, .mvn/           Maven wrapper
├── Dockerfile                      runtime image for the packaged jar
├── docker-compose.yml              runs the image on port 8080
├── postman/
│   ├── collection.json             12 requests, including dave's upgrade
│   └── environment.json            baseUrl and the four users
├── docs/
│   ├── architecture.md             encoders, components, users
│   ├── request-flow.md             sequence diagrams: bob, dave's upgrade, failures
│   ├── annotations.md              annotations used in the project
│   └── interview-questions.md      questions with answers
├── database/schema/README.md       no database in this step
├── pdf/
│   ├── tutorial-01-04-guide.pdf    this guide
│   └── tutorial-01-04-guide-tr.pdf this guide in Turkish
└── src/
    ├── main/java/com/snncoding/security/passwordencoder/
    │   ├── PasswordEncoderApplication.java
    │   ├── config/
    │   │   ├── PasswordConfig.java          NEW: the PasswordEncoder bean
    │   │   ├── UserConfig.java              CHANGED: BCrypt hashes, user dave
    │   │   ├── SecurityConfig.java          same rules as 01.03
    │   │   └── OpenApiConfig.java           lists the four users
    │   ├── tools/
    │   │   └── EncodePasswordRunner.java    NEW: prints hashes (profile encode-password)
    │   ├── events/                          SecurityEventsConfig, SecurityEventLogger
    │   └── web/
    │       ├── AccessController.java        four endpoints, unchanged
    │       ├── AdminUserController.java     CHANGED: shows the password format
    │       └── dto/                         CallerResponse, MessageResponse,
    │                                        UserSummaryResponse (+ passwordFormat)
    └── test/java/com/snncoding/security/passwordencoder/
        ├── BasicAuth.java                   + dave()
        ├── StoredUsersTests.java            NEW: hashes in the store
        ├── SpringBootBacksOffTests.java
        ├── passwords/
        │   ├── PasswordEncoderTests.java    NEW: unit tests of the encoders
        │   └── PasswordUpgradeTests.java    NEW: dave's upgrade
        └── web/                             AccessMatrixTests, SecurityEventsTests,
                                             RealServerStatusCodeTests
```

## 5. Step-by-Step Implementation

We build the project in ten small steps. Steps 1 and 2 start the project and look at a hash, steps 3 to 5 replace every plain-text password, steps 6 to 8 watch logins and the upgrade from outside, and steps 9 and 10 add documentation and tests.

### Step 1 · Create the project

- **Goal:** A Spring Boot 4.2 project with web, security and Swagger: the end state of 01.03 under a new name.
- **Why it matters:** This tutorial changes only how passwords are stored, so it starts from the working user store of 01.03.
- **Files created:** `pom.xml`, Maven wrapper, `PasswordEncoderApplication.java`, and copies of `SecurityConfig`, `UserConfig`, `OpenApiConfig`, the `events` package and the `web` package.
- **Files changed:** none

#### Code

Generate the project at [start.spring.io](https://start.spring.io): Maven, Java 21, Spring Boot 4.2.0, group `com.snncoding.security`, artifact `tutorial-01-04-password-encoder`, package `com.snncoding.security.passwordencoder`, dependencies *Spring Web* and *Spring Security*, then add springdoc. Copy the classes of 01.03 into the new package.

```xml
<artifactId>tutorial-01-04-password-encoder</artifactId>
<description>Tutorial 01.04 - Hashed passwords with PasswordEncoder, BCrypt and DelegatingPasswordEncoder</description>
```

#### Explanation

The password encoders live in `spring-security-crypto`, a small module without any Spring web dependency. The security starter already brings it, so no dependency changes.

#### Expected result

The application starts and behaves exactly like 01.03: alice, bob and carol, passwords in `{noop}`.

#### Verification

```bash
./mvnw spring-boot:run
curl -i -u bob:bob-password http://localhost:8080/api/admin/report   # 200, as in 01.03
```

#### Common mistakes

- Adding `spring-security-crypto` as an extra dependency. It is already there; a second version only invites conflicts.
- Keeping the old package name `inmemory` in some classes; component scanning then misses them.

### Step 2 · Look at a hash

- **Goal:** See with your own eyes what a BCrypt hash is before storing one.
- **Why it matters:** Every later step stores, compares or upgrades these strings; reading one removes the magic.
- **Files created:** none
- **Files changed:** none

#### Code

Spring Boot's test dependencies are on the class path, so `jshell` is the fastest playground. In the project folder:

```bash
./mvnw -q dependency:build-classpath -Dmdep.outputFile=cp.txt
jshell --class-path "$(cat cp.txt)"

jshell> var bcrypt = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder()
jshell> bcrypt.encode("bob-password")
$2 ==> "$2a$10$NUxcyFOiWfVnwZflaNIoX.wCLFyw7qj1XeONs27F8HbC61VT7FKgG"
jshell> bcrypt.encode("bob-password")
$3 ==> "$2a$10$GuGyUSzhXMqsu4pJUCpmMOnsezmZ136QhzXMhc9YCad3F4D1nXsKK"
jshell> bcrypt.matches("bob-password", $2)
$4 ==> true
jshell> bcrypt.matches("bob-password", $3)
$5 ==> true
```

#### Explanation

A BCrypt hash has four parts. They are all you need to check a password later:

| Part | Example | Meaning |
| --- | --- | --- |
| Version | `$2a$` | The BCrypt variant. |
| Cost | `10$` | 210 = 1024 rounds of the key setup. Each +1 doubles the work. |
| Salt | `NUxcyFOiWfVnwZflaNIoX.` | 22 characters of random data, new for every call of `encode`. |
| Hash | `wCLFyw7qj1XeONs27F8HbC61VT7FKgG` | 31 characters: the result for this password, salt and cost. |

`matches` reads the cost and the salt *from the stored hash*, hashes the presented password with them, and compares the results. That is how two different hashes can both match the same password.

#### Expected result

Two different 60-character strings, both starting with `$2a$10$`, both matching `bob-password`.

#### Verification

`bcrypt.matches("BOB-PASSWORD", $2)` returns `false`: passwords are still compared exactly.

#### Common mistakes

- Comparing hashes with `equals`: `bcrypt.encode(raw).equals(stored)` is always false because of the salt. Always use `matches`.
- Thinking the salt must be stored separately. It is part of the hash string.

> **Checkpoint #2**
>
> **Question.** An attacker steals the hash of bob and the hash of a second user who also chose `bob-password`. Can the attacker see that the two users share a password?
>
> **Answer.** No. Each hash has its own random salt, so equal passwords produce different hashes. The attacker has to attack each hash separately, at the full cost of BCrypt each time. Without a salt, equal passwords would give equal hashes, and one cracked password would reveal every user who chose it.

### Step 3 · Declare the PasswordEncoder bean

- **Goal:** Make the one password encoder of the application visible and injectable.
- **Why it matters:** The login, the hash tool and the tests must all use the same encoder; a bean makes that explicit.
- **Files created:** `config/PasswordConfig.java`
- **Files changed:** none

#### Code

```java
@Configuration
public class PasswordConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
```

#### Explanation

1. `PasswordEncoderFactories.createDelegatingPasswordEncoder()` returns a `DelegatingPasswordEncoder`. It holds a map of encoders by id: `bcrypt`, `noop`, `pbkdf2`, `scrypt`, `argon2`, `sha256`, `MD5` and a few more.
2. To **check** a password it reads the prefix of the stored value, for example `{bcrypt}`, and lets that encoder compare.
3. To **encode** a new password it always uses the default id, `bcrypt`, and writes the prefix in front of the result.
4. Spring Security finds the bean on its own: `InitializeUserDetailsBeanManagerConfigurer` hands it to the `DaoAuthenticationProvider`. Without the bean, the provider would create exactly the same encoder itself. The bean adds no behaviour; it makes the decision visible.

> **Why not just new BCryptPasswordEncoder()?**
>
> A plain `BCryptPasswordEncoder` bean would work for BCrypt hashes, but it does not understand prefixes. Every `{noop}` password, including dave's, would fail, and so would any future migration. The delegating encoder is what makes several formats and upgrades possible.

#### Expected result

The application starts as before; all logins still work, because every stored password still has a prefix the encoder knows.

#### Verification

`StoredUsersTests.theApplicationHasExactlyOnePasswordEncoderAndItDelegates` checks that there is exactly one `PasswordEncoder` bean and that it is a `DelegatingPasswordEncoder`.

#### Common mistakes

- Declaring `NoOpPasswordEncoder.getInstance()` "for development". It is deprecated for a reason and tends to reach production.
- Declaring two `PasswordEncoder` beans. Spring Security then cannot decide which one to use and falls back to its own default, ignoring both.

### Step 4 · Create hashes offline

- **Goal:** A small tool that prints `{bcrypt}` hashes for given passwords and stops.
- **Why it matters:** A hash must be created where the password is known, once, so that the plain text never has to be written into code or configuration.
- **Files created:** `tools/EncodePasswordRunner.java`
- **Files changed:** none

#### Code

```java
@Component
@Profile("encode-password")
public class EncodePasswordRunner implements ApplicationRunner {

    private final PasswordEncoder passwordEncoder;
    private final ConfigurableApplicationContext context;

    public EncodePasswordRunner(PasswordEncoder passwordEncoder, ConfigurableApplicationContext context) {
        this.passwordEncoder = passwordEncoder;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (String raw : args.getNonOptionArgs()) {
            System.out.println(raw + " -> " + passwordEncoder.encode(raw));
        }
        SpringApplication.exit(context, () -> 0);
    }
}
```

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=encode-password \
    -Dspring-boot.run.arguments="alice-password bob-password carol-password"

alice-password -> {bcrypt}$2a$10$vtDKC83ojOJ69XnGyPixOOXS22cMCb6GtHUg5E7cfoH6oZ.pZ7.j.
bob-password -> {bcrypt}$2a$10$NUxcyFOiWfVnwZflaNIoX.wCLFyw7qj1XeONs27F8HbC61VT7FKgG
carol-password -> {bcrypt}$2a$10$sjizFoOP8z2cfkE.SrM0XeGl5k1Fo3zkajRyjOF9zrS9IdeCeNS.G
```

#### Explanation

1. `@Profile("encode-password")` creates the bean only when that profile is active. A normal start never runs the tool.
2. The runner injects the same `PasswordEncoder` bean as the login, so the output has exactly the format the login expects, prefix included.
3. `SpringApplication.exit` stops the application after printing: it is a tool, not a server.

> **Where hashes come from in real systems**
>
> In a real application the hash is created when the user chooses the password: at registration (02.09) or password reset (02.10), by calling `passwordEncoder.encode(...)` and storing the result. The offline tool covers the cases without a user interface: technical accounts, seed data and this tutorial.

#### Expected result

One line per password, each starting with `{bcrypt}$2a$10$`, then the application stops. Your hashes differ from the ones above: new salt, every run.

#### Verification

Run the command twice with the same password and compare the output: two different hashes.

#### Common mistakes

- Pasting the output into an online "BCrypt generator" to check it. Never type a real password into somebody else's website.
- Leaving the command with real passwords in the shell history. Clear it, or let the tool read from standard input in real use.

### Step 5 · Store hashes instead of passwords

- **Goal:** alice, bob and carol stored as BCrypt hashes; dave added with a legacy `{noop}` password.
- **Why it matters:** After this step the code, the jar and the memory of the application no longer contain the three passwords.
- **Files created:** none
- **Files changed:** `config/UserConfig.java`

#### Code

```text
static final String ALICE_HASH = "{bcrypt}$2a$10$vtDKC83ojOJ69XnGyPixOOXS22cMCb6GtHUg5E7cfoH6oZ.pZ7.j.";
static final String BOB_HASH   = "{bcrypt}$2a$10$NUxcyFOiWfVnwZflaNIoX.wCLFyw7qj1XeONs27F8HbC61VT7FKgG";
static final String CAROL_HASH = "{bcrypt}$2a$10$sjizFoOP8z2cfkE.SrM0XeGl5k1Fo3zkajRyjOF9zrS9IdeCeNS.G";

@Bean
InMemoryUserDetailsManager userDetailsService() {
    UserDetails alice = User.withUsername("alice").password(ALICE_HASH).roles("USER").build();
    UserDetails bob   = User.withUsername("bob").password(BOB_HASH).roles("USER", "ADMIN").build();
    UserDetails carol = User.withUsername("carol").password(CAROL_HASH).roles("USER")
            .disabled(true).build();

    // A legacy account: plain text, marked {noop}. Upgraded to {bcrypt} on the first good login.
    UserDetails dave  = User.withUsername("dave").password("{noop}dave-password").roles("USER").build();

    return new InMemoryUserDetailsManager(alice, bob, carol, dave);
}
```

#### Explanation

1. Only the stored value changes. Roles, flags and the user store are exactly those of 01.03.
2. The prefix `{bcrypt}` belongs to the stored value. It tells the delegating encoder which algorithm to use; BCrypt itself only sees the part after it.
3. dave stands for the users taken over from the partner shop. His `{noop}` entry is the only plain text left, and step 7 removes it at his first login.

#### Expected result

All four users log in with the same passwords as before.

#### Verification

```text
grep -n "password\"" src/main/java/com/snncoding/security/passwordencoder/config/UserConfig.java
# only dave-password is found
curl -i -u bob:bob-password http://localhost:8080/api/admin/report     # 200
```

#### Common mistakes

- Storing the hash without the prefix: "each password must have a password encoding prefix" and every login of that user fails.
- Writing `{BCRYPT}` or `{bcrypt }`. The id is matched exactly.
- Using `User.withDefaultPasswordEncoder()` to hash at startup. The plain text then stays in the code (Chapter 14, mistake 2).

### Step 6 · Log in and compare

- **Goal:** Watch logins with hashed passwords succeed and fail, and see what they cost.
- **Why it matters:** Users must notice nothing, and failures must stay indistinguishable from each other.
- **Files created:** none
- **Files changed:** none

#### Code

```bash
curl -s -o /dev/null -w "%{http_code} %{time_total}s\n" -u alice:alice-password http://localhost:8080/api/hello
200 0.094s
curl -s -o /dev/null -w "%{http_code} %{time_total}s\n" -u alice:wrong http://localhost:8080/api/hello
401 0.091s
curl -s -o /dev/null -w "%{http_code} %{time_total}s\n" -u mallory:secret http://localhost:8080/api/hello
401 0.089s
curl -s -o /dev/null -w "%{http_code} %{time_total}s\n" -u carol:carol-password http://localhost:8080/api/hello
401 0.005s
```

#### Explanation

1. Every request that reaches the password check pays the BCrypt cost: about 90 ms at cost 10 on a laptop. For a login that is unnoticeable; for an attacker who wants to try a billion passwords it is about three years of computing time per hash.
2. mallory does not exist, yet the request takes as long as a wrong password. `DaoAuthenticationProvider` compares the presented password against a dummy BCrypt hash when the user is not found, so the response time does not reveal which user names exist (Chapter 9).
3. carol is fast: the disabled flag is checked *before* the password, so no BCrypt work is done. Her status code is still the same 401.

#### Expected result

200 for the right password, 401 for everything else. Times around the BCrypt cost for every request that compares a password.

#### Verification

Run the commands a few times; the first request after startup is slower because of class loading. Compare with the log of Chapter 3.

#### Common mistakes

- "Optimising" the login by returning early for unknown users. That re-opens user name enumeration through timing.
- Raising the BCrypt cost without measuring. Cost 14 takes over a second per login on the same laptop (Chapter 15).

### Step 7 · Upgrade a legacy password at login

- **Goal:** See dave's `{noop}` password replaced by a BCrypt hash after his first successful login.
- **Why it matters:** Old formats can be removed without knowing the passwords and without asking users to reset them.
- **Files created:** none
- **Files changed:** none: the upgrade is built into Spring Security

#### Code

```bash
# wrong password first: nothing changes
curl -i -u dave:wrong http://localhost:8080/api/hello                 # 401
curl -u bob:bob-password http://localhost:8080/api/admin/users/dave
{"username":"dave", ... ,"passwordFormat":"noop", ...}

# the right password: 200, and the stored value is upgraded
curl -i -u dave:dave-password http://localhost:8080/api/hello         # 200
curl -u bob:bob-password http://localhost:8080/api/admin/users/dave
{"username":"dave", ... ,"passwordFormat":"bcrypt", ...}

# dave keeps logging in with the same password
curl -i -u dave:dave-password http://localhost:8080/api/hello         # 200
```

#### Explanation

1. After a successful password check, `DaoAuthenticationProvider` asks the encoder `upgradeEncoding(storedPassword)`. For `{noop}...` the delegating encoder answers `true`: the id is not the default `bcrypt`.
2. The provider then encodes the password *the client just sent* with the current default and calls `updatePassword(user, newHash)` on the `UserDetailsPasswordService`.
3. `InMemoryUserDetailsManager` implements `UserDetailsPasswordService`, and Spring Security found it automatically. No line of our code takes part.
4. Only a correct password can trigger the upgrade, because the plain text is needed to compute the new hash. That is why the wrong password changed nothing.

> **In memory only**
>
> The upgraded hash lives in the in-memory store. After a restart dave is `{noop}` again, because `UserConfig` rebuilds the store. With a database (`JdbcUserDetailsManager`, 02.07) the upgrade is written to the table and survives.

#### Expected result

The format of dave's password changes from `noop` to `bcrypt` after the first 200, and never because of a 401.

#### Verification

`PasswordUpgradeTests` checks all three facts with a fresh application context per test.

#### Common mistakes

- Writing a custom "migration job" that tries to hash old passwords. Without the plain text it cannot; only the login has it.
- Expecting `{bcrypt}` hashes with an old cost to be upgraded automatically. `BCryptPasswordEncoder` reports `upgradeEncoding` only when the stored cost is *lower* than its own; the default encoder uses cost 10, so cost-10 hashes stay.

> **Checkpoint #3**
>
> **Question.** Why can't Spring Security upgrade dave's password when the application starts, instead of waiting for his login?
>
> **Answer.** For a `{noop}` password it technically could, but in general it cannot: an old MD5 or SHA hash cannot be turned back into the password, and BCrypt needs the password as input. The only moment the application holds the plain text is during a successful login. Waiting for the login works for every old format, which is why Spring Security does it there.

### Step 8 · Show the storage format, never the hash

- **Goal:** Let Bob see in which format each password is stored, without revealing the hash.
- **Why it matters:** Administrators need to track a migration ("how many users are still on `noop`?"); a hash in an API response would hand attackers a target.
- **Files created:** none
- **Files changed:** `web/AdminUserController.java`, `web/dto/UserSummaryResponse.java`

#### Code

```java
public record UserSummaryResponse(String username, List<String> authorities, String passwordFormat,
                                  boolean enabled, boolean accountNonLocked, boolean accountNonExpired,
                                  boolean credentialsNonExpired) {
}

static String passwordFormat(String storedPassword) {
    if (storedPassword == null || !storedPassword.startsWith("{") || storedPassword.indexOf('}') < 0) {
        return "unknown";
    }
    return storedPassword.substring(1, storedPassword.indexOf('}'));
}
```

#### Explanation

1. The controller reads the stored password once, extracts the text between `{` and `}`, and puts only that into the response.
2. The record has no field for the password, so it cannot leak by accident, exactly as in 01.03.

#### Expected result

```bash
curl -u bob:bob-password http://localhost:8080/api/admin/users/alice
{"username":"alice","authorities":["ROLE_USER"],"passwordFormat":"bcrypt","enabled":true,
 "accountNonLocked":true,"accountNonExpired":true,"credentialsNonExpired":true}
```

#### Verification

`AccessMatrixTests.theHashIsNeverPartOfTheResponse` checks that the body contains no `$2a$`.

#### Common mistakes

- "Just for admins" returning the hash. Admin endpoints are attacked first; a hash is offline-crackable material.

### Step 9 · Document the API with Swagger

- **Goal:** Swagger UI lists the four users and explains the new field.
- **Why it matters:** Testers need to know dave's role in the story to try the upgrade.
- **Files created:** none
- **Files changed:** `config/OpenApiConfig.java`; the `@Operation` description on `AdminUserController`

#### Code

```java
@OpenAPIDefinition(
        info = @Info(
                title = "Tutorial 01.04 - PasswordEncoder",
                version = "1.0",
                description = "Users: alice / alice-password (USER), bob / bob-password (USER, ADMIN), "
                        + "carol / carol-password (disabled), dave / dave-password (legacy {noop}, upgraded to "
                        + "BCrypt on the first login). Only BCrypt hashes are stored."),
        security = @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH))
```

#### Expected result

The description at the top of Swagger UI names the four users. Chapter 10 walks through the upgrade in the browser.

#### Verification

Open `http://localhost:8080/swagger-ui.html` and read the header.

#### Common mistakes

- Putting real passwords into an API description. These are tutorial accounts; real credentials never belong in documentation.

### Step 10 · Prove it with tests

- **Goal:** Unit tests for the encoders, integration tests for the store, the upgrade and the behaviour matrix.
- **Why it matters:** Password storage fails silently: a plain-text password works exactly like a hash. Only tests notice.
- **Files created:** `StoredUsersTests.java`, `passwords/PasswordEncoderTests.java`, `passwords/PasswordUpgradeTests.java`
- **Files changed:** `BasicAuth.java` (+ `dave()`), `web/AccessMatrixTests.java` (format and hash checks)

#### Code

```java
@Test
void bcryptProducesADifferentHashEveryTime() {
    String first = bcrypt.encode("bob-password");
    String second = bcrypt.encode("bob-password");

    assertThat(first).isNotEqualTo(second);
    assertThat(bcrypt.matches("bob-password", first)).isTrue();
    assertThat(bcrypt.matches("bob-password", second)).isTrue();
}
```

```bash
./mvnw test
[INFO] Tests run: 42, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

#### Expected result

42 tests in seven classes, all green. Chapter 13 maps every row of the behaviour matrix to a test.

#### Verification

Change `BOB_HASH` back to `"{noop}bob-password"` and run the tests: `StoredUsersTests` fails, although every login still works. Undo the change.

#### Common mistakes

- Testing only that logins work. A plain-text password passes that test too.
- Letting the upgrade test share a context with other tests: the first login of dave changes the store for every later test. `@DirtiesContext` gives each upgrade test a fresh store.

> **Checkpoint #4**
>
> **Question.** After step 10, which part of the application still knows a plain-text password, and when does that change?
>
> **Answer.** Only dave's legacy entry in `UserConfig`, `{noop}dave-password`, until his first login in a running application replaces the in-memory value with a hash. The source code keeps it, which is why legacy users belong in a database migration and not in code; module 02 shows that. Apart from that, the passwords exist only briefly in memory during a login, as the request's credentials.

## 6. Verify the Behaviour

01.04 is an *authentication* topic: the matrix has a row for each way a stored password can be checked (BCrypt, legacy format, unknown user, disabled account), the upgrade, and the access rows that must not change at all. Each row is an automated test (Chapter 13).

### Behaviour matrix

| # | Scenario | Request | Expected | Evidence |
| --- | --- | --- | --- | --- |
| 1 | Anonymous, public page | `GET /api/public/whoami` | 200 | `anonymousUser` |
| 2 | Alice, BCrypt hash, right password | `-u alice:alice-password` `/api/public/whoami` | 200 | `ROLE_USER`, `FACTOR_PASSWORD` |
| 3 | Alice, wrong password | `-u alice:wrong` | 401 | Log: `BadCredentialsException` |
| 4 | Password in capitals | `-u alice:ALICE-PASSWORD` | 401 | Hashes are compared exactly |
| 5 | Bob, admin page | `-u bob:bob-password` `/api/admin/report` | 200 | Same as 01.03 |
| 6 | Alice, admin page | `-u alice:alice-password` `/api/admin/report` | 403 | Same as 01.03 |
| 7 | Disabled carol, right password | `-u carol:carol-password` | 401 | Log: `DisabledException`, no BCrypt work |
| 8 | Unknown user | `-u mallory:secret` | 401 | Same time as a wrong password |
| 9 | dave before his first login | Bob: `/api/admin/users/dave` | 200 | `"passwordFormat":"noop"` |
| 10 | dave, wrong password | `-u dave:wrong` | 401 | Stored value unchanged |
| 11 | dave, right password | `-u dave:dave-password` `/api/hello` | 200 | Stored value becomes `{bcrypt}$2a$10$...` |
| 12 | dave after the upgrade | Bob: `/api/admin/users/dave`, then dave logs in again | 200, 200 | `"passwordFormat":"bcrypt"`, same password works |
| 13 | Bob logs in again | `-u bob:bob-password` | 200 | A BCrypt hash is not upgraded again |
| 14 | Bob reads a user | `/api/admin/users/alice` | 200 | `"passwordFormat":"bcrypt"`, no `$2a$` in the body |
| 15 | Alice reads the store | `-u alice:alice-password` `/api/admin/users/bob` | 403 | Same rule as 01.03 |

### Why did this happen?

#### Rows 1 to 4: hashed passwords work like plain ones, from outside

The client sends the same header as before. Inside, `DelegatingPasswordEncoder` reads `{bcrypt}`, takes the salt and cost from the stored hash, hashes the presented password and compares. The result is the same yes or no as in 01.03. Capital letters are a different password and give a different hash.

#### Rows 5 and 6: authorization did not move

Password storage is part of authentication. Once the login has succeeded, the `Authentication` carries the same authorities as before, and the unchanged rules decide. Bob still gets 200, Alice still 403.

#### Rows 7 and 8: failures look alike, also in time

carol is refused by a flag before any password work. mallory is refused after a dummy BCrypt comparison. Both get the same 401 and the same `WWW-Authenticate` header; mallory even takes as long as a real wrong password.

#### Rows 9 to 12: the upgrade

dave's `{noop}` password matches, the encoder reports that the format is outdated, and the provider replaces it with a fresh BCrypt hash of the password dave just sent. A wrong password never reaches that point. The new hash matches the same password, so dave notices nothing.

#### Rows 13 to 15: what does not change

A hash in the current format is left alone. The admin endpoint shows the format and nothing else, and it is still protected by the rule `hasRole("ADMIN")`.

Chapter 9 shows the internal path behind rows 7, 8 and 11.

### Request flow

```mermaid
flowchart TB
    R["Basic user:password"] --> L["loadUserByUsername"]
    L -- "not found" --> DUMMY["compare with a dummy hash<br/>401 BadCredentials"]
    L -- "found" --> F{"flags ok?"}
    F -- "no" --> FX["401 DisabledException ..."]
    F -- "yes" --> P{"encoder.matches<br/>by prefix"}
    P -- "no" --> BC["401 BadCredentials"]
    P -- "yes" --> U{"upgradeEncoding?"}
    U -- "yes: {noop}" --> S["encode + updatePassword"]
    U -- "no: {bcrypt}" --> OK["authenticated"]
    S --> OK
    OK --> RULE{"access rule"}
    RULE -- "allowed" --> R200["200"]
    RULE -- "denied" --> R403["403"]
```

*Figure 6.1 - Request flow. The password encoder is used up to three times in one login: matches, upgradeEncoding and, for dave, encode.*

Rows 3, 4, 8 and 10 end in the 401 boxes on the left, row 7 in the flags box, rows 2, 5, 11 and 13 in the 200, row 6 in the 403.

> **Checkpoint #5**
>
> **Question.** You restart the application after dave's upgrade and call `/api/admin/users/dave` as Bob. Which format do you see, and why?
>
> **Answer.** `noop` again. The upgrade changed only the in-memory copy in `InMemoryUserDetailsManager`. On restart, `UserConfig` builds the store from code, where dave is still `{noop}dave-password`. A persistent store (02.07) writes the upgrade to the database, and it survives.

## Part 3 · Understand

You have seen the behaviour. Now name the concepts, read the code as architecture, and look inside Spring Security to see where the hash is checked and replaced.

## 7. Core Concepts

Every concept below points back to a row of the behaviour matrix in Chapter 6.

**Reused from 01.02 and 01.03:** authentication and authorization, 401 versus 403, `UserDetailsService`, `UserDetails`, the `User` builder, the account flags, `InMemoryUserDetailsManager`, `DaoAuthenticationProvider`, user name enumeration. See 01.03, Chapter 7.

**Met here, taught later:** users in a database (02.07), password change and reset (02.09, 02.10), password policies (12.02), compromised password checks (12.04) and account lockout (12.06), `AuthenticationProvider` in depth (01.08).

#### Hashing versus encryption

- **You see:** The string `{bcrypt}$2a$10$NUxc...` in `UserConfig`. Nothing in the application can turn it back into `bob-password`.
- **Spring stores:** The output of a one-way function. There is no key and no `decode` method.
- **Why it matters:** An encrypted password can be decrypted by anyone who steals the key together with the data. A hash can only be attacked by guessing passwords one by one.
- **Mistakes:** Storing passwords with AES "so that support can read them". If someone can read a password, an attacker who gets in can read it too.

|  | Encryption | Hashing |
| --- | --- | --- |
| Direction | two-way: encrypt and decrypt | one-way: hash only |
| Needs a key | yes, and it must be protected | no; the salt is stored next to the hash |
| Check a password | decrypt and compare | hash the attempt again and compare |
| Typical use | data you must read later: tokens, card numbers | secrets you only need to check: passwords |

#### PasswordEncoder

- **You see:** The bean in `PasswordConfig`; `encode` in the hash tool (step 4); `matches` behind every login (rows 2 to 4).
- **Spring stores:** Nothing. It is a strategy with three methods.
- **Why it matters:** The login code never knows which algorithm is in use. Changing the algorithm changes one bean.
- **Mistakes:** Comparing `encode(raw).equals(stored)`. With a salt, two encodings never match; only `matches` knows how to compare.

```java
public interface PasswordEncoder {
    String encode(CharSequence rawPassword);
    boolean matches(CharSequence rawPassword, String encodedPassword);
    default boolean upgradeEncoding(String encodedPassword) { return false; }
}
```

| Method | Called by | In this tutorial |
| --- | --- | --- |
| `encode` | registration, password change, the upgrade, our hash tool | step 4 and dave's upgrade (row 11) |
| `matches` | `DaoAuthenticationProvider` on every login | rows 2 to 4, 10 and 11 |
| `upgradeEncoding` | `DaoAuthenticationProvider` after a successful `matches` | `true` for dave's `{noop}`, `false` for bob's `{bcrypt}` (row 13) |

#### Salt

- **You see:** Two runs of the hash tool print two different hashes for `bob-password` (Chapter 3).
- **Spring stores:** 22 random characters inside the BCrypt string, right after the cost.
- **Why it matters:** Two users with the same password get different hashes, and a precomputed table of hashes (a rainbow table) is useless.
- **Mistakes:** Using one fixed salt for every user, or keeping the salt "secret" somewhere else. A salt is not a secret; it only has to be unique.

#### Work factor (cost)

- **You see:** `$10$` in every hash; about 90 ms for each login (Chapter 3).
- **Spring stores:** The cost is part of the hash, so a hash made with cost 10 is still checked with cost 10 after you raise the default.
- **Why it matters:** A slow hash costs your server a few milliseconds per login, and costs an attacker the same for every guess, billions of times.
- **Mistakes:** Cost 4 "for speed" in production, or cost 16 that turns each login into a five-second wait and the login page into a denial-of-service target.

Measured in this project (one hash, one core):

| Cost | Rounds | Time per hash | Guesses per second for one core |
| --- | --- | --- | --- |
| 10 (default) | 1 024 | about 74 ms | about 13 |
| 12 | 4 096 | about 300 ms | about 3 |
| 14 | 16 384 | about 1.2 s | under 1 |

Compare that with SHA-256, which one graphics card computes billions of times per second. A slow function is the point of password hashing.

#### BCrypt

- **You see:** `$2a$10$`, 22 characters of salt, 31 characters of hash.
- **Spring stores:** Version, cost, salt and hash in one 60-character string. Everything needed to check a password is in that string.
- **Why it matters:** It has been the Spring Security default for years, is available everywhere, and is good enough for most applications.
- **Mistakes:** Forgetting the 72-byte limit: BCrypt reads only the first 72 bytes. Spring Security 7 refuses to `encode` a longer password with an `IllegalArgumentException`, and `matches` answers `false`, so set a maximum length in your forms.

#### DelegatingPasswordEncoder and the {id} prefix

- **You see:** `{bcrypt}` for alice, bob and carol, `{noop}` for dave, all working side by side (rows 2 and 11).
- **Spring stores:** A map from id to encoder and one id for new passwords, `bcrypt`.
- **Why it matters:** Old and new formats live in the same table. You can change the algorithm without asking every user to reset the password.
- **Mistakes:** Declaring a bare `new BCryptPasswordEncoder()`: the `{bcrypt}` prefix is then part of the "hash", `{noop}` users cannot log in and no upgrade is possible.

The map that `PasswordEncoderFactories.createDelegatingPasswordEncoder()` builds in Spring Security 7.2:

| Id | Encoder | Use it for |
| --- | --- | --- |
| `bcrypt` | `BCryptPasswordEncoder` | new passwords (the default) |
| `argon2`, `argon2@SpringSecurity_v5_8` | `Argon2PasswordEncoder` | new systems with the Bouncy Castle library on the class path |
| `scrypt`, `scrypt@SpringSecurity_v5_8` | `SCryptPasswordEncoder` | memory-hard alternative, also needs Bouncy Castle |
| `pbkdf2`, `pbkdf2@SpringSecurity_v5_8` | `Pbkdf2PasswordEncoder` | environments that require FIPS-approved algorithms |
| `noop` | `NoOpPasswordEncoder` | legacy data and demos only |
| `SHA-1`, `SHA-256`, `sha256`, `MD4`, `MD5`, `ldap` | old message-digest encoders | reading legacy hashes until they are upgraded, never for new ones |

#### Password upgrade

- **You see:** dave's `passwordFormat` changing from `noop` to `bcrypt` after one login (rows 9 to 12).
- **Spring stores:** The new hash, through `UserDetailsPasswordService.updatePassword(user, newHash)`.
- **Why it matters:** Old hashes disappear one login at a time, without a big migration and without knowing anyone's password.
- **Mistakes:** Expecting the upgrade with a user store that does not implement `UserDetailsPasswordService`: the login works, but the old hash stays forever.

```java
public interface UserDetailsPasswordService {
    UserDetails updatePassword(UserDetails user, String newPassword);
}
```

`InMemoryUserDetailsManager` and `JdbcUserDetailsManager` (02.07) both implement it. A custom JPA user store (02.08) implements it with one `UPDATE`.

#### Timing protection

- **You see:** `mallory` waits as long as `alice:wrong` (row 8).
- **Spring stores:** One dummy hash, created on the first login, that unknown users are compared against.
- **Why it matters:** Without it, an unknown user would be answered in microseconds and a known one after about 90 ms. The clock would reveal which user names exist.
- **Mistakes:** Returning early in your own code, for example "if the user does not exist, return 401 at once".

#### Choosing an algorithm

- **You see:** BCrypt as the default; argon2, scrypt and pbkdf2 in the map.
- **Spring stores:** Whatever `idForEncode` says. The default is `bcrypt`.
- **Why it matters:** OWASP recommends Argon2id first, then scrypt, then BCrypt, and PBKDF2 where FIPS compliance is required. All four are far better than a plain digest.
- **Mistakes:** Switching algorithms without the delegating encoder, which locks out every existing user.

> **Note**
>
> Password hashing protects the stored passwords after a data leak. It does nothing against an attacker who guesses passwords through the login page. That needs login rate limiting (12.07), account lockout (12.06) and a check against known leaked passwords (`CompromisedPasswordChecker`, 12.04).

> **Checkpoint #6**
>
> **Question.** BCrypt adds a new random salt on every `encode`. How does `matches` know which salt to use?
>
> **Answer.** The salt is stored inside the hash, the 22 characters after `$2a$10$`. `matches` reads the version, cost and salt from the stored string, hashes the presented password with them and compares the result with the last 31 characters. This answers the question at the end of Chapter 1.

## 8. Source Code Deep Dive

### Component diagram

```mermaid
flowchart TB
    PC["PasswordConfig"]:::ours --> DPE["DelegatingPasswordEncoder"]:::sec
    DPE --> BC["BCryptPasswordEncoder"]:::sec
    DPE --> NO["NoOpPasswordEncoder"]:::sec
    UC["UserConfig"]:::ours --> IM["InMemoryUserDetailsManager<br/>UserDetailsService + UserDetailsPasswordService"]:::sec
    INIT["InitializeUserDetails-<br/>BeanManagerConfigurer"]:::sec -->|finds the beans| DAO["DaoAuthenticationProvider"]:::sec
    DAO -->|loadUserByUsername| IM
    DAO -->|matches, upgradeEncoding, encode| DPE
    DAO -->|updatePassword| IM
    BAF["BasicAuthenticationFilter"]:::sec --> PM["ProviderManager"]:::sec
    PM --> DAO
    EPR["EncodePasswordRunner<br/>profile encode-password"]:::ours -->|encode| DPE
    AUC["AdminUserController"]:::ours -->|reads| IM
    classDef sec fill:#eef3ef,stroke:#5fa035
    classDef ours fill:#fbeee3,stroke:#d9822b
```

*Figure 8.1 - Components. Green: Spring Security. Orange: our code. The provider uses the encoder for three different calls and the user store for two.*

Our code never calls `matches` or `updatePassword`. It only provides two beans, the encoder and the user store, and Spring Security connects them.

### PasswordConfig.java

- **Purpose:** Declares the one `PasswordEncoder` of the application.
- **Responsibilities:** Returns `PasswordEncoderFactories.createDelegatingPasswordEncoder()`: BCrypt for new passwords, every known id for existing ones.
- **Lifecycle:** Created once at startup; a stateless, thread-safe singleton.
- **Relationships:** Picked up by `InitializeUserDetailsBeanManagerConfigurer` for `DaoAuthenticationProvider`. Injected into `EncodePasswordRunner` and the tests.
- **Methods:** `passwordEncoder()`: package-private `@Bean` method.

Without this bean Spring Security would build the same delegating encoder internally. Declaring it makes the choice visible, lets other beans inject it, and is the place where a future change of algorithm happens.

### UserConfig.java

- **Purpose:** Defines the four users, now with hashes instead of passwords.
- **Responsibilities:** Holds three BCrypt hashes as constants and one legacy `{noop}` password for dave. Builds an `InMemoryUserDetailsManager`.
- **Lifecycle:** Runs once at startup. The in-memory copy of dave's password changes at his first login and is rebuilt from code at the next start (Checkpoint #5).
- **Relationships:** Does not use the `PasswordEncoder` bean: the hashes were made offline. The returned manager is both the `UserDetailsService` and the `UserDetailsPasswordService` of the provider.

### EncodePasswordRunner.java

- **Purpose:** A command-line tool inside the application that turns passwords into hashes.
- **Responsibilities:** Prints `raw -> encode(raw)` for each argument, then stops the application with exit code 0.
- **Lifecycle:** Exists only with the profile `encode-password`; in a normal start the bean is not created at all.
- **Relationships:** Uses the same `PasswordEncoder` bean as the login, so the hashes it prints are guaranteed to be accepted.

### AdminUserController.java

- **Purpose:** Read access to the user store for administrators, as in 01.03.
- **Responsibilities:** New: the static helper `passwordFormat(stored)` returns only the text between `{` and `}`, or `unknown`.
- **Relationships:** Protected by `/api/admin/**` → `hasRole("ADMIN")`. Reads the same manager that the upgrade writes to, which is why row 12 shows the new format.

### UserSummaryResponse.java

- **Purpose:** The JSON record of 01.03 with one more field, `passwordFormat`. It still has no field for the password or the hash.

### SecurityConfig.java, AccessController.java, events

- **Purpose:** Unchanged since 01.03 apart from comments and Swagger texts. Password storage is invisible to the authorization rules, the controllers and the event logger.

### OpenApiConfig.java

- **Purpose:** Swagger description with the four users. Documentation only.

### application.properties

| Property | Explanation |
| --- | --- |
| `spring.application.name` | Name in the logs. |
| `springdoc.*` | Swagger paths, as before. |
| `logging.level...events` | Keeps the event logger at INFO. |
| (comment) users | States that no password, hashed or not, belongs in this file. |

### Important design decisions

- **A separate PasswordConfig.** The encoder is used by the login, the tool and later by registration (02.09); it belongs to none of them.
- **The delegating encoder, not BCrypt directly.** It keeps the door open for dave today and for Argon2 tomorrow.
- **Hashes made offline.** The plain passwords exist only in this guide, never in the code, the jar or the memory of the running application.
- **A profile instead of a second program.** The tool uses exactly the encoder the application uses, so a hash it prints can never be rejected.
- **Format, not hash, at the boundary.** Even a hash is sensitive: with it, an attacker can guess offline without ever touching the login page.

## 9. Spring Security Internals

This chapter follows dave's first login from the `Authorization` header to the new hash in the user store, and shows the code behind rows 8 and 11.

### From the Basic header to the new hash

```text
HTTP request  Authorization: Basic ZGF2ZTpkYXZlLXBhc3N3b3Jk
   ↓
BasicAuthenticationFilter
   decodes "dave:dave-password" → UsernamePasswordAuthenticationToken (unauthenticated)
   ↓
ProviderManager → DaoAuthenticationProvider
   1. retrieveUser     → InMemoryUserDetailsManager.loadUserByUsername("dave")
   2. pre-checks       → locked? disabled? account expired?
   3. password check   → DelegatingPasswordEncoder.matches(
                             "dave-password", "{noop}dave-password")
                          id "noop" → NoOpPasswordEncoder → true
   4. post-check       → credentials expired?
   5. createSuccessAuthentication
        upgradeEncoding("{noop}dave-password")      → true (id is not "bcrypt")
        encode("dave-password")                      → "{bcrypt}$2a$10$..."
        updatePassword(dave, "{bcrypt}$2a$10$...")   → stored in the map
   ↓
SecurityContextHolder ← dave, ROLE_USER, FACTOR_PASSWORD
   ↓
AuthorizationFilter → authenticated → AccessController
```

### Filter chain diagram

| # | Filter |
|---|---|
| 1 | `DisableEncodeUrlFilter` |
| 2 | `WebAsyncManagerIntegrationFilter` |
| 3 | `SecurityContextHolderFilter` |
| 4 | `HeaderWriterFilter` |
| 5 | `CsrfFilter` |
| 6 | `LogoutFilter` |
| 7 | **`UsernamePasswordAuthenticationFilter`** |
| 8 | `DefaultResourcesFilter` |
| 9 | `DefaultLoginPageGeneratingFilter` |
| 10 | `DefaultLogoutPageGeneratingFilter` |
| 11 | **`BasicAuthenticationFilter`** |
| 12 | `RequestCacheAwareFilter` |
| 13 | `SecurityContextHolderAwareRequestFilter` |
| 14 | `AnonymousAuthenticationFilter` |
| 15 | `ExceptionTranslationFilter` |
| 16 | `AuthorizationFilter` |

*Read left to right, top to bottom. Green: the two filters whose logins end in the password encoder, form login (7) and HTTP Basic (11). Bold: the filters used in this tutorial.*

*Figure 9.1 - The same 16 filters as in 01.03. The password encoder is not a filter: it sits behind the AuthenticationManager that both login filters call.*

### How DaoAuthenticationProvider decides

```mermaid
flowchart TB
    A["authenticate(dave, password)"] --> L["retrieveUser<br/>loadUserByUsername"]
    L -- "UsernameNotFoundException" --> T["matches against a dummy BCrypt hash<br/>(timing protection)"]
    T --> BC["BadCredentialsException"]
    L -- "UserDetails" --> PRE{"pre-checks<br/>locked / disabled / expired"}
    PRE -- "fail" --> FX["DisabledException, ..."]
    PRE -- "ok" --> PW{"passwordEncoder.matches"}
    PW -- "no" --> BC
    PW -- "yes" --> POST{"credentials expired?"}
    POST -- "yes" --> CE["CredentialsExpiredException"]
    POST -- "no" --> UP{"upgradeEncoding<br/>and a UserDetailsPasswordService?"}
    UP -- "yes" --> EN["encode + updatePassword"]
    UP -- "no" --> OK["authenticated token"]
    EN --> OK
```

*Figure 9.2 - The algorithm of DaoAuthenticationProvider. New compared with 01.03: the upgrade branch at the end and a real BCrypt cost in the timing branch.*

### Inside DelegatingPasswordEncoder

```java
// simplified from the Spring Security source
public String encode(CharSequence raw) {
    return "{" + idForEncode + "}" + passwordEncoderForEncode.encode(raw);   // {bcrypt}$2a$10$...
}

public boolean matches(CharSequence raw, String prefixed) {
    String id = extractId(prefixed);                      // "bcrypt", "noop", ... or null
    PasswordEncoder delegate = idToPasswordEncoder.get(id);
    if (delegate == null) {
        return defaultPasswordEncoderForMatches.matches(raw, prefixed);   // throws by default
    }
    return delegate.matches(raw, extractEncodedPassword(prefixed));
}

public boolean upgradeEncoding(String prefixed) {
    String id = extractId(prefixed);
    if (!idForEncode.equalsIgnoreCase(id)) {
        return true;                                      // other algorithm: upgrade
    }
    return idToPasswordEncoder.get(id).upgradeEncoding(extractEncodedPassword(prefixed));
}
```

Three consequences follow from this code. A stored password without a prefix goes to `defaultPasswordEncoderForMatches`, which throws `IllegalArgumentException` with the message "Given that there is no default password encoder configured, each password must have a password encoding prefix". An unknown id such as `{rot13}` fails the same way. And `upgradeEncoding` asks the BCrypt encoder itself when the id is already `bcrypt`: `BCryptPasswordEncoder` answers `true` when the stored cost is lower than its own, so raising the cost upgrades old BCrypt hashes too (Exercise 4).

### Sequence: dave's first login

```mermaid
sequenceDiagram
    participant C as curl
    participant B as BasicAuthenticationFilter
    participant D as DaoAuthenticationProvider
    participant E as DelegatingPasswordEncoder
    participant U as InMemoryUserDetailsManager
    C->>B: GET /api/hello, Basic dave
    B->>D: authenticate(dave, dave-password)
    D->>U: loadUserByUsername("dave")
    U-->>D: User, password {noop}dave-password
    D->>E: matches(raw, "{noop}...")
    E-->>D: true (NoOpPasswordEncoder)
    D->>E: upgradeEncoding("{noop}...")
    E-->>D: true
    D->>E: encode("dave-password")
    E-->>D: {bcrypt}$2a$10$...
    D->>U: updatePassword(dave, "{bcrypt}...")
    D-->>B: authenticated
    B-->>C: 200 Hello, dave
```

*Figure 9.3 - dave's first login. The password is hashed while it is still in memory from the request; it is never stored in plain text again.*

### Internal classes, in execution order

| Class | What it does in this tutorial |
| --- | --- |
| `InitializeUserDetailsBeanManagerConfigurer` | At startup, finds the `UserDetailsService`, the `PasswordEncoder` bean and the `UserDetailsPasswordService` (our manager again) and builds a `DaoAuthenticationProvider` with all three. |
| `BasicAuthenticationFilter` | Decodes the header and calls the `AuthenticationManager`. |
| `ProviderManager` | Delegates to the provider, publishes the event, erases the raw password from the token. |
| `DaoAuthenticationProvider` | Runs the algorithm in Figure 9.2, including the timing protection and the upgrade. |
| `DelegatingPasswordEncoder` | Reads the prefix and delegates; reports `{noop}` as outdated. |
| `BCryptPasswordEncoder` | Checks alice, bob and carol, and creates dave's new hash. Uses `SecureRandom` for the salt. |
| `NoOpPasswordEncoder` | Compares dave's legacy password as plain text, once. |
| `InMemoryUserDetailsManager` | Looks the user up and, as `UserDetailsPasswordService`, replaces dave's password. |

### Why an unknown user takes as long as a wrong password

In 01.03 this protection existed but cost nothing, because `{noop}` compares in microseconds. Now it matters. On the first login, `DaoAuthenticationProvider` encodes a fixed dummy password once and keeps the result. Each time `loadUserByUsername` throws `UsernameNotFoundException`, the provider runs `matches` against that dummy hash before it throws `BadCredentialsException`. mallory therefore pays the same 70 to 90 ms as `alice:wrong`, and the response time reveals nothing.

carol is different: she exists, her flags are checked first, and she is refused without any BCrypt work. That reveals that carol exists and is disabled, but only to someone who already knows her correct password, because the 401 looks the same in both cases.

> **Warning**
>
> Every login now costs real CPU time. Under heavy load, or with HTTP Basic on every API call, BCrypt can become the bottleneck. Chapter 15 shows the options; the usual answer is to log in once and continue with a session (module 11) or a token (module 03).

> **Checkpoint #7**
>
> **Question.** You replace the user store with your own `UserDetailsService` that reads from a file and does not implement `UserDetailsPasswordService`. Can dave still log in, and what happens to his `{noop}` password?
>
> **Answer.** He can log in: `matches` still finds `NoOpPasswordEncoder` through the prefix. But `DaoAuthenticationProvider` has no `UserDetailsPasswordService` to call, so the upgrade branch of Figure 9.2 is skipped and the plain-text password stays in the file for ever.

## Part 4 · Run and Test

Run the application through Swagger UI and Docker, and prove its behaviour with tests.

## 10. Swagger/OpenAPI Guide

### How to start Swagger

1. Start the application: `./mvnw spring-boot:run`.
2. Open <http://localhost:8080/swagger-ui.html>.
3. The browser goes to `/login`. Sign in as `bob` / `bob-password`. The form login checks the password against the same BCrypt hash as HTTP Basic, so you will notice the short pause.

> *Screenshot placeholder: the generated login page with bob's credentials*

### How to authenticate

Click **Authorize**, enter `bob` / `bob-password` in the *basicAuth* dialog and confirm. The API description at the top lists all four users and says that dave's password is upgraded at his first login.

> *Screenshot placeholder: the Swagger UI header with the four users in the description*

### How to test endpoints

Watch the upgrade in Swagger UI. The order matters, so restart the application first if dave has already logged in.

1. As bob, expand `GET /api/admin/users/{username}`, click **Try it out**, enter `dave` and **Execute**: `"passwordFormat": "noop"`.
2. Click **Authorize**, **Logout**, and authorize again as `dave` / `dave-password`. Execute `GET /api/hello`: 200.
3. Authorize as bob again and repeat step 1: `"passwordFormat": "bcrypt"`.

> *Screenshot placeholder: GET /api/admin/users/dave in Swagger UI with passwordFormat bcrypt*

> **The browser session**
>
> The form login of step 3 in "How to start Swagger" creates a session for bob. Swagger's **Authorize** dialog adds an `Authorization` header, which wins for the request. If the result looks like the wrong user, open Swagger UI in a private window. Sessions are explained in 11.01.

### Endpoint reference

| Endpoint | Rule | Responses | Example body |
| --- | --- | --- | --- |
| `GET /api/public/whoami` | `permitAll()` | 200; 401 | `{"name":"alice","authenticated":true,"authorities":["FACTOR_PASSWORD","ROLE_USER"],...}` |
| `GET /api/hello` | `authenticated()` | 200; 401 | `{"message":"Hello, you are authenticated!"}` |
| `GET /api/user/profile` | `hasRole("USER")` | 200; 401; 403 | `{"message":"Your profile: you have the role USER."}` |
| `GET /api/admin/report` | `hasRole("ADMIN")` | 200; 401; 403 | `{"message":"Admin report: 42 new orders today."}` |
| `GET /api/admin/users/{username}` | `hasRole("ADMIN")` | 200; 401; 403; 404 | `{"username":"dave","authorities":["ROLE_USER"],"passwordFormat":"noop","enabled":true,...}` |

## 11. Database and H2 Guide

### Database design

This tutorial still has **no database**. The hashes live in the `HashMap` of `InMemoryUserDetailsManager`, and dave's upgrade is lost at every restart (Checkpoint #5).

The stored value now has the shape it will have in the `password` column of tutorial 02.07: the encoder id followed by the hash.

```mermaid
erDiagram
    USERS ||--o{ AUTHORITIES : has
    USERS {
        varchar username PK "alice"
        varchar password "{bcrypt}$2a$10$vtDK..."
        boolean enabled "true"
    }
    AUTHORITIES {
        varchar username FK
        varchar authority "ROLE_USER"
    }
```

*Figure 11.1 - Preview (02.07): the stored password goes into one column, prefix included.*

> **Security considerations for the future column**
>
> - Make the column wide enough. A BCrypt value with prefix has 68 characters, Argon2 about 100. Spring Security's own schema uses `VARCHAR(500)`, so a future algorithm still fits.
> - Keep the prefix in the column. Without it, the delegating encoder cannot tell old hashes from new ones.
> - Never log the column, never return it from an API, and restrict database read access: a leaked hash can be attacked offline.
> - The upgrade writes to this column. The database user of the application needs `UPDATE` on it.

### H2 file database

The series uses an H2 file database (`jdbc:h2:file:./database/securitydb`) from the first tutorial that stores data. Tutorial 01.04 stores nothing on disk.

### Configuration (preview)

```properties
spring.datasource.url=jdbc:h2:file:./database/securitydb
spring.datasource.username=sa
spring.datasource.password=
spring.h2.console.enabled=true
spring.h2.console.path=/h2-console
```

### H2 Console

From 02.07 on, the console shows the `USERS` table with the hashes. Protect it with an admin rule:

```java
.requestMatchers("/h2-console/**").hasRole("ADMIN")
```

> *Screenshot placeholder: H2 console with the USERS table and BCrypt hashes (from tutorial 02.07 on)*

### Useful queries (from 02.07 on)

```text
-- Which storage formats are still in use?
SELECT SUBSTRING(password, 2, POSITION('}' IN password) - 2) AS format, COUNT(*)
FROM users
GROUP BY format;
```

Run it now and then during a migration: the number of `noop` or `sha256` rows goes down with every login. Users who never log in again keep the old format; Chapter 15 shows what to do with them.

### Inspecting data

In this tutorial, inspect the store through `GET /api/admin/users/{username}` as bob. It shows the format, never the hash.

## 12. Docker Guide

### Dockerfile

Unchanged: the jar is built on your machine and copied onto a JRE image that runs as a non-root user.

```dockerfile
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 spring
COPY target/*.jar app.jar
USER spring
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

### .dockerignore

```text
*
!target/*.jar
```

### docker-compose.yml

```yaml
services:
  app:
    build: .
    image: tutorial-01-04-password-encoder
    container_name: tutorial-01-04-password-encoder
    ports:
      - "8080:8080"
    # No environment variables for the users: they are defined in code (UserConfig), as BCrypt hashes.
```

### Environment variables

None. The hashes are part of the jar, and that is safe in a way plain passwords were not: whoever reads the image sees only hashes. Real systems still keep users in a database (02.07), so that a password change does not need a new release.

### Running locally

```bash
./mvnw package               # Windows: mvnw.cmd package
docker compose up --build
curl -u alice:alice-password http://localhost:8080/api/hello                 # 200
curl -u dave:dave-password   http://localhost:8080/api/hello                 # 200, upgrade
curl -u bob:bob-password     http://localhost:8080/api/admin/users/dave      # "passwordFormat":"bcrypt"
docker compose down
```

### Create a hash with the container image

The hash tool also runs from the image. Everything after the image name is appended to the `ENTRYPOINT`, so the profile and the password become arguments of the jar:

```bash
docker run --rm tutorial-01-04-password-encoder \
    --spring.profiles.active=encode-password new-secret
```

```text
new-secret -> {bcrypt}$2a$10$...
```

### Verify the container

```bash
curl -i -u mallory:secret http://localhost:8080/api/hello      # 401: row 8
curl -i -u carol:carol-password http://localhost:8080/api/hello # 401: row 7
```

## 13. Testing Guide

The project has 42 tests in seven classes. Run them with `./mvnw test`. Requests build the HTTP Basic header with the helper `BasicAuth`, which now has a method for dave too.

### Unit tests: PasswordEncoderTests

Plain Java, no Spring context: the encoders are ordinary objects.

```java
@Test
void bcryptProducesADifferentHashEveryTime() {
    String first = bcrypt.encode("bob-password");
    String second = bcrypt.encode("bob-password");

    assertThat(first).isNotEqualTo(second);
    assertThat(bcrypt.matches("bob-password", first)).isTrue();
    assertThat(bcrypt.matches("bob-password", second)).isTrue();
}
```

| Test | What it verifies |
| --- | --- |
| `bcryptProducesADifferentHashEveryTime` | A new salt per call; both hashes match. |
| `aBcryptHashHasVersionCostSaltAndHash` | The format `$2a$10$` + 53 characters. |
| `theCostFactorIsPartOfTheHash` | A cost-12 hash is checked by a cost-10 encoder. |
| `theDelegatingEncoderPrefixesNewHashesWithBcrypt` | `{bcrypt}$2a$10$...` |
| `theDelegatingEncoderStillUnderstandsOldFormats` | `{noop}` right and wrong. |
| `onlyHashesInAnOldFormatNeedAnUpgrade` | `upgradeEncoding`: noop true, bcrypt false. |
| `aStoredPasswordWithoutPrefixIsRejected` | `IllegalArgumentException`, "each password must have a password encoding prefix". |
| `anUnknownPrefixIsRejected` | `{rot13}` is refused with its id in the message. |

### Integration tests: StoredUsersTests and SpringBootBacksOffTests

```java
@Test
void aliceBobAndCarolAreStoredAsBcryptHashes() {
    for (String name : new String[] {"alice", "bob", "carol"}) {
        String stored = userDetailsService.loadUserByUsername(name).getPassword();

        assertThat(stored).startsWith("{bcrypt}$2a$10$");
        assertThat(stored).hasSize("{bcrypt}".length() + 60);
        assertThat(stored).doesNotContain(name + "-password");
    }
}
```

| Test | What it verifies |
| --- | --- |
| `theApplicationHasExactlyOnePasswordEncoderAndItDelegates` | One bean, a `DelegatingPasswordEncoder`. |
| `aliceBobAndCarolAreStoredAsBcryptHashes` | Prefix, length, no plain password. |
| `theStoredHashMatchesTheRawPasswordOnlyThroughTheEncoder` | `matches` true for the right password, false for capitals. |
| `theRolesAndFlagsAreTheSameAsIn0103` | Only the passwords changed. |
| `theUserFromThePropertiesIsNotCreated`, `theUserFromThePropertiesCannotLogIn` | `spring.security.user.*` is still ignored. |

### Integration tests: PasswordUpgradeTests

These tests change the user store, so each one needs a fresh copy of the application. `@DirtiesContext(classMode = BEFORE_EACH_TEST_METHOD)` builds a new context before every test, and every test starts with dave on `{noop}`.

```java
@Test
void aSuccessfulLoginUpgradesThePasswordToBcrypt() throws Exception {
    mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, dave()))
            .andExpect(status().isOk());

    assertThat(storedPasswordOfDave()).startsWith("{bcrypt}$2a$10$");
    mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, dave()))
            .andExpect(status().isOk());
}
```

| Test | What it verifies |
| --- | --- |
| `daveStartsWithAPlainTextPassword` | `{noop}dave-password` before any login. |
| `aSuccessfulLoginUpgradesThePasswordToBcrypt` | New prefix; the same password still works. |
| `aFailedLoginChangesNothing` | A wrong password leaves `{noop}` in place. |
| `theAdminEndpointShowsTheFormatChange` | `noop`, login, `bcrypt`. |
| `bcryptHashesAreNotUpgradedAgain` | bob's hash is identical before and after his login. |

> **Shared contexts**
>
> Spring caches one application context for all test classes with the same configuration. A test that logs dave in would change the store for every later test. That is why only `PasswordUpgradeTests` logs dave in, and it never shares its context.

### Security tests: AccessMatrixTests

16 tests through the real filters with MockMvc. They are the 15 of 01.03, now against BCrypt hashes, plus one new test.

```java
@Test
void theHashIsNeverPartOfTheResponse() throws Exception {
    String body = mockMvc.perform(get("/api/admin/users/alice").header(HttpHeaders.AUTHORIZATION, bob()))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

    assertThat(body).doesNotContain("$2a$");
}
```

### Security tests: SecurityEventsTests and RealServerStatusCodeTests

Unchanged in content: carol fails with `AuthenticationFailureDisabledEvent` before any password check, mallory with `AuthenticationFailureBadCredentialsEvent`. A real Tomcat answers 200 for bob, 403 for alice and 401 with `WWW-Authenticate: Basic` for carol.

### Behaviour matrix coverage

| Row | Test |
| --- | --- |
| 1 | `anonymousCallerIsAnonymousUser` |
| 2 | `bobIsAuthenticatedWithBothRolesAndThePasswordFactor`, `aliceOnUserEndpointGets200` |
| 3 | `bobWithWrongPasswordGets401` |
| 4 | `passwordIsCaseSensitive`, `theStoredHashMatchesTheRawPasswordOnlyThroughTheEncoder` |
| 5 | `bobOnAdminEndpointGets200` |
| 6 | `aliceOnAdminEndpointGets403` |
| 7 | `disabledCarolGets401EvenWithTheCorrectPassword`, `theAccountFlagsAreCheckedBeforeThePassword` |
| 8 | `anUnknownUserLooksLikeAWrongPassword` |
| 9 | `daveStartsWithAPlainTextPassword` |
| 10 | `aFailedLoginChangesNothing` |
| 11 | `aSuccessfulLoginUpgradesThePasswordToBcrypt` |
| 12 | `theAdminEndpointShowsTheFormatChange` |
| 13 | `bcryptHashesAreNotUpgradedAgain` |
| 14 | `theHashIsNeverPartOfTheResponse`, `bobCanReadTheUserStoreWithoutSeeingPasswords` |
| 15 | `aliceMayNotReadTheUserStore` |

### Manual tests with curl and Swagger

The curl commands of Chapter 3 cover the most important rows; Chapter 10 shows the upgrade in Swagger UI.

### Manual tests with Postman

Import `postman/collection.json` and `postman/environment.json` and select *Tutorial 01.04 - Local*. The environment holds the four users. Restart the application, then run the whole collection with the Collection Runner, in order: requests 5 to 8 show the upgrade and depend on each other.

| # | Request | Expected |
| --- | --- | --- |
| 1 | `GET /api/public/whoami` anonymous | 200, `anonymousUser` |
| 2 | `GET /api/public/whoami` as alice | 200, BCrypt hash accepted |
| 3 | `GET /api/public/whoami` as alice, wrong password | 401 |
| 4 | `GET /api/admin/users/alice` as bob | 200, `bcrypt`, no hash in the body |
| 5 | `GET /api/admin/users/dave` as bob | 200, `noop` |
| 6 | `GET /api/hello` as dave | 200, password upgraded |
| 7 | `GET /api/admin/users/dave` as bob | 200, `bcrypt` |
| 8 | `GET /api/hello` as dave again | 200 |
| 9 | `GET /api/hello` as carol | 401 |
| 10 | `GET /api/hello` as mallory | 401 |
| 11 | `GET /api/admin/report` as alice | 403 |
| 12 | `GET /api/admin/report` as bob | 200 |

## Part 5 · Produce

What goes wrong in real projects, what changes in production, and how to talk about it in an interview.

## 14. Common Mistakes

### 1 · A bare BCryptPasswordEncoder instead of the delegating encoder

> **❌ Wrong approach**
>
> ```java
@Bean
PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}
```

**Why it happens.** Many older examples show exactly this, and it works for new users. **Risk.** Stored values have no prefix, so the algorithm can never change without a reset for every user. Legacy `{noop}` or SHA values cannot be read at all, and `upgradeEncoding` only ever looks at the BCrypt cost.

> **✅ Correct approach**
>
> ```text
return PasswordEncoderFactories.createDelegatingPasswordEncoder();
```

**Verification.** `theApplicationHasExactlyOnePasswordEncoderAndItDelegates`; stored values start with `{bcrypt}`.

### 2 · User.withDefaultPasswordEncoder() in real code

> **❌ Wrong approach**
>
> ```text
User.withDefaultPasswordEncoder().username("bob").password("bob-password").roles("ADMIN").build();
```

**Why it happens.** It produces a `{bcrypt}` value and looks like the secure shortcut. **Risk.** The plain-text password stays in the source code, the repository history and the jar. Only the copy in memory is hashed. The method is deprecated for this reason.

> **✅ Correct approach**
>
> Store hashes created offline (step 4) or at registration (02.09). The plain password never appears in code.

**Verification.** `aliceBobAndCarolAreStoredAsBcryptHashes` checks that no stored value contains the plain password; a search of the code base for `withDefaultPasswordEncoder` finds nothing.

### 3 · A fast digest: SHA-256 or MD5

> **❌ Wrong approach**
>
> ```text
String stored = DigestUtils.sha256Hex(salt + rawPassword);
```

**Why it happens.** SHA-256 is "a secure hash", and adding a salt feels like enough. **Risk.** SHA-256 is designed to be fast. One graphics card tries billions of guesses per second against a leaked table; most real passwords fall within hours.

> **✅ Correct approach**
>
> Use a password hashing function with a work factor: BCrypt, Argon2id, scrypt or PBKDF2, through the delegating encoder. Existing SHA hashes can be read with the `{sha256}` or `{SHA-256}` id and upgraded at login, like dave.

**Verification.** A login takes tens of milliseconds, not microseconds (step 6).

### 4 · Comparing with equals

> **❌ Wrong approach**
>
> ```text
if (passwordEncoder.encode(raw).equals(user.getPassword())) { ... }
```

**Why it happens.** It is how you would compare two strings. **Risk.** With a random salt the two values are never equal, so nobody can log in. Code that "fixes" this by removing the salt makes every password weaker.

> **✅ Correct approach**
>
> ```text
if (passwordEncoder.matches(raw, user.getPassword())) { ... }
```
>
> Better still, let `DaoAuthenticationProvider` do it. A password check of your own is needed only for "enter your current password" screens (02.10).

**Verification.** `bcryptProducesADifferentHashEveryTime` shows that two encodings differ and both match.

### 5 · Encrypting passwords instead of hashing them

> **❌ Wrong approach**
>
> ```text
String stored = aes.encrypt(rawPassword);   // "so support can read it if needed"
```

**Why it happens.** Someone wants a "show my password" feature or support access. **Risk.** The key usually lives next to the data. Whoever steals both has every password in plain text, and users reuse passwords on other sites.

> **✅ Correct approach**
>
> Hash. Nobody, including the operators, needs to know a user's password. Forgotten passwords are reset (02.10), never revealed.

**Verification.** There is no method in the code that turns a stored value back into a password.

### 6 · Returning or logging the hash

> **❌ Wrong approach**
>
> ```text
return userDetailsManager.loadUserByUsername(name);   // Jackson serialises getPassword()
log.info("Loaded user {}", user);                     // toString may print the hash
```

**Why it happens.** "It is only a hash." **Risk.** A hash lets an attacker guess offline, as fast as their hardware allows, without any rate limit or lockout.

> **✅ Correct approach**
>
> Map to a DTO with the fields you choose. Show at most the format, as `UserSummaryResponse` does.

**Verification.** `theHashIsNeverPartOfTheResponse`.

### 7 · A cost that does not fit the hardware

> **❌ Wrong approach**
>
> ```text
new BCryptPasswordEncoder(4)    // "tests were slow"
new BCryptPasswordEncoder(16)   // "more is safer"
```

**Why it happens.** The cost is chosen once and never measured. **Risk.** Cost 4 makes offline guessing 64 times cheaper than the default. Cost 16 takes about five seconds per login on a laptop core: twenty login attempts can occupy a small server, which is a denial of service through the login page.

> **✅ Correct approach**
>
> Measure on production hardware and aim for roughly 100 to 500 ms per hash. Keep the default (10) unless you have measured. Use a low cost only in a test profile, never in the main configuration.

**Verification.** The timing table in Chapter 7; the log time of a login in step 6.

## 15. Production Considerations

### Scalability

BCrypt is CPU-bound. One core handles about ten to fifteen logins per second at cost 10. With HTTP Basic every request is a login, so an API that receives 200 requests per second spends more than ten cores on password checks alone. Authenticate once, then continue with a session (module 11) or a token (module 03).

### Performance

Measure the hash time on the target hardware, including containers with CPU limits: a container limited to half a core needs twice as long per hash. Do not cache "successful password checks" to save time; a cache of passwords or hashes is exactly what an attacker wants.

### Monitoring

Watch the login latency and the CPU use of the login endpoint. A sudden rise in failed logins means guessing or credential stuffing (12.01). During a migration, count the stored formats with the query in Chapter 11 to see how far the upgrade has come.

### Logging

Log the user name, the outcome and the reason. Never log the raw password, the `Authorization` header or the hash. Be careful with TRACE logging of request headers: `Basic ZGF2ZTpkYXZlLXBhc3N3b3Jk` is only Base64.

### Observability

Spring Security's observations time the authentication, so a dashboard shows how much of each request is spent in the password check (module 29). An upgrade event can be logged in your own `UserDetailsPasswordService`.

### Security risks

- **Users who never log in again.** Their old hashes stay. Set a deadline, then reset those accounts or wrap the old hash (see below).
- **Weak passwords.** BCrypt slows guessing down; it cannot protect `123456`. Enforce a password policy (12.02) and check against leaked passwords (12.04).
- **Long passwords.** BCrypt uses at most 72 bytes. Limit the length in your forms, or choose Argon2.
- **Hashes in source code.** Better than plain text, but still guessable offline by anyone with repository access.

### Best practices

- One `PasswordEncoder` bean, created by `PasswordEncoderFactories`.
- A user store that implements `UserDetailsPasswordService`, so that upgrades are saved.
- Keep the prefix in the stored value, and make the column wide enough (`VARCHAR(500)`).
- Review the cost every year or two as hardware gets faster; the upgrade raises it at login.
- Hash only on the server. Hashing in the browser just turns the hash into the password.

### Containerization and cloud deployment

Set CPU requests so that login bursts do not throttle the container. Hashing is a good reason to run several smaller instances behind a load balancer rather than one large one.

### Configuration and secrets

The encoder needs no secret: the salt is public and stored with the hash. A "pepper", a secret added to every password, needs a secret store and is out of scope here (module 30).

### Maintenance and upgrades

To move from BCrypt to Argon2, change the id for encode, for example with `new DelegatingPasswordEncoder("argon2", encoders)`. Every BCrypt hash is upgraded on the next login. For users who do not come back, the hash can be wrapped: hash the old hash with the new algorithm and mark it with its own id. Tutorial 12.03 builds that migration.

## 16. Interview Preparation

### Beginner questions

**1. Why do we hash passwords instead of encrypting them?**

**Short answer:** A hash cannot be reversed; an encrypted value can, by anyone with the key.

**Detailed explanation:** To check a password, the server hashes the attempt and compares. It never needs the original. Encryption would add a key that must be protected and that, once stolen, reveals every password at once.

**Real-world context:** Breaches of encrypted password tables became full plain-text leaks because the key was on the same server.

**2. What does the PasswordEncoder interface do?**

**Short answer:** `encode` creates a stored value, `matches` checks a password against it, `upgradeEncoding` says whether the stored value is outdated.

**Detailed explanation:** `DaoAuthenticationProvider` calls `matches` on every login and the other two for the upgrade. Application code calls `encode` at registration and password change.

**Real-world context:** Registration services that call `encode` and login code that calls `matches` must use the same bean, or users cannot log in after signing up.

**3. What does {bcrypt} at the start of a stored password mean?**

**Short answer:** The id of the encoder that created it, read by `DelegatingPasswordEncoder`.

**Detailed explanation:** The delegating encoder takes the id, finds the matching encoder in its map and passes it the rest of the value. Without a prefix it throws `IllegalArgumentException`.

**Real-world context:** Applications that imported users from an old system often add `{sha256}` or `{MD5}` to the old values, so those users can still log in.

### Intermediate questions

**4. BCrypt gives a different hash every time. How does the login work?**

**Short answer:** The salt and the cost are stored inside the hash, and `matches` reuses them.

**Detailed explanation:** `$2a$10$` is followed by 22 characters of salt and 31 characters of hash. `matches` hashes the attempt with that salt and cost and compares the result.

**Real-world context:** Developers who compare `encode(raw)` with the stored value and get "false" every time.

**5. How does Spring Security upgrade old password hashes?**

**Short answer:** After a successful login, `DaoAuthenticationProvider` asks `upgradeEncoding` and, if it says yes, saves `encode(raw)` through `UserDetailsPasswordService`.

**Detailed explanation:** The raw password is only available during the login, so that is the only moment a new hash can be made. The user store must implement `UserDetailsPasswordService`; `InMemoryUserDetailsManager` and `JdbcUserDetailsManager` do.

**Real-world context:** Migrating millions of SHA-1 hashes to BCrypt without a password reset campaign.

**6. Why does an unknown user take as long to reject as a wrong password?**

**Short answer:** `DaoAuthenticationProvider` compares the attempt with a dummy hash so that timing does not reveal which user names exist.

**Detailed explanation:** Without it, an unknown name returns in microseconds and a known one after the BCrypt time. Combined with `hideUserNotFoundExceptions`, the response and its timing look alike.

**Real-world context:** Timing-based user name enumeration has been reported against many login forms and APIs.

### Senior questions

**7. How do you choose the BCrypt cost?**

**Short answer:** Measure on production hardware and pick the highest cost that keeps a hash at roughly 100 to 500 ms.

**Detailed explanation:** Each step doubles the time for you and for an attacker. Consider the login rate, HTTP Basic on every request, and CPU limits in containers. Raising the cost later is easy: `BCryptPasswordEncoder.upgradeEncoding` reports lower-cost hashes and they are upgraded at login.

**Real-world context:** An API using HTTP Basic that slowed down after a cost increase because every request paid for it.

**8. BCrypt, Argon2, scrypt or PBKDF2?**

**Short answer:** Argon2id for new systems if you can add Bouncy Castle, BCrypt as the solid default, PBKDF2 when FIPS is required.

**Detailed explanation:** Argon2 and scrypt are memory-hard, which makes graphics cards and special hardware less effective. BCrypt is CPU-hard and limited to 72 bytes. PBKDF2 is the only one of the four with FIPS approval. All are acceptable; plain digests are not.

**Real-world context:** Banks and government systems often must use PBKDF2; start-ups usually keep BCrypt.

**9. Is a hash in the source code acceptable?**

**Short answer:** For a tutorial or a fixed technical account, maybe; for real users, no.

**Detailed explanation:** Anyone with repository access can attack the hash offline, there is no rate limit, and changing the password needs a release. Real users belong in a database; technical accounts get their hashes from a secret store.

**Real-world context:** Leaked repositories regularly expose hashes of admin accounts that were "only for testing".

### Architect questions

**10. How would you migrate a large user base from SHA-1 to Argon2?**

**Short answer:** Delegating encoder with Argon2 for encode, upgrade at login, and wrap the remaining SHA-1 hashes.

**Detailed explanation:** Prefix the old values with `{SHA-1}` so they keep working, and let active users be upgraded at login. After a deadline, wrap the remaining hashes as `argon2(sha1(password))` under a custom id, so no weak hash remains in the table. Monitor the formats with a query.

**Real-world context:** Several large sites did exactly this after breaches of their old unsalted hashes.

**11. Where does password hashing belong in a system with many services?**

**Short answer:** In one place: the identity service or authorization server.

**Detailed explanation:** Other services receive tokens and never see passwords. That keeps hashing cost, policy and migrations in one component and keeps password tables out of every other database (module 10).

**Real-world context:** Companies that let each service check passwords end up with several algorithms, costs and copies of the user table.

**12. Hashing protects stored passwords. What else is needed?**

**Short answer:** Rate limiting, lockout, compromised password checks, MFA and HTTPS.

**Detailed explanation:** Hashing helps only after a database leak. Online guessing needs rate limits (12.07) and lockout (12.06). Reused passwords need a leaked-password check (12.04) and MFA (module 13). The password must travel only over TLS (01.05).

**Real-world context:** Credential stuffing attacks never touch the hashes; they log in with passwords leaked elsewhere.

## Part 6 · Practice

Make the knowledge your own: exercises, a summary, where to read more, and what comes next.

## 17. Hands-On Exercises

Each exercise starts from the finished project. Run `./mvnw test` before and after.

#### Exercise 1 · Add a user with a hash (Extend)

**Goal.** Go through the whole offline workflow once on your own.

**Hints.** Create a hash for `erin-password` with the hash tool (step 4), add `erin` with the role `USER` to `UserConfig`, and add a test that she can call `/api/user/profile`.

**Expected result.** 200 for erin; `/api/admin/users/erin` as bob shows `bcrypt`.

#### Exercise 2 · Remove the prefix (Break)

**Goal.** See what the delegating encoder does without an id.

**Hints.** Delete `{bcrypt}` from `ALICE_HASH`, start the application and log in as alice. Read the server log, then try `{BCRYPT}`.

**Expected result.** Not a 401 but a 500 error: `IllegalArgumentException`, "each password must have a password encoding prefix". With `{BCRYPT}` the id is unknown. Restore the prefix.

#### Exercise 3 · Migrate a SHA-256 user (Extend)

**Goal.** Upgrade a second legacy format, not only plain text.

**Hints.** In a small test, print `new StandardPasswordEncoder().encode("frank-password")`. Add `frank` with `"{sha256}" + thatValue`. Log in as frank and check his format as bob.

**Expected result.** The first login succeeds and the format changes from `sha256` to `bcrypt`, exactly like dave.

#### Exercise 4 · Raise the BCrypt cost (Modify)

**Goal.** Show that the upgrade also works inside one algorithm.

**Hints.** Replace the factory call with your own `DelegatingPasswordEncoder` whose `bcrypt` entry is `new BCryptPasswordEncoder(12)`. Keep `noop` in the map for dave. Log in as alice and read her stored value in a test.

**Expected result.** alice's hash changes from `$2a$10$` to `$2a$12$` at her first login, and her logins take about four times longer.

#### Exercise 5 · Measure the cost (Explore)

**Goal.** Choose a cost from measurements, not from habit.

**Hints.** Write a test that encodes one password ten times for each cost from 8 to 14 and prints the average time. Run it on your machine and, if you can, inside the Docker container.

**Expected result.** Each step doubles the time. Note which cost is closest to 250 ms on each machine.

#### Exercise 6 · Switch to Argon2 (Modify)

**Goal.** Change the algorithm without locking anyone out.

**Hints.** Add `org.bouncycastle:bcprov-jdk18on`. Build a `DelegatingPasswordEncoder` with `"argon2"` as id for encode, `Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()` under `argon2`, and keep `bcrypt` and `noop`.

**Expected result.** All users still log in. After their first login, bob and dave are stored as `{argon2}$argon2id$...`.

#### Exercise 7 · Long passwords (Explore)

**Goal.** Find the 72-byte limit of BCrypt.

**Hints.** Run the hash tool with an 80-character password. Then log in as alice with an 80-character password.

**Expected result.** The tool fails with "password cannot be more than 72 bytes". The login answers 401, because `matches` returns `false`. A registration form must reject such passwords before they reach `encode`.

### Solutions

#### Exercise 2

```text
java.lang.IllegalArgumentException: Given that there is no default password encoder configured,
each password must have a password encoding prefix. Please either prefix this password with '{noop}'
or set a default password encoder in `DelegatingPasswordEncoder`.
```

The exception is not an `AuthenticationException`, so it is not turned into a clean 401. That is why a missing prefix is a bug to fix, not a login failure to handle.

#### Exercise 3

```java
UserDetails frank = User.withUsername("frank")
        .password("{sha256}" + FRANK_SHA256)   // printed once by StandardPasswordEncoder
        .roles("USER")
        .build();
```

`StandardPasswordEncoder` is deprecated because SHA-256 is too fast. It stays in the delegating map precisely so that such values can be read and upgraded.

#### Exercise 4

```java
@Bean
PasswordEncoder passwordEncoder() {
    Map<String, PasswordEncoder> encoders = new HashMap<>();
    encoders.put("bcrypt", new BCryptPasswordEncoder(12));
    encoders.put("noop", NoOpPasswordEncoder.getInstance());
    return new DelegatingPasswordEncoder("bcrypt", encoders);
}
```

The id stays `bcrypt`, so `DelegatingPasswordEncoder.upgradeEncoding` asks `BCryptPasswordEncoder`, which reports any hash with a cost lower than 12.

#### Exercise 6

```text
Map<String, PasswordEncoder> encoders = new HashMap<>();
encoders.put("argon2", Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8());
encoders.put("bcrypt", new BCryptPasswordEncoder());
encoders.put("noop", NoOpPasswordEncoder.getInstance());
return new DelegatingPasswordEncoder("argon2", encoders);
```

Without Bouncy Castle, the first `encode` fails with `NoClassDefFoundError`. Update the tests that expect `{bcrypt}` after an upgrade.

## 18. Summary

### Back to the bookshop

The audit found plain-text passwords in the code. Now the code holds only hashes that nobody can turn back into passwords, not even the application. alice, bob and carol noticed nothing: same passwords, same rules, same answers. dave, the customer imported from the old shop, was moved to BCrypt on his next login without a reset e-mail. And the administrator page shows how each password is stored, never the stored value.

### What was learned

A password is stored as a slow, salted, one-way hash. `PasswordEncoder` is the strategy for that: `encode`, `matches`, `upgradeEncoding`. `PasswordEncoderFactories.createDelegatingPasswordEncoder()` creates BCrypt hashes for new passwords and reads every older format through its `{id}` prefix. We created hashes offline with a profile-based tool, stored them in `UserConfig`, and saw that each login costs about 90 ms, also for unknown users. After a successful login, `DaoAuthenticationProvider` replaced dave's `{noop}` value through `UserDetailsPasswordService`.

### Key takeaways

- Hash, never encrypt; nobody needs to know a user's password.
- A password hash must be slow and salted: BCrypt, Argon2id, scrypt or PBKDF2, never a plain digest.
- Declare one `PasswordEncoder`: the delegating one from `PasswordEncoderFactories`.
- Keep the `{id}` prefix; it makes algorithm changes possible.
- Compare with `matches`, never with `equals`.
- Old hashes are upgraded at login, if the user store implements `UserDetailsPasswordService`.
- Never return or log a hash.

### Important classes

`PasswordEncoder`, `PasswordEncoderFactories`, `DelegatingPasswordEncoder`, `BCryptPasswordEncoder`, `NoOpPasswordEncoder`, `Argon2PasswordEncoder`, `StandardPasswordEncoder`, `UserDetailsPasswordService`, `DaoAuthenticationProvider`, `InMemoryUserDetailsManager`, `InitializeUserDetailsBeanManagerConfigurer`.

### Important annotations

`@Configuration`, `@Bean`, `@Component`, `@Profile`, `@SpringBootTest`, `@AutoConfigureMockMvc`, `@DirtiesContext`.

### Important design patterns

- **Strategy**: `PasswordEncoder` hides the algorithm from the login code.
- **Delegation with a type tag**: `DelegatingPasswordEncoder` routes by the `{id}` stored with the data.
- **Lazy migration**: data is converted when it is used, not in one big batch.
- **Template Method**: `AbstractUserDetailsAuthenticationProvider` fixes the order; `DaoAuthenticationProvider` adds the password check and the upgrade.
- **Profile-based tooling**: a command-line tool that reuses the application's own beans.

## 19. Further Reading

### Official Spring documentation

- Password storage: [docs.spring.io/spring-security/reference/features/authentication/password-storage.html](https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html)
- DaoAuthenticationProvider: [docs.spring.io/spring-security/reference/servlet/authentication/passwords/dao-authentication-provider.html](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/dao-authentication-provider.html)
- UserDetailsService: [docs.spring.io/spring-security/reference/servlet/authentication/passwords/user-details-service.html](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/user-details-service.html)
- Spring Boot profiles: [docs.spring.io/spring-boot/reference/features/profiles.html](https://docs.spring.io/spring-boot/reference/features/profiles.html)

### OWASP references

- OWASP Password Storage Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html)
- OWASP Authentication Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html)
- OWASP Top 10, A02 Cryptographic Failures: [owasp.org/Top10/A02_2021-Cryptographic_Failures](https://owasp.org/Top10/A02_2021-Cryptographic_Failures/)

### Standards

- RFC 9106 - Argon2 Memory-Hard Function for Password Hashing
- RFC 8018 - PKCS #5: Password-Based Cryptography (PBKDF2)
- RFC 7914 - The scrypt Password-Based Key Derivation Function
- NIST SP 800-63B - Digital Identity Guidelines, memorized secrets

### In this series

01.03 InMemoryUserDetailsManager · 01.05 HTTP Basic · 01.08 AuthenticationProvider · 02.07 JPA Users · 02.09 Registration · 02.10 Password Reset · 12.02 Password Policy · 12.03 Password Storage Upgrades · 12.04 Compromised Password Check

## 20. Next Tutorial

### 01.05 HTTP Basic

The passwords are now safe where they are stored. They are not safe on the way: every request of this tutorial sends `dave:dave-password` in the `Authorization` header, only Base64-encoded, and the server pays for a BCrypt check each time.

Tutorial 01.05 looks at HTTP Basic in depth: what the header contains, the `WWW-Authenticate` challenge and its realm, the `BasicAuthenticationEntryPoint`, why browsers show a login dialog, why Basic needs HTTPS, and when it is the right choice at all.

```mermaid
flowchart TB
    A["01.01 Default Security"] --> B["01.02 Authentication vs Authorization"] --> C["01.03 InMemoryUserDetailsManager"] --> D["01.04 PasswordEncoder"] --> E["01.05 HTTP Basic"] --> F["01.06 SecurityFilterChain"]
    style D fill:#5fa035,color:#fff
    style E fill:#eef3ef,stroke:#5fa035,stroke-width:3px
```

*Figure 20.1 - The road ahead in module 01.*

> **A problem this project cannot handle yet**
>
> Run `echo ZGF2ZTpkYXZlLXBhc3N3b3Jk | base64 -d`. That is dave's password, exactly as anyone on the network can read it from any request. BCrypt protects the table, not the wire. 01.05 shows what HTTP Basic sends and how to protect it.

## Appendix A: Annotation Reference

Every annotation used in this tutorial. The password encoder is a plain `@Bean`; no security annotation is needed.

#### @SpringBootApplication

- **Purpose:** Component scanning plus auto-configuration.
- **Lifecycle:** Processed at startup; our `PasswordEncoder` and `UserDetailsService` beans are registered before auto-configuration runs.
- **Example:** `PasswordEncoderApplication`.
- **Common mistake:** Placing it in a sub-package so that `config` is not scanned.
- **Related:** `@EnableAutoConfiguration`.

#### @Configuration

- **Purpose:** Declares a class that contributes beans.
- **Lifecycle:** Parsed at startup; `@Bean` methods are proxied so they return singletons.
- **Example:** `PasswordConfig`, `UserConfig`, `SecurityConfig`, `SecurityEventsConfig`, `OpenApiConfig`.
- **Common mistake:** Creating the encoder with `new` in several classes instead of injecting the one bean.
- **Related:** `@Bean`.

#### @Bean

- **Purpose:** Registers the method's return value as a bean.
- **Lifecycle:** Called once at startup.
- **Example:** `PasswordEncoder passwordEncoder()`, `InMemoryUserDetailsManager userDetailsService()`.
- **Common mistake:** Two `PasswordEncoder` beans, for example one in a library: `InitializeUserDetailsBeanManagerConfigurer` cannot choose and the provider falls back to its own default.
- **Related:** `@Primary`, `@Qualifier`.

#### @Component

- **Purpose:** Marks a class for component scanning.
- **Lifecycle:** Instantiated at startup, if its conditions (here the profile) match.
- **Example:** `EncodePasswordRunner`, `SecurityEventLogger`.
- **Common mistake:** Forgetting `@Profile` on a tool: it would run, print and stop the application on every start.
- **Related:** `@Profile`.

#### @Profile

- **Purpose:** Creates a bean only when one of the named profiles is active.
- **Lifecycle:** Evaluated when the bean definitions are registered.
- **Example:** `@Profile("encode-password")` on `EncodePasswordRunner`; activated with `-Dspring-boot.run.profiles=encode-password` or `--spring.profiles.active=encode-password`.
- **Common mistake:** Using a profile to switch to a weak encoder "for development", and shipping that profile.
- **Related:** `@ConditionalOnProperty`.

#### @EventListener

- **Purpose:** Receives application events.
- **Lifecycle:** Called synchronously on the thread that publishes the event.
- **Example:** `SecurityEventLogger`: success, failure and denied events, unchanged from 01.02.
- **Common mistake:** Logging `event.getAuthentication().getCredentials()`: on a failure event that is the raw password.
- **Related:** `AuthenticationEventPublisher`.

#### @RestController, @RequestMapping, @GetMapping, @PathVariable

- **Purpose:** REST endpoints and their mappings.
- **Lifecycle:** Registered at startup; invoked after the security filters allowed the request.
- **Example:** `AdminUserController.findUser(@PathVariable String username)`.
- **Common mistake:** Returning `UserDetails` directly: the hash would be serialised.
- **Related:** `ResponseEntity`.

#### @OpenAPIDefinition, @Info, @SecurityScheme, @SecurityRequirement, @Tag, @Operation, @ApiResponse

- **Purpose:** Swagger documentation.
- **Lifecycle:** Read by springdoc when `/v3/api-docs` is requested.
- **Example:** `OpenApiConfig` lists the four users.
- **Common mistake:** Believing they secure anything. They only describe.
- **Related:** Chapter 10.

#### @SpringBootTest, @AutoConfigureMockMvc, @Autowired

- **Purpose:** Start the application context for a test and call it through MockMvc.
- **Lifecycle:** The context is cached and shared by all test classes with the same configuration.
- **Example:** `StoredUsersTests`, `AccessMatrixTests`, `PasswordUpgradeTests`.
- **Common mistake:** Changing shared state (dave's password) in a cached context.
- **Related:** `@DirtiesContext`.

#### @DirtiesContext

- **Purpose:** Marks the application context as changed, so that it is not reused.
- **Lifecycle:** With `classMode = BEFORE_EACH_TEST_METHOD`, a new context is built before every test of the class.
- **Example:** `PasswordUpgradeTests`: every test starts with dave on `{noop}`.
- **Common mistake:** Using it everywhere: each new context costs seconds.
- **Related:** `@SpringBootTest`.

#### @RecordApplicationEvents, @ExtendWith(OutputCaptureExtension.class), @LocalServerPort

- **Purpose:** Capture events and log output in tests; inject the port of the real server.
- **Lifecycle:** Per test method.
- **Example:** `SecurityEventsTests`, `RealServerStatusCodeTests`.
- **Common mistake:** Asserting on log text that contains secrets; assert on the event type instead.
- **Related:** `ApplicationEvents`, `CapturedOutput`.

#### @Test

- **Purpose:** Marks a JUnit 5 test method.
- **Lifecycle:** Each method runs on a new instance of the test class.
- **Example:** The 42 tests of Chapter 13.
- **Common mistake:** Tests whose result depends on their order, such as a test that expects dave on `{noop}` after another test logged him in.
- **Related:** `@BeforeEach`.

## Appendix B: Class Reference

#### PasswordEncoder

- **Purpose:** Create and check stored password values.
- **Methods:** `encode(CharSequence)`, `matches(CharSequence, String)`, `upgradeEncoding(String)`.
- **Relationships:** Used by `DaoAuthenticationProvider`; implemented by every encoder below.
- **Usage:** One bean in `PasswordConfig`.

#### PasswordEncoderFactories

- **Purpose:** Creates the standard `DelegatingPasswordEncoder`.
- **Methods:** `createDelegatingPasswordEncoder()`.
- **Relationships:** Fills the map with all ids of Chapter 7; `bcrypt` for encode.
- **Usage:** The body of our `passwordEncoder()` bean.

#### DelegatingPasswordEncoder

- **Purpose:** Routes to an encoder by the `{id}` prefix.
- **Methods:** Constructor `(String idForEncode, Map<String, PasswordEncoder>)`; `setDefaultPasswordEncoderForMatches`.
- **Relationships:** Wraps `BCryptPasswordEncoder`, `NoOpPasswordEncoder` and the others.
- **Usage:** Exercises 4 and 6 build one by hand.

#### BCryptPasswordEncoder

- **Purpose:** BCrypt with a random salt and a configurable cost (4 to 31, default 10).
- **Methods:** Constructors with strength, version and `SecureRandom`; `upgradeEncoding` reports lower costs.
- **Relationships:** The default delegate of `DelegatingPasswordEncoder`.
- **Usage:** Checks alice, bob and carol; hashes dave.

#### NoOpPasswordEncoder

- **Purpose:** Compares plain text. Deprecated as a warning, not for removal.
- **Methods:** `getInstance()`.
- **Relationships:** Registered under `noop`.
- **Usage:** dave's legacy value, once.

#### Argon2PasswordEncoder, SCryptPasswordEncoder, Pbkdf2PasswordEncoder

- **Purpose:** Alternative password hashing functions.
- **Methods:** `defaultsForSpringSecurity_v5_8()` on each.
- **Relationships:** Registered under `argon2`, `scrypt`, `pbkdf2`; Argon2 and scrypt need Bouncy Castle.
- **Usage:** Exercise 6.

#### UserDetailsPasswordService

- **Purpose:** Save a new password hash for a user.
- **Methods:** `updatePassword(UserDetails, String)`.
- **Relationships:** Called by `DaoAuthenticationProvider`; implemented by `InMemoryUserDetailsManager` and `JdbcUserDetailsManager`.
- **Usage:** dave's upgrade.

#### DaoAuthenticationProvider

- **Purpose:** Password login against a `UserDetailsService`.
- **Methods:** `setPasswordEncoder`, `setUserDetailsPasswordService`, `setCompromisedPasswordChecker`.
- **Relationships:** Built by `InitializeUserDetailsBeanManagerConfigurer`; called by `ProviderManager`.
- **Usage:** Figure 9.2.

#### InMemoryUserDetailsManager

- **Purpose:** The user store of 01.03, now holding hashes.
- **Methods:** `loadUserByUsername`, `userExists`, `updatePassword`.
- **Relationships:** `UserDetailsManager` and `UserDetailsPasswordService`.
- **Usage:** Created in `UserConfig`.

#### InitializeUserDetailsBeanManagerConfigurer

- **Purpose:** Builds the `DaoAuthenticationProvider` from beans.
- **Methods:** Internal.
- **Relationships:** Looks for one `UserDetailsService`, one `PasswordEncoder`, one `UserDetailsPasswordService`.
- **Usage:** Connects our two beans without any code of ours.
