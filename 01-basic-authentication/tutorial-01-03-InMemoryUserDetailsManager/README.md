# 01.03 - InMemoryUserDetailsManager

**Spring Security From Beginner To Architect** · Module 01 Basic Authentication · Step 3 of 15

Several users with their own roles, defined in code. How Spring Security loads a user, what a UserDetails holds, and why Spring Boot steps aside as soon as you declare your own user store.

| Material | Where |
|---|---|
| Full guide (PDF, English) | [pdf/tutorial-01-03-guide.pdf](pdf/tutorial-01-03-guide.pdf) |
| Full guide (PDF, Turkish) | [pdf/tutorial-01-03-guide-tr.pdf](pdf/tutorial-01-03-guide-tr.pdf) |
| Postman | [postman/collection.json](postman/collection.json), [postman/environment.json](postman/environment.json) |
| Extra docs | [docs/](docs/) |

Quick start (users `alice` / `alice-password`, `bob` / `bob-password`, `carol` / `carol-password` (disabled)):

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

### The report nobody can read

The bookshop from 01.02 now has access rules. Alice from customer support logs in and works with the back office; when she tries the sales report she gets `403 Forbidden`, exactly as intended.

There is only one problem. Bob, the shop manager, cannot read the report either. The rule `hasRole("ADMIN")` is in place, but nobody has the role `ADMIN`. The three lines `spring.security.user.*` in `application.properties` describe exactly *one* user, and that user is Alice. There is no way to add a second line for Bob.

Two more requests arrive the same week. Carol, a temporary support worker, finishes her contract on Friday. Her account must stop working at once, but the team wants to keep it, so that her past actions stay traceable. And the developers want an administrator page that shows which users exist and which roles they have, without ever showing a password.

All three requests have the same root: the application needs a real **user store**, with several users, each with their own roles and their own status.

### Why the problem exists

Spring Security does not care *where* users live. When somebody logs in, it asks one question: "give me the user with this name". That question is the interface `UserDetailsService`, with one method, `loadUserByUsername`. The answer is a `UserDetails`: a user name, a stored password, a list of authorities and four account flags. Everything else (comparing passwords, checking flags, building the `Authentication`) is done by Spring Security itself.

Because of that split, the user store can be swapped without touching the login logic. `InMemoryUserDetailsManager` keeps users in a map, `JdbcUserDetailsManager` in tables, an LDAP store in a directory. They all answer the same question with the same kind of object. Learning the in-memory store first means learning the contract without a database in the way.

> **An everyday analogy**
>
> The guard at the door (the login) does not keep a list of employees. When somebody shows a badge, the guard calls HR: "do we have somebody called Bob, and is his badge still valid?" HR can keep its list in a drawer, a spreadsheet or a database; the guard asks the same question every time. In Spring Security the guard is `DaoAuthenticationProvider` and HR is the `UserDetailsService`.

### What happens if we ignore it

- **Shared accounts.** With one user, everybody logs in as the same person. Nobody can tell who did what, and one leaked password opens everything.
- **Rules nobody can satisfy.** An `ADMIN` rule without an `ADMIN` user is a locked door without a key; teams then "solve" it by weakening the rule.
- **Leavers keep access.** Without a way to switch one account off, the only options are to change the shared password or to keep the leaver's access.
- **Leaking user data.** An admin page that returns the stored user object returns its password too.

### Real-world examples

- **Internal tool for a small team.** Three support engineers and one team lead need different access to a diagnostics service. The set of people changes once a year.
- **Technical accounts.** A monitoring system calls the actuator endpoints of a service with its own account, separate from human users.
- **Demos, prototypes and tests.** A product demo needs a "customer" and an "admin" login that work on every laptop without a database.
- **Leaving employee.** An account must be switched off immediately, without deleting it, so that its history stays readable. That is what the *enabled* flag is for.

### Common use cases

- Several users with different roles during development, before the real user store exists.
- A fixed set of technical accounts in a small service.
- Integration tests that need known users with known roles.
- Learning the `UserDetails` contract that every other user store also implements.

### When NOT to use what we build here

> **Not a user database**
>
> Users in memory disappear on every restart, every instance of the application has its own copy, and adding or changing a user means changing code and redeploying. Do not use it for customers, employees or anything that self-registers. Module 02 moves users to a database, modules 08 to 10 to an identity provider.

The passwords in this tutorial are still plain text, marked with `{noop}`. That is acceptable only while learning; tutorial 01.04 replaces them with BCrypt hashes.

> **The question for this tutorial**
>
> Carol's password is still correct after Friday. How can the application refuse a correct password, and what does the client see: 401, 403, or something else?

## 2. What We Are Building

### Learning objectives

After this tutorial you will be able to:

1. Explain the one question Spring Security asks a user store (`UserDetailsService`), and why the store never checks passwords itself.
2. Build users with `User.withUsername(...)`, with roles, authorities and account flags, and declare them in an `InMemoryUserDetailsManager` bean.
3. Prove that Spring Boot backs off: `spring.security.user.*` is ignored once your own user store exists.
4. Predict what each account flag does to a login, which exception it causes and why the answer is always 401.
5. Explain why an unknown user name looks exactly like a wrong password.
6. Use the store as a `UserDetailsManager`: create, update, delete users and change passwords, including the traps of `changePassword`.
7. Test a user store with plain unit tests and the behaviour matrix with integration tests.

### Actors

| User | Password | Roles | Flags | Purpose |
| --- | --- | --- | --- | --- |
| `alice` | `alice-password` | USER | all true | the normal user of 01.02 |
| `bob` | `bob-password` | USER, ADMIN | all true | the first administrator of the series |
| `carol` | `carol-password` | USER | `disabled(true)` | an account that exists but may not log in |

| Other caller | Credentials | In the story |
| --- | --- | --- |
| Anonymous visitor | none | Anyone without a login. |
| mallory | `mallory` / anything | Somebody guessing user names. No such user exists. |
| Wrong password | `bob` / `wrong` | A typo, or somebody guessing Bob's password. |

### Endpoints

| Method | Path | Who may call it | Returns |
| --- | --- | --- | --- |
| GET | `/api/public/whoami` | Everybody, even without a login | Who the application thinks you are |
| GET | `/api/hello` | Anybody who is logged in | A greeting |
| GET | `/api/user/profile` | Role `USER` | A profile message |
| GET | `/api/admin/report` | Role `ADMIN` | The sales report |
| GET | `/api/admin/users/{name}` | Role `ADMIN` | **New:** what the store holds about one user, without the password |

The rules are exactly those of 01.02. Only the users change, and one admin endpoint is added.

### Expected behaviour, in plain words

- Bob logs in and finally reads the sales report. Alice still gets 403 there.
- Carol's correct password is refused everywhere, even on the public page: 401, exactly like a wrong password.
- An unknown user name gets the same answer as a wrong password.
- User names are case-insensitive in this store; passwords are not.
- Bob can look up any user and see their roles and status, but never a password.
- The old `spring.security.user.*` properties no longer do anything.

### Where this tutorial sits

|  | Tutorial | What it adds |
| --- | --- | --- |
| Previous | 01.02 Authentication vs Authorization | One user from properties, access rules, 401 versus 403. |
| **This** | **01.03 InMemoryUserDetailsManager** | **Several users in code, account flags, the user store contract.** |
| Next | 01.04 PasswordEncoder | BCrypt hashes instead of plain-text `{noop}` passwords. |

### The reader's view

```mermaid
flowchart TB
    subgraph YOU ["What you do"]
        A["Log in as alice, bob, carol<br/>or somebody unknown"]
    end
    subgraph APP ["What the application asks"]
        Q0{"Does this user exist?"}
        Q1{"Is the account active?"}
        Q2{"Is the password right?"}
        Q3{"Does the role fit the page?"}
    end
    subgraph SEE ["What you see"]
        R401["401<br/>log in first"]
        R403["403<br/>known, but not allowed"]
        R200["200<br/>the data"]
    end
    A --> Q0
    Q0 -- "no" --> R401
    Q0 -- "yes" --> Q1
    Q1 -- "no: carol" --> R401
    Q1 -- "yes" --> Q2
    Q2 -- "no" --> R401
    Q2 -- "yes" --> Q3
    Q3 -- "yes: bob on the report" --> R200
    Q3 -- "no: alice on the report" --> R403
```

*Figure 2.1 - Reader perspective. Three of the four questions are about the user store, and all of them end in 401.*

Read the diagram from the top. The new questions of this tutorial are the first two: whether the user exists, and whether the account is active. Both are answered by the user store before the password is even compared.

### High-level architecture

```mermaid
flowchart TB
    Client["Client<br/>curl, Postman, browser"] -->|HTTP| Tomcat["Embedded Tomcat"]
    Tomcat --> FCP["FilterChainProxy"]
    FCP --> AUTHN["Authentication filters<br/>Basic, form login"]
    AUTHN --> PM["ProviderManager"]
    PM --> DAO["DaoAuthenticationProvider"]
    DAO -. "loadUserByUsername" .-> IM["InMemoryUserDetailsManager<br/>alice, bob, carol"]
    UC["UserConfig<br/>@Bean"] -. "creates" .-> IM
    AUTHN --> AUTHZ["AuthorizationFilter<br/>rules of SecurityConfig"]
    AUTHZ -->|granted| DS["DispatcherServlet"]
    DS --> AC["AccessController"]
    DS --> AUC["AdminUserController"]
    AUC -. "userExists, loadUserByUsername" .-> IM
```

*Figure 2.2 - Architecture. The user store is used twice: by the login (through DaoAuthenticationProvider) and by the admin endpoint.*

The user store is used twice: by the login, and by the new admin endpoint. Chapter 9 shows how the login finds it without any wiring code.

## 3. See the Final Result First

This is what the finished application does. You will run the same commands in Chapter 5; for now, read the answers.

### What succeeds

```bash
# Bob: both roles plus the password factor
curl -u bob:bob-password http://localhost:8080/api/public/whoami
{"name":"bob","authenticated":true,
 "authorities":["FACTOR_PASSWORD","ROLE_ADMIN","ROLE_USER"],"type":"UsernamePasswordAuthenticationToken"}

# Bob opens the sales report: the cell that was empty in 01.02
curl -i -u bob:bob-password http://localhost:8080/api/admin/report
HTTP/1.1 200
{"message":"Admin report: 42 new orders today."}

# Bob looks up Carol: roles and status, no password
curl -u bob:bob-password http://localhost:8080/api/admin/users/carol
{"username":"carol","authorities":["ROLE_USER"],"enabled":false,
 "accountNonLocked":true,"accountNonExpired":true,"credentialsNonExpired":true}

# ALICE in capitals: accepted, the principal keeps the stored name
curl -u ALICE:alice-password http://localhost:8080/api/public/whoami
{"name":"alice", ...}
```

### What is rejected

```bash
# Carol, correct password, public page
curl -i -u carol:carol-password http://localhost:8080/api/public/whoami
HTTP/1.1 401
WWW-Authenticate: Basic realm="Realm", charset="UTF-8"

# Somebody who does not exist
curl -i -u mallory:secret http://localhost:8080/api/hello
HTTP/1.1 401

# Alice on the report, and on the user store
curl -i -u alice:alice-password http://localhost:8080/api/admin/report
HTTP/1.1 403
curl -i -u alice:alice-password http://localhost:8080/api/admin/users/bob
HTTP/1.1 403

# Bob looks up somebody who does not exist
curl -i -u bob:bob-password http://localhost:8080/api/admin/users/mallory
HTTP/1.1 404
```

### What the log says

```text
AUTHENTICATION failure: user=carol reason=DisabledException
AUTHENTICATION failure: user=mallory reason=BadCredentialsException
AUTHENTICATION success: user=bob authorities=[ROLE_ADMIN, ROLE_USER, FactorGrantedAuthority [authority=FACTOR_PASSWORD, ...]]
```

The client sees the same 401 for Carol and for mallory. Only the server log tells them apart: Carol is *disabled*, mallory has *bad credentials*. Keeping the difference out of the response is deliberate.

### The whole picture

| Endpoint | Rule | Anonymous | alice | bob | carol | Wrong password |
| --- | --- | --- | --- | --- | --- | --- |
| `GET /api/public/whoami` | `permitAll()` | 200 | 200 | 200 | 401 | 401 |
| `GET /api/hello` | `authenticated()` | 401 | 200 | 200 | 401 | 401 |
| `GET /api/user/profile` | `hasRole("USER")` | 401 | 200 | 200 | 401 | 401 |
| `GET /api/admin/report` | `hasRole("ADMIN")` | 401 | 403 | **200** | 401 | 401 |
| `GET /api/admin/users/{name}` | `hasRole("ADMIN")` | 401 | 403 | **200 / 404** | 401 | 401 |

Compare with 01.02: the rules did not change at all. The *bob* column is new, and it fills the admin cells with 200 because bob holds `ROLE_ADMIN`. The *carol* column looks exactly like *wrong password*: her login fails in the authentication step, even though her password is correct.

> **Checkpoint #1**
>
> **Question.** Carol's password is correct, yet she gets 401 even on `/api/public/whoami`, a page open to everybody. Why is the public page no help to her?
>
> **Answer.** Because her login fails before any access rule is consulted. A request that sends credentials is authenticated first; if that fails, the request ends with 401 whatever the page's rule says. An open page accepts callers *without* a login, not callers whose login was refused.

## Part 2 · Build

Build the application in small steps, see progress after each one, and check every row of the behaviour matrix.

## 4. Project Setup

The project starts from the end state of 01.02 and adds no dependency. Everything new lives in `spring-security-core`, which the security starter already brings.

### Technology stack

| Technology | Version | Role in this tutorial |
| --- | --- | --- |
| Java | 21 | Language. |
| Spring Boot | 4.2 | Its user auto-configuration is what backs off in this tutorial. |
| Spring Security | 7.x (managed by Boot) | `UserDetailsService`, `User`, `InMemoryUserDetailsManager`, `DaoAuthenticationProvider`. |
| springdoc-openapi | 3.2.1 | Swagger UI. |
| Maven wrapper | 3.9 | Build. |

### Dependencies

| Dependency | What it adds | Why we need it |
| --- | --- | --- |
| `spring-boot-starter-webmvc` | Spring MVC, Tomcat, Jackson | The REST endpoints. |
| `spring-boot-starter-security` | Spring Security and Boot's security auto-configuration | Login, rules, and the user store classes of this tutorial. |
| `springdoc-openapi-starter-webmvc-ui` | Swagger UI | Trying the API with three users (Chapter 10). |
| `spring-boot-starter-webmvc-test` | JUnit 5, AssertJ, MockMvc | Unit and integration tests (Chapter 13). |

### Configuration

```properties
spring.application.name=tutorial-01-03-in-memory-user-details-manager
# USERS: no spring.security.user.* any more.
# The users alice, bob and carol are defined in code, in config/UserConfig.java.
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.api-docs.path=/v3/api-docs
logging.level.com.snncoding.security.inmemory.events=INFO
```

### Folder structure

```text
tutorial-01-03-InMemoryUserDetailsManager/
├── README.md                       this guide in Markdown (same chapters)
├── pom.xml                         same dependencies as 01.02
├── mvnw, mvnw.cmd, .mvn/           Maven wrapper
├── Dockerfile                      runtime image for the packaged jar
├── docker-compose.yml              runs the image on port 8080
├── postman/
│   ├── collection.json             10 requests: three users, five endpoints
│   └── environment.json            baseUrl and the three users
├── docs/
│   ├── architecture.md             users, components, rule table
│   ├── request-flow.md             sequence diagrams for bob, carol, mallory
│   ├── annotations.md              annotations and User builder methods
│   └── interview-questions.md      questions with answers
├── database/schema/README.md       no database in this step
├── docx/
│   ├── tutorial-01-03-guide.docx   this guide
│   └── tutorial-01-03-guide-tr.docx this guide in Turkish
└── src/
    ├── main/java/com/snncoding/security/inmemory/
    │   ├── InMemoryUserDetailsManagerApplication.java
    │   ├── config/
    │   │   ├── UserConfig.java              NEW: the three users
    │   │   ├── SecurityConfig.java          authorization rules (as 01.02)
    │   │   └── OpenApiConfig.java
    │   ├── events/
    │   │   ├── SecurityEventsConfig.java
    │   │   └── SecurityEventLogger.java     logs the failure reason
    │   └── web/
    │       ├── AccessController.java        four access levels (as 01.02)
    │       ├── AdminUserController.java     NEW: reads the user store
    │       └── dto/
    │           ├── CallerResponse.java
    │           ├── MessageResponse.java
    │           └── UserSummaryResponse.java NEW
    ├── main/resources/
    │   └── application.properties           no spring.security.user.* any more
    └── test/java/com/snncoding/security/inmemory/
        ├── BasicAuth.java                   alice(), bob(), carol()
        ├── InMemoryUsersTests.java
        ├── SpringBootBacksOffTests.java
        ├── users/
        │   ├── UserBuilderTests.java                 unit tests
        │   └── InMemoryUserDetailsManagerTests.java  unit tests
        └── web/
            ├── AccessMatrixTests.java
            ├── SecurityEventsTests.java
            └── RealServerStatusCodeTests.java
```

| Folder / package | Purpose |
| --- | --- |
| `inmemory` (root) | The application class. |
| `config` | Configuration. `UserConfig` answers "who exists?", `SecurityConfig` answers "who may do what?". Keeping them in two classes mirrors the two phases of 01.02. |
| `events` | Observing security decisions, unchanged from 01.02. Now it shows *why* a login failed. |
| `web`, `web/dto` | Controllers and JSON records. `AdminUserController` depends on the `UserDetailsManager` interface only. |
| `src/test/java/.../users` | Plain unit tests: no Spring context, each test builds its own objects. |
| `src/test/java/.../web` | Integration tests through the security filters. |

> **What changed compared to 01.02**
>
> New: `UserConfig`, `AdminUserController`, `UserSummaryResponse`, the unit tests in `users`. Removed: the three `spring.security.user.*` lines. Unchanged: `pom.xml`, `SecurityConfig` rules, `AccessController`, the event logger.

## 5. Step-by-Step Implementation

We build the project in ten small steps. Steps 1 to 3 move the users from properties into code, steps 4 to 6 observe the result from outside, steps 7 and 8 use the store as a `UserDetailsManager`, and steps 9 and 10 add documentation and tests.

### Step 1 · Create the project

- **Goal:** A Spring Boot 4.2 project with web, security and Swagger: the end state of 01.02 under a new name.
- **Why it matters:** The tutorial changes only the user store, so it starts from the working end state of 01.02.
- **Files created:** `pom.xml`, Maven wrapper, `InMemoryUserDetailsManagerApplication.java`, and copies of `SecurityConfig`, `OpenApiConfig`, the `events` package, `AccessController` and its DTOs.
- **Files changed:** none

#### Code

Generate the project at [start.spring.io](https://start.spring.io): Maven, Java 21, Spring Boot 4.2.0, group `com.snncoding.security`, artifact `tutorial-01-03-in-memory-user-details-manager`, package `com.snncoding.security.inmemory`, dependencies *Spring Web* and *Spring Security*, then add springdoc. The dependency list is identical to 01.02:

```xml
<dependencies>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-webmvc</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-security</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springdoc</groupId>
        <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
        <version>${springdoc.version}</version>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-webmvc-test</artifactId>
        <scope>test</scope>
    </dependency>
</dependencies>
```

#### Explanation

`InMemoryUserDetailsManager`, `User` and `UserDetailsManager` all live in `spring-security-core`, which the security starter already brings. No new dependency is needed to define users in code.

#### Expected result

`./mvnw spring-boot:run` starts, and the endpoints of 01.02 behave as before.

#### Verification

```bash
./mvnw spring-boot:run
curl -i -u alice:alice-password http://localhost:8080/api/user/profile   # 200, as in 01.02
```

#### Common mistakes

- Adding a database driver "because users need a database". Not yet: this step deliberately keeps users in memory so that only the `UserDetails` contract is new.

### Step 2 · Remove the user from application.properties

- **Goal:** Stop describing users in properties.
- **Why it matters:** Properties can describe one user only; they must go before users move into code.
- **Files created:** none
- **Files changed:** `application.properties`

#### Code

```properties
spring.application.name=tutorial-01-03-in-memory-user-details-manager

# USERS: no spring.security.user.* any more.
# The users alice, bob and carol are defined in code, in config/UserConfig.java.

springdoc.swagger-ui.path=/swagger-ui.html
springdoc.api-docs.path=/v3/api-docs
logging.level.com.snncoding.security.inmemory.events=INFO
```

#### Explanation

Properties can describe one user and nothing more: one name, one password, one list of roles, no flags. The three lines are removed so that nobody believes they still matter. Step 4 shows that they would be ignored anyway.

> **Do not start the application yet**
>
> Without the properties and without our own bean, Spring Boot falls back to the behaviour of 01.01: a user called `user` with a generated password. Step 3 adds the bean.

#### Expected result

The properties file contains no user any more.

#### Verification

Search `application.properties` for `spring.security.user`: no match. Do not start yet (see the warning above).

### Step 3 · Define the users in code

- **Goal:** Three users with their own passwords, roles and flags, in one bean.
- **Why it matters:** One bean replaces the single property user with three users, each with their own roles and status.
- **Files created:** `config/UserConfig.java`
- **Files changed:** none

#### Code

```java
@Configuration
public class UserConfig {

    @Bean
    InMemoryUserDetailsManager userDetailsService() {
        // A normal user: may call /api/user/**, gets 403 on /api/admin/**.
        UserDetails alice = User.withUsername("alice")
                .password("{noop}alice-password")
                .roles("USER")
                .build();

        // An administrator: the first user in this series who can reach /api/admin/**.
        UserDetails bob = User.withUsername("bob")
                .password("{noop}bob-password")
                .roles("USER", "ADMIN")
                .build();

        // A disabled account: the password is correct, but the login is refused (401).
        UserDetails carol = User.withUsername("carol")
                .password("{noop}carol-password")
                .roles("USER")
                .disabled(true)
                .build();

        return new InMemoryUserDetailsManager(alice, bob, carol);
    }
}
```

#### Explanation

| Line | Meaning |
| --- | --- |
| `@Bean InMemoryUserDetailsManager userDetailsService()` | Registers the user store as a bean. Its type implements `UserDetailsService`, which is all Spring Security and Spring Boot look for. |
| `User.withUsername("alice")` | Starts the builder with the login name. |
| `.password("{noop}alice-password")` | The *stored* password. The prefix tells the `DelegatingPasswordEncoder` to compare plain text. Without a prefix the login fails (01.04 explains why). |
| `.roles("USER", "ADMIN")` | Stores `ROLE_USER` and `ROLE_ADMIN`. The rules of `SecurityConfig` check exactly these. |
| `.disabled(true)` | Sets `isEnabled()` to `false`. carol exists, but every login attempt fails. |
| `new InMemoryUserDetailsManager(alice, bob, carol)` | Copies the three users into its internal map, keyed by lower-case user name. |

The method returns the concrete type `InMemoryUserDetailsManager` rather than `UserDetailsService`. That way the same bean can also be injected as a `UserDetailsManager` (step 7).

#### Expected result

The application starts without a "generated security password" line, and alice, bob and carol exist.

#### Verification

```bash
./mvnw spring-boot:run          # no "generated security password" line
curl -i -u bob:bob-password http://localhost:8080/api/hello     # 200
curl -i -u carol:carol-password http://localhost:8080/api/hello # 401
```

#### Common mistakes

- `User.withDefaultPasswordEncoder()`. It hashes the password at startup and looks convenient, but it is deprecated and only meant for demos: the plain-text password is still in the source code.
- Defining two `UserDetailsService` beans. Spring Security cannot decide which one the login should use: it logs a warning and builds no `DaoAuthenticationProvider` from either of them, so password logins stop working.
- Forgetting `.build()`, or passing the builder instead of the built user.

### Step 4 · Watch Spring Boot back off

- **Goal:** See that our bean replaces Spring Boot's user completely.
- **Why it matters:** If the old user silently stayed active, it would be a back door nobody knows about.
- **Files created:** none
- **Files changed:** none

#### Code

```bash
# 01.01: "Using generated security password: ..." in the log. Now: no such line.
./mvnw spring-boot:run

# Even when the properties are set, the user is not created:
./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.security.user.name=ghost --spring.security.user.password=ghost-password"
curl -i -u ghost:ghost-password http://localhost:8080/api/hello
HTTP/1.1 401
```

#### Explanation

1. `UserDetailsServiceAutoConfiguration` is guarded by `@ConditionalOnMissingBean` for `UserDetailsService`, `AuthenticationProvider` and `AuthenticationManager`.
2. Auto-configurations are evaluated after the application's own beans are known. Our `InMemoryUserDetailsManager` is a `UserDetailsService`, so the condition fails.
3. The auto-configuration is skipped: no generated password, no user from properties. `spring.security.user.*` is still bound to `SecurityProperties`, but no code reads it.

> **See it in the condition report**
>
> Start with `--debug` and search the report for `UserDetailsServiceAutoConfiguration`. It appears under *Negative matches*: `@ConditionalOnMissingBean ... found beans of type 'org.springframework.security.core.userdetails.UserDetailsService' userDetailsService`.

#### Expected result

No generated password, and properties users are ignored.

#### Verification

The `ghost` login above answers 401, and the test `SpringBootBacksOffTests` checks that no user called `user` exists.

#### Common mistakes

- Keeping `spring.security.user.*` next to a custom user store and believing both users exist. Only the bean counts. The test `SpringBootBacksOffTests` proves it.

### Step 5 · Log in as each user

- **Goal:** Fill the behaviour matrix of Chapter 6 by hand.
- **Why it matters:** Logging in as each user fills the behaviour matrix by hand and shows where roles come from.
- **Files created:** none
- **Files changed:** none

#### Code

```bash
# bob: both roles plus the password factor
curl -u bob:bob-password http://localhost:8080/api/public/whoami
{"name":"bob","authenticated":true,
 "authorities":["FACTOR_PASSWORD","ROLE_ADMIN","ROLE_USER"],"type":"UsernamePasswordAuthenticationToken"}

# bob on the admin report: the empty cell of 01.02
curl -i -u bob:bob-password http://localhost:8080/api/admin/report
HTTP/1.1 200
{"message":"Admin report: 42 new orders today."}

# alice on the admin report: unchanged
curl -i -u alice:alice-password http://localhost:8080/api/admin/report
HTTP/1.1 403

# user name in capitals: accepted, the principal keeps the stored name
curl -u ALICE:alice-password http://localhost:8080/api/public/whoami
{"name":"alice", ...}

# password in capitals: refused
curl -i -u alice:ALICE-PASSWORD http://localhost:8080/api/public/whoami
HTTP/1.1 401
```

#### Explanation

1. The authorization rules are exactly those of 01.02. bob gets in because his `UserDetails` carries `ROLE_ADMIN`, which `DaoAuthenticationProvider` copied into his `Authentication`.
2. The user store lower-cases user names when it stores and when it looks them up. `ALICE` therefore finds alice, and the `Authentication` holds the stored name `alice`.
3. Passwords are never normalised. `ALICE-PASSWORD` is simply wrong.

> **Case-insensitivity is a property of this store**
>
> `JdbcUserDetailsManager` passes the name to SQL, so the result depends on the database collation. Do not rely on either behaviour; normalise user names when users are created (module 02).

#### Expected result

Bob gets 200 on the report, Alice 403. `ALICE` logs in as `alice`; `ALICE-PASSWORD` is refused.

#### Verification

Compare each answer with rows 2 to 9 of the behaviour matrix in Chapter 6.

#### Common mistakes

- Expecting 403 for the wrong password because the page is an admin page. A failed login is always 401.
- Relying on case-insensitive user names. It is a property of this store, not of Spring Security.

> **Checkpoint #2**
>
> **Question.** Bob's rules did not change since 01.02. Where did his access to the report come from?
>
> **Answer.** From the user store. `roles("USER", "ADMIN")` stored `ROLE_ADMIN` in his `UserDetails`, and `DaoAuthenticationProvider` copied the authorities into his `Authentication` after the login. The rule `hasRole("ADMIN")` only reads them. Authorization data lives with the user, the rules live in `SecurityConfig`.

### Step 6 · Disable an account

- **Goal:** See that a stored user with a correct password can still be refused, and find out why from the log.
- **Why it matters:** Switching an account off without deleting it is how leavers and suspicious accounts are handled.
- **Files created:** none
- **Files changed:** none

#### Code

```bash
curl -i -u carol:carol-password http://localhost:8080/api/hello
HTTP/1.1 401
WWW-Authenticate: Basic realm="Realm", charset="UTF-8"

curl -i -u carol:wrong http://localhost:8080/api/hello
HTTP/1.1 401

curl -i -u mallory:secret http://localhost:8080/api/hello
HTTP/1.1 401
```

#### Expected outcome (log)

```text
AUTHENTICATION failure: user=carol reason=DisabledException
AUTHENTICATION failure: user=carol reason=DisabledException
AUTHENTICATION failure: user=mallory reason=BadCredentialsException
```

#### Explanation

1. All three requests look identical to the client: 401 with `WWW-Authenticate`. Only the server log tells them apart.
2. For carol, `DaoAuthenticationProvider` runs its *pre-authentication checks* (locked, disabled, account expired) **before** it compares the password. That is why `carol:wrong` also ends in `DisabledException`.
3. For mallory, `loadUserByUsername` throws `UsernameNotFoundException`, which the provider turns into `BadCredentialsException`. An unknown user is indistinguishable from a wrong password.

> **The status code stays 401 on purpose**
>
> A disabled account is an authentication failure: Spring Security refuses to accept the identity. Authorization never runs, so 403 would be wrong. If clients need to know *why*, a custom entry point can add a reason (01.12), at the price of revealing that the account exists.

#### Expected result

All three requests get 401. The log names the reason: `DisabledException` for carol, `BadCredentialsException` for mallory.

#### Verification

Watch the log while you run the three commands: two `DisabledException` lines and one `BadCredentialsException`. The test `theAccountFlagsAreCheckedBeforeThePassword` proves the order.

#### Common mistakes

- Deleting a user to block them. The account and its history disappear; with a flag the account can be switched on again.
- Returning different messages for "unknown user" and "wrong password" in a custom handler. That re-opens user name enumeration.

> **Checkpoint #3**
>
> **Question.** `carol:wrong` produces `DisabledException`, not `BadCredentialsException`. What does that tell you about the order of the checks?
>
> **Answer.** The account flags locked, disabled and account-expired are checked *before* the password is compared. A disabled account is refused even when the password is wrong, so the password comparison never happens. Only the credentials-expired flag is checked after the password.

### Step 7 · Read the user store as an administrator

- **Goal:** An admin endpoint that shows what the store holds about a user, without the password.
- **Why it matters:** Administrators need to see users and their status, and the store is an ordinary bean you can inject.
- **Files created:** `web/AdminUserController.java`, `web/dto/UserSummaryResponse.java`
- **Files changed:** none

#### Code

```java
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final UserDetailsManager userDetailsManager;

    public AdminUserController(UserDetailsManager userDetailsManager) {
        this.userDetailsManager = userDetailsManager;
    }

    @GetMapping("/{username}")
    public ResponseEntity<UserSummaryResponse> findUser(@PathVariable String username) {
        if (!userDetailsManager.userExists(username)) {
            return ResponseEntity.notFound().build();
        }
        UserDetails user = userDetailsManager.loadUserByUsername(username);
        return ResponseEntity.ok(new UserSummaryResponse(
                user.getUsername(),
                user.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList(),
                user.isEnabled(), user.isAccountNonLocked(),
                user.isAccountNonExpired(), user.isCredentialsNonExpired()));
    }
}
```

```bash
curl -u bob:bob-password http://localhost:8080/api/admin/users/carol
{"username":"carol","authorities":["ROLE_USER"],"enabled":false,
 "accountNonLocked":true,"accountNonExpired":true,"credentialsNonExpired":true}

curl -i -u bob:bob-password http://localhost:8080/api/admin/users/mallory
HTTP/1.1 404
```

#### Explanation

The endpoint makes the content of the store visible and shows that the store is an ordinary bean you can inject. No new authorization rule is needed: the path starts with `/api/admin/`, so the existing `hasRole("ADMIN")` rule protects it. The controller depends on the *interface* `UserDetailsManager`; when users move to a database, only `UserConfig` changes.

> **Why userExists comes first**
>
> Without the check, `loadUserByUsername("mallory")` throws `UsernameNotFoundException`. That class extends `AuthenticationException`. When it escapes the controller, `ExceptionTranslationFilter` finds it in the cause chain, treats it as a failed login and answers **401** with `WWW-Authenticate`: bob, perfectly authenticated, is asked to log in again. Never let authentication exceptions escape business code.

#### Expected result

Bob sees Carol's roles and flags, never a password; an unknown name gives 404; Alice gets 403.

#### Verification

```bash
curl -i -u alice:alice-password http://localhost:8080/api/admin/users/bob   # 403: the existing admin rule protects it
```

#### Common mistakes

- Returning the `UserDetails` object directly. Jackson would serialise `getPassword()`: the stored password, or later its hash, ends up in the response.

### Step 8 · Change users at runtime with UserDetailsManager

- **Goal:** Learn the write operations of the store, in plain unit tests without Spring.
- **Why it matters:** Registration, password reset and account locking in later modules use exactly these methods.
- **Files created:** `users/InMemoryUserDetailsManagerTests.java`
- **Files changed:** none

#### Code

```java
InMemoryUserDetailsManager manager = new InMemoryUserDetailsManager(
        User.withUsername("alice").password("{noop}alice-password").roles("USER").build());

manager.createUser(User.withUsername("dave").password("{noop}dave-password").roles("USER").build());
manager.userExists("dave");              // true
manager.createUser(alice again);         // IllegalArgumentException: user exists
manager.updateUser(alice with ADMIN);    // replaces the stored user
manager.deleteUser("dave");              // removed
manager.changePassword("old", "{noop}new"); // changes the CURRENT user's password
```

#### Explanation

These methods are the API that registration (02.09), password reset (02.10) and account locking (12.06) will use, with a database behind them. Two details deserve attention:

- **`changePassword` has no user name parameter.** It changes the password of the user in the `SecurityContextHolder`. Without a logged-in user it throws `AccessDeniedException`.
- **The old password is not checked by default.** Only when an `AuthenticationManager` is set with `setAuthenticationManager(...)` does the manager re-authenticate with the old password first. The test `withoutAnAuthenticationManagerTheOldPasswordIsNotChecked` proves it.

> **Why no POST endpoint here**
>
> A REST endpoint that creates users would be a `POST`, and since 01.01 we know that a `POST` needs a CSRF token. CSRF for APIs is a topic of its own (03.10, module 15), and changes in memory vanish on restart anyway. The unit tests show the API without that noise.

#### Expected result

Users can be created, updated, deleted and given a new password at runtime, in memory.

#### Verification

```bash
./mvnw test -Dtest=InMemoryUserDetailsManagerTests   # 11 tests, no failures
```

#### Common mistakes

- Calling `changePassword` for another user: it always changes the password of the user in the security context.
- Assuming the old password is checked. It is not, unless an `AuthenticationManager` is set.

### Step 9 · Document the API with Swagger

- **Goal:** Swagger UI lists the three users and documents 200, 401, 403 and 404 for the new endpoint.
- **Why it matters:** Swagger UI with three users is the quickest way to see the matrix in a browser.
- **Files created:** none
- **Files changed:** `config/OpenApiConfig.java`; `@Tag`, `@Operation`, `@ApiResponse` on `AdminUserController`.

#### Code

```java
@GetMapping("/{username}")
@Operation(summary = "Shows what the user store holds about one user",
        description = "Rule: hasRole('ADMIN'). The password is never returned. Try alice, bob and carol.")
@ApiResponse(responseCode = "200", description = "User found")
@ApiResponse(responseCode = "401", description = "Not authenticated")
@ApiResponse(responseCode = "403", description = "Authenticated, but without ROLE_ADMIN")
@ApiResponse(responseCode = "404", description = "No such user")
public ResponseEntity<UserSummaryResponse> findUser(@PathVariable String username) { ... }
```

#### Explanation

The 404 is a business answer ("no such user"), the 401 and 403 are security answers. Documenting them separately tells API consumers which ones they can fix themselves.

#### Expected result

The new endpoint documents 200, 401, 403 and 404 separately.

#### Verification

Open `/swagger-ui.html`, authorize as `bob`, execute `GET /api/admin/users/{username}` with `carol` and with `mallory`: 200 and 404. Authorize as `alice`: 403.

### Step 10 · Prove it with tests

- **Goal:** Unit tests for the builder and the manager, integration tests for the store, the back-off, the behaviour matrix, the events and a real server.
- **Why it matters:** The user store is the source of every login decision; its behaviour must be pinned down by tests.
- **Files created:** `BasicAuth.java`, `InMemoryUsersTests.java`, `SpringBootBacksOffTests.java`, `users/UserBuilderTests.java`, `users/InMemoryUserDetailsManagerTests.java`, `web/AccessMatrixTests.java`, `web/SecurityEventsTests.java`, `web/RealServerStatusCodeTests.java`.
- **Files changed:** none

#### Code

```bash
./mvnw test

Tests run: 6,  Failures: 0 -- in InMemoryUsersTests
Tests run: 2,  Failures: 0 -- in SpringBootBacksOffTests
Tests run: 11, Failures: 0 -- in users.InMemoryUserDetailsManagerTests
Tests run: 7,  Failures: 0 -- in users.UserBuilderTests
Tests run: 15, Failures: 0 -- in web.AccessMatrixTests
Tests run: 3,  Failures: 0 -- in web.RealServerStatusCodeTests
Tests run: 4,  Failures: 0 -- in web.SecurityEventsTests
Tests run: 48, Failures: 0, Errors: 0, Skipped: 0
```

Chapter 13 explains each test.

#### Expected result

All tests pass.

#### Verification

The Maven output above: 48 tests, no failures. Chapter 13 maps every row of the behaviour matrix to a test.

## 6. Verify the Behaviour

01.03 is an *authentication* topic: the matrix has a row for each kind of account the store can hold (normal, administrator, disabled, unknown), plus the access rows that show where roles come from. Each row is an automated test (Chapter 13).

### Behaviour matrix

| # | Scenario | Request | Expected | Evidence |
| --- | --- | --- | --- | --- |
| 1 | Anonymous, public page | `GET /api/public/whoami` | 200 | `anonymousUser` |
| 2 | Bob, valid credentials | `-u bob:bob-password` `/api/public/whoami` | 200 | `ROLE_ADMIN`, `ROLE_USER`, `FACTOR_PASSWORD` |
| 3 | User name in capitals | `-u ALICE:alice-password` `/api/public/whoami` | 200 | `"name":"alice"`: the stored name |
| 4 | Password in capitals | `-u alice:ALICE-PASSWORD` | 401 | Passwords are compared exactly |
| 5 | Disabled account, correct password | `-u carol:carol-password` `/api/hello` | 401 | Log: `DisabledException` |
| 6 | Disabled account, public page | `-u carol:carol-password` `/api/public/whoami` | 401 | An open page does not help a refused login |
| 7 | Disabled account, wrong password | `-u carol:wrong` | 401 | Log: still `DisabledException` |
| 8 | Unknown user | `-u mallory:secret` `/api/hello` | 401 | Log: `BadCredentialsException`, same as a wrong password |
| 9 | Wrong password, admin page | `-u bob:wrong` `/api/admin/report` | 401 | Never 403: the login failed |
| 10 | Anonymous, admin page | `GET /api/admin/report` | 401 | `WWW-Authenticate` |
| 11 | Alice, role ADMIN needed | `-u alice:alice-password` `/api/admin/report` | 403 | Logged in, missing role |
| 12 | Bob, role ADMIN needed | `-u bob:bob-password` `/api/admin/report` | 200 | `Admin report: 42 new orders today.` |
| 13 | Bob reads the store | `/api/admin/users/carol` | 200 | `"enabled":false`, no `password` field |
| 14 | Bob, unknown user in the store | `/api/admin/users/mallory` | 404 | A business answer, not a security one |
| 15 | Alice reads the store | `-u alice:alice-password` `/api/admin/users/bob` | 403 | The existing `/api/admin/**` rule |

### Why did this happen?

#### Rows 1 and 2: the store decides who you are

Without a login you are the anonymous user, as in 01.02. With Bob's login, the store returns Bob's `UserDetails`; his roles in the response are the roles written in `UserConfig`, plus the marker that he logged in with a password.

#### Rows 3 and 4: names are looked up, passwords are compared

This store lower-cases user names when it saves and when it looks up, so `ALICE` finds `alice`, and the principal carries the stored spelling. Passwords are compared character by character; nobody normalises them.

#### Rows 5, 6 and 7: a disabled account

Carol exists, and her password is right, but her account is switched off. The login refuses her identity, so the request ends with 401 wherever it was going, even on the open page (row 6). Row 7 shows the order of the checks: the status of the account is examined before the password.

#### Row 8: nobody called mallory

The store says "no such user", but the client hears exactly what a wrong password produces. That stops attackers from finding out which user names exist.

#### Rows 9 and 10: 401 on an admin page

Whenever the login is missing or fails, the answer is "log in first", even on a page that needs a role. The role check is never reached.

#### Rows 11 and 12: the same rule, two users

The rule `hasRole("ADMIN")` is unchanged since 01.02. Alice lacks the role and gets 403; Bob has it and gets 200. The difference lives entirely in the user store.

#### Rows 13 to 15: the store as an admin resource

The new endpoint is under `/api/admin/`, so the existing rule protects it without a new line of configuration. It answers 404 for an unknown user name, a business answer, and never returns the password.

Chapter 9 shows the internal path behind rows 5 to 8.

### Request flow

```mermaid
flowchart TB
    R["Basic bob:bob-password"] --> L["loadUserByUsername(bob)"]
    L -- "not found" --> BC["BadCredentialsException<br/>401"]
    L -- "found" --> F{"enabled, non-locked,<br/>non-expired?"}
    F -- "no" --> FX["DisabledException, LockedException ...<br/>401"]
    F -- "yes" --> P{"password matches?"}
    P -- "no" --> BC2["BadCredentialsException<br/>401"]
    P -- "yes" --> OK["Authenticated: bob<br/>ROLE_USER, ROLE_ADMIN, FACTOR_PASSWORD"]
    OK --> RULE{"hasRole ADMIN?"}
    RULE -- "yes" --> R200["200"]
    RULE -- "no" --> R403["403"]
```

*Figure 6.1 - Request flow. Four of the five outcomes are decided in authentication, by the user store and the flags.*

Rows 5 to 9 end in the 401 boxes on the left, row 11 in the 403 and rows 2 and 12 in the 200. Notice how many outcomes are decided before the role check.

> **Checkpoint #4**
>
> **Question.** You change Carol's builder from `.disabled(true)` to `.accountLocked(true)`. Which rows of the matrix change?
>
> **Answer.** No status code changes: rows 5, 6 and 7 still answer 401. Only the evidence changes: the log shows `LockedException` instead of `DisabledException`. Locked, disabled and account-expired are all checked before the password and all end the login. A client cannot tell them apart.

## Part 3 · Understand

You have seen the behaviour. Now name the concepts, read the code as architecture, and look inside Spring Security.

## 7. Core Concepts

Every concept below points back to a row of the behaviour matrix.

**Reused from 01.02:** authentication and authorization, principal and credentials, authorities and roles, 401 versus 403, the anonymous caller, security events. See 01.02, Chapter 7.

**Met here, taught later:** password encoders (01.04), `AuthenticationManager` (01.07) and `AuthenticationProvider` (01.08) in depth, users in a database (02.07), account locking after failed logins (12.06).

#### UserDetailsService

- **You see:** Every login: `bob` found (row 2), `mallory` not found (row 8).
- **Spring stores:** Nothing itself. It answers one question, `loadUserByUsername(name)`, with a `UserDetails` or a `UsernameNotFoundException`.
- **Why it matters:** The login logic never knows where users live. Memory, JDBC, JPA or LDAP all answer the same question.
- **Mistakes:** Checking passwords inside a `UserDetailsService`. It never receives the password.

```java
public interface UserDetailsService {
    UserDetails loadUserByUsername(String username) throws UsernameNotFoundException;
}
```

#### UserDetails

- **You see:** Bob's roles in `whoami` (row 2); Carol's flags in the admin endpoint (row 13).
- **Spring stores:** User name, stored password with its encoder prefix, authorities, and four account flags.
- **Why it matters:** It is everything the login needs to decide; the rest of the user (email, address) belongs elsewhere.
- **Mistakes:** Returning it as JSON: `getPassword()` would be serialised.

The seven pieces of information in a `UserDetails`:

| Method | Meaning | Used for |
| --- | --- | --- |
| `getUsername()` | the login name | authentication, becomes the principal name |
| `getPassword()` | the *stored* password, with an encoder prefix such as `{noop}` | authentication: compared with what the client sent |
| `getAuthorities()` | roles and other authorities | authorization, copied into the `Authentication` |
| `isEnabled()` | account switched on | authentication: false = `DisabledException` |
| `isAccountNonLocked()` | account not locked | authentication: false = `LockedException` |
| `isAccountNonExpired()` | account still valid | authentication: false = `AccountExpiredException` |
| `isCredentialsNonExpired()` | password still valid | authentication: false = `CredentialsExpiredException` |

#### User and the User builder

- **You see:** `User.withUsername("bob").password(...).roles(...).build()` in `UserConfig`.
- **Spring stores:** An immutable `User`, Spring Security's ready-made `UserDetails`. All flags are `true` unless you say otherwise.
- **Why it matters:** Readable, safe construction of users in code and tests.
- **Mistakes:** Misreading the negative builder methods: `disabled(true)` makes `isEnabled()` return `false`.

#### Roles and authorities in the builder

- **You see:** `ROLE_ADMIN` in Bob's authorities (row 2).
- **Spring stores:** `roles("ADMIN")` stores `ROLE_ADMIN`; `authorities("ADMIN")` stores `ADMIN`. Each call *replaces* the list.
- **Why it matters:** Rules like `hasRole` compare these strings; a missing prefix means a silent 403.
- **Mistakes:** `roles(...)` followed by `authorities(...)`: the roles disappear. `roles("ROLE_ADMIN")` is rejected.

#### Account status flags

- **You see:** Carol's 401 with a correct password (rows 5 to 7).
- **Spring stores:** `isEnabled()`, `isAccountNonLocked()`, `isAccountNonExpired()`, `isCredentialsNonExpired()`.
- **Why it matters:** Keep a user while refusing the login: leavers, lockouts after failed logins (12.06), contracts that end, passwords that must be changed.
- **Mistakes:** Answering 403 for a disabled account. The identity was refused, so it is an authentication failure: 401.

Typical meanings of the four flags:

- **enabled**: switched off by an administrator, or not yet activated after registration (02.11).
- **account non-locked**: locked after too many failed logins (12.06).
- **account non-expired**: a contractor whose access ended on a fixed date.
- **credentials non-expired**: the password must be changed before the next login.

A refused login is still an *authentication* failure: 401, never 403. The user's identity was not accepted, so authorization never runs.

#### InMemoryUserDetailsManager

- **You see:** The three users of `UserConfig`; `ALICE` finding `alice` (row 3).
- **Spring stores:** A map from lower-case user name to a mutable copy of each user. Every lookup returns a *new* `User`.
- **Why it matters:** The simplest complete user store, and the one Spring Boot created for you in 01.01 and 01.02.
- **Mistakes:** Using it for real users: it forgets every change on restart and each instance has its own copy.

#### UserDetailsManager

- **You see:** The admin endpoint (row 13) and the unit tests of step 8.
- **Spring stores:** A `UserDetailsService` that can also create, update and delete users, check existence and change passwords.
- **Why it matters:** The API that registration (02.09) and password reset (02.10) build on.
- **Mistakes:** Trusting `changePassword` to check the old password: it does not without an `AuthenticationManager`.

#### DaoAuthenticationProvider

- **You see:** Nothing directly; it is the component that turned Carol away and let Bob in.
- **Spring stores:** Nothing. It loads the user, checks the flags, compares the password with the `PasswordEncoder` and builds the authenticated token.
- **Why it matters:** It is the bridge between a login request and your user store. Spring Security creates it when exactly one `UserDetailsService` bean exists.
- **Mistakes:** Declaring two `UserDetailsService` beans: no provider is built and password logins stop working.

#### Back-off of auto-configuration

- **You see:** No "generated security password" line; `ghost` cannot log in (step 4).
- **Spring stores:** Nothing new; Spring Boot's `UserDetailsServiceAutoConfiguration` simply does not run.
- **Why it matters:** Your bean is the only user source; there is no forgotten second user.
- **Mistakes:** Leaving `spring.security.user.*` in place and believing that user still exists.

#### User name enumeration

- **You see:** `mallory` gets the same 401 as a wrong password (row 8).
- **Spring stores:** Nothing; `DaoAuthenticationProvider` turns `UsernameNotFoundException` into `BadCredentialsException`.
- **Why it matters:** Attackers cannot learn which user names exist.
- **Mistakes:** Custom error messages such as "unknown user" that re-open the leak.

#### Password storage format {noop}

- **You see:** `.password("{noop}bob-password")` in `UserConfig`.
- **Spring stores:** The password as plain text, with the id of the encoder that understands it.
- **Why it matters:** The `DelegatingPasswordEncoder` picks the comparison from the prefix; 01.04 switches to `{bcrypt}`.
- **Mistakes:** Leaving the prefix out: "There is no PasswordEncoder mapped for the id null".

> **Checkpoint #5**
>
> **Question.** Why does `InMemoryUserDetailsManager` return a new `User` object on every lookup instead of the stored one?
>
> **Answer.** So that nobody can change the stored user through an object they received. The login, the admin endpoint and any other caller each get their own copy; only the manager's own methods (`updateUser`, `changePassword`) can change what is stored. The unit test `everyLookupReturnsANewCopy` proves it.

## 8. Source Code Deep Dive

### Component diagram

```mermaid
flowchart TB
    UC["UserConfig"]:::ours --> IM["InMemoryUserDetailsManager"]:::sec
    BOOT["UserDetailsService-<br/>AutoConfiguration"]:::boot -. "backs off" .-> IM
    INIT["InitializeUserDetails-<br/>BeanManagerConfigurer"]:::sec -->|finds the bean| DAO["DaoAuthenticationProvider"]:::sec
    DAO --> IM
    PM["ProviderManager"]:::sec --> DAO
    SC["SecurityConfig"]:::ours --> SFC["SecurityFilterChain"]:::sec
    SFC --> BAF["BasicAuthenticationFilter"]:::sec
    BAF --> PM
    SFC --> AF["AuthorizationFilter"]:::sec
    AF -->|granted| AUC["AdminUserController"]:::ours
    AUC --> IM
    PM -. "auth events" .-> SEL["SecurityEventLogger"]:::ours
    classDef boot fill:#e3edf2,stroke:#2e6e8e
    classDef sec fill:#eef3ef,stroke:#5fa035
    classDef ours fill:#fbeee3,stroke:#d9822b
```

*Figure 8.1 - Components. Blue: Spring Boot auto-configuration (now inactive). Green: Spring Security. Orange: our code.*

Our code touches the user store in two places: `UserConfig` creates it, `AdminUserController` reads it. Spring Security finds it on its own, through `InitializeUserDetailsBeanManagerConfigurer`.

### UserConfig.java

- **Purpose:** Defines who exists: the authentication data of the application.
- **Responsibilities:** Builds three immutable `User` objects with the builder. Puts them into one `InMemoryUserDetailsManager` and exposes it as a bean.
- **Lifecycle:** `userDetailsService()` runs once at startup. The bean is a singleton; its map lives as long as the application and is rebuilt from code on every start.
- **Relationships:** Its existence makes `UserDetailsServiceAutoConfiguration` back off. `InitializeUserDetailsBeanManagerConfigurer` finds it and builds a `DaoAuthenticationProvider` around it. `AdminUserController` injects it as `UserDetailsManager`.
- **Methods:** `userDetailsService()`: package-private `@Bean` method. The bean name `userDetailsService` comes from the method name.

### SecurityConfig.java

- **Purpose:** Authorization rules and login mechanisms, exactly as in 01.02. It does not mention users at all: HTTP Basic and form login find the user store through the `AuthenticationManager` that Spring Security builds automatically.

### AdminUserController.java

- **Purpose:** Read access to the user store for administrators.
- **Responsibilities:** Checks existence, loads the user, maps it to a DTO without the password.
- **Lifecycle:** Stateless singleton; constructor injection of `UserDetailsManager`.
- **Relationships:** Protected by `/api/admin/**` → `hasRole("ADMIN")`. Reads the same bean that the login uses.

| Method | Mapping | Result |
| --- | --- | --- |
| `findUser(String username)` | `GET /api/admin/users/{username}` | 200 with `UserSummaryResponse`, or 404 if `userExists` is false. |

### AccessController.java

- **Purpose:** The four endpoints of 01.02, unchanged apart from the Swagger descriptions, which now mention bob. `whoAmI()` shows bob's two roles and the stored name when a user logs in with capitals.

### SecurityEventsConfig.java, SecurityEventLogger.java

- **Purpose:** Unchanged from 01.02. The failure listener receives any subclass of `AbstractAuthenticationFailureEvent` and logs the exception name, so the log now distinguishes `DisabledException` from `BadCredentialsException`. Spring Boot's `DefaultAuthenticationEventPublisher` maps each exception to its own event class, for example `DisabledException` to `AuthenticationFailureDisabledEvent`.

### UserSummaryResponse.java

- **Purpose:** JSON record with the user name, the sorted authorities and the four flags. It has no password field on purpose: a DTO decides what leaves the application, not the domain object.

### OpenApiConfig.java

- **Purpose:** Swagger description; it now lists the three users and their passwords. Documentation only.

### application.properties

| Property | Explanation |
| --- | --- |
| `spring.application.name` | Name in the logs. |
| `springdoc.*` | Swagger paths, as before. |
| `logging.level...events` | Keeps the event logger at INFO. |
| (removed) `spring.security.user.*` | No longer used: the user store is a bean now. |

### Important design decisions

- **Two configuration classes.** `UserConfig` answers "who exists?", `SecurityConfig` answers "who may do what?", mirroring the two questions of 01.02.
- **Concrete return type.** The bean method returns `InMemoryUserDetailsManager`, so it can be injected as `UserDetailsManager` as well.
- **Interface injection.** `AdminUserController` depends on `UserDetailsManager` only; moving users to a database changes `UserConfig` and nothing else.
- **A DTO at the boundary.** `UserSummaryResponse` decides what leaves the application; the password cannot leak by accident.

## 9. Spring Security Internals

This chapter follows a login from the `Authorization` header to the user store and back, and names the component behind rows 5 to 8 of the matrix.

### From the Basic header to the user store

```text
HTTP request  Authorization: Basic Ym9iOmJvYi1wYXNzd29yZA==
   ↓
FilterChainProxy → our SecurityFilterChain
   ↓
BasicAuthenticationFilter
   decodes "bob:bob-password" → UsernamePasswordAuthenticationToken (unauthenticated)
   ↓
ProviderManager (the AuthenticationManager)
   ↓
DaoAuthenticationProvider
   1. retrieveUser       → InMemoryUserDetailsManager.loadUserByUsername("bob")
                            not found → UsernameNotFoundException → BadCredentialsException
   2. pre-checks         → locked? disabled? account expired?
   3. password check     → DelegatingPasswordEncoder.matches("bob-password", "{noop}bob-password")
   4. post-check         → credentials expired?
   5. success            → UsernamePasswordAuthenticationToken (authenticated)
                            authorities = ROLE_ADMIN, ROLE_USER + FACTOR_PASSWORD
   ↓
SecurityContextHolder ← bob
   ↓
AuthorizationFilter → hasRole("ADMIN") → granted → AccessController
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

*Read left to right, top to bottom. Green: the two filters that ask the user store, form login (7) and HTTP Basic (11). Bold: the filters used in this tutorial.*

*Figure 9.1 - The same 16 filters as in 01.02. Changing the user store changes no filter: both login filters reach it through the same AuthenticationManager.*

### How DaoAuthenticationProvider decides

```mermaid
flowchart TB
    A["authenticate(bob, password)"] --> L["retrieveUser<br/>loadUserByUsername"]
    L -- "UsernameNotFoundException" --> T["encode a dummy password<br/>(timing protection)"]
    T --> BC["BadCredentialsException"]
    L -- "UserDetails" --> PRE{"pre-checks<br/>locked / disabled / expired"}
    PRE -- "fail" --> FX["LockedException, DisabledException,<br/>AccountExpiredException"]
    PRE -- "ok" --> PW{"passwordEncoder.matches"}
    PW -- "no" --> BC
    PW -- "yes" --> POST{"credentials expired?"}
    POST -- "yes" --> CE["CredentialsExpiredException"]
    POST -- "no" --> OK["authenticated token<br/>authorities + FACTOR_PASSWORD"]
```

*Figure 9.2 - The algorithm of AbstractUserDetailsAuthenticationProvider and its subclass DaoAuthenticationProvider. Every exit except the last becomes a 401.*

### Security flow

```mermaid
flowchart TB
    subgraph AUTHN ["Phase 1: authentication"]
        B["BasicAuthenticationFilter"] --> PM["ProviderManager"]
        PM --> D["DaoAuthenticationProvider"]
        D --> PRE["pre-checks<br/>locked, disabled, expired"]
        PRE --> PW["password check<br/>PasswordEncoder"]
        PW --> POST["post-check<br/>credentials expired"]
    end
    subgraph AUTHZ ["Phase 2: authorization"]
        A["AuthorizationFilter"]
    end
    D -. "loadUserByUsername" .-> U["InMemoryUserDetailsManager"]
    POST --> A
    A --> C["Controller"]
    PRE -. "fails" .-> E401["entry point: 401"]
    PW -. "fails" .-> E401
    POST -. "fails" .-> E401
```

*Figure 9.3 - Security flow. The account flags are checked before and after the password, all inside phase 1.*

### Sequence: Bob reaches the report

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
    U-->>D: new User copy, ROLE_USER, ROLE_ADMIN
    D->>D: flags ok, {noop} password matches
    D-->>B: authenticated + FACTOR_PASSWORD
    B->>A: continue
    A->>A: hasRole("ADMIN")? granted
    A-->>C: 200 Admin report
```

*Figure 9.4 - bob reaches the admin report: the cell that was empty in 01.02.*

### Internal classes, in execution order

| Class | What it does in this tutorial |
| --- | --- |
| `UserDetailsServiceAutoConfiguration` | Does nothing: its `@ConditionalOnMissingBean` finds our `userDetailsService` bean. |
| `InitializeUserDetailsBeanManagerConfigurer` | At startup, looks for exactly one `UserDetailsService` bean (and an optional `PasswordEncoder` and `UserDetailsPasswordService`) and registers a `DaoAuthenticationProvider` with them in the global `AuthenticationManager`. |
| `BasicAuthenticationFilter` | Turns the header into an unauthenticated `UsernamePasswordAuthenticationToken` and calls the `AuthenticationManager`. |
| `ProviderManager` | Delegates to `DaoAuthenticationProvider`, publishes the success or failure event, erases the credentials. |
| `DaoAuthenticationProvider` | Runs the algorithm shown in "How DaoAuthenticationProvider decides" above. `hideUserNotFoundExceptions` is `true` by default. |
| `DefaultPreAuthenticationChecks` | Checks locked, disabled, account expired, in that order. |
| `DelegatingPasswordEncoder` | Reads `{noop}` and compares with `NoOpPasswordEncoder`. |
| `DefaultPostAuthenticationChecks` | Checks credentials expired. |
| `InMemoryUserDetailsManager` | Looks up `username.toLowerCase()` in its map and returns a fresh `User`. |

### Inside InMemoryUserDetailsManager

```java
// simplified from the Spring Security source
private final Map<String, MutableUserDetails> users = new HashMap<>();

public void createUser(UserDetails user) {
    Assert.isTrue(!userExists(user.getUsername()), "user should not exist");
    this.users.put(user.getUsername().toLowerCase(), new MutableUser(user));
}

public UserDetails loadUserByUsername(String username) {
    UserDetails user = this.users.get(username.toLowerCase());
    if (user == null) {
        throw new UsernameNotFoundException(username);
    }
    return new User(user.getUsername(), user.getPassword(), user.isEnabled(),
            user.isAccountNonExpired(), user.isCredentialsNonExpired(),
            user.isAccountNonLocked(), user.getAuthorities());
}
```

Three consequences follow directly from this code: user names are case-insensitive, every lookup returns a new object, and the constructor `new InMemoryUserDetailsManager(alice, bob, carol)` simply calls `createUser` for each user, so duplicate names fail at startup.

The class also implements `UserDetailsPasswordService`. `DaoAuthenticationProvider` uses it to replace an outdated password hash after a successful login. That only matters once passwords are hashed: tutorial 01.04.

### Why an unknown user takes as long as a wrong password

When `loadUserByUsername` throws, `DaoAuthenticationProvider` still runs the password encoder once against a dummy password before throwing `BadCredentialsException`. With `{noop}` the difference is invisible, but with BCrypt (01.04) a missing user would otherwise answer in microseconds and an existing one in about a hundred milliseconds: a timing side channel that reveals valid user names.

> **Checkpoint #6**
>
> **Question.** Exactly one `UserDetailsService` bean is needed for the login to work. Which component looks for it, and what happens with two?
>
> **Answer.** `InitializeUserDetailsBeanManagerConfigurer` looks for a single `UserDetailsService` bean while the global `AuthenticationManager` is built, and wraps it in a `DaoAuthenticationProvider`. With two candidates it cannot choose: it logs a warning and builds no provider, so every password login fails.

## Part 4 · Run and Test

Run the application through Swagger UI and Docker, and prove its behaviour with tests.

## 10. Swagger/OpenAPI Guide

### How to start Swagger

1. Start the application: `./mvnw spring-boot:run`.
2. Open <http://localhost:8080/swagger-ui.html>.
3. Swagger UI falls under `anyRequest().authenticated()`, so the browser goes to `/login`. Sign in as `bob` / `bob-password` to try every endpoint. Try `carol` once: the page shows *Invalid credentials*, exactly as for a wrong password.

> *Screenshot placeholder: the login page with the message "Invalid credentials" after logging in as carol*

### How to authenticate

Click **Authorize**, enter `bob` / `bob-password` in the *basicAuth* dialog and confirm. The API description at the top lists all three users.

> *Screenshot placeholder: the Swagger UI header with the three users in the description*

> **Neither login reveals the reason**
>
> The generated login page shows the same neutral *Invalid credentials* for an unknown user, a wrong password and a disabled account, and HTTP Basic answers 401 for all of them. The real reason (`DisabledException`) is only in the server log. Keep it that way when you write your own login page and failure handler (02.02, 02.04).

### How to test endpoints

Expand `GET /api/admin/users/{username}`, click **Try it out**, enter `carol` and **Execute**: 200 with `"enabled": false`. Enter `mallory`: 404. Then `GET /api/admin/report`: 200, the answer alice could never get.

> *Screenshot placeholder: GET /api/admin/users/carol in Swagger UI with response 200*

### Endpoint reference

| Endpoint | Rule | Responses | Example body |
| --- | --- | --- | --- |
| `GET /api/public/whoami` | `permitAll()` | 200; 401 | `{"name":"bob","authenticated":true,"authorities":["FACTOR_PASSWORD","ROLE_ADMIN","ROLE_USER"],...}` |
| `GET /api/hello` | `authenticated()` | 200; 401 | `{"message":"Hello, you are authenticated!"}` |
| `GET /api/user/profile` | `hasRole("USER")` | 200; 401; 403 | `{"message":"Your profile: you have the role USER."}` |
| `GET /api/admin/report` | `hasRole("ADMIN")` | 200; 401; 403 | `{"message":"Admin report: 42 new orders today."}` for bob |
| `GET /api/admin/users/{username}` | `hasRole("ADMIN")` | 200; 401; 403; 404 | `{"username":"carol","authorities":["ROLE_USER"],"enabled":false,...}` |

## 11. Database and H2 Guide

### Database design

This tutorial has **no database**. The users live in a `HashMap` inside the application and are rebuilt from `UserConfig` on every start. Every runtime change (step 8) is lost on restart.

The in-memory store already has the shape of a table, though: one row per user with name, password and four flags, and a list of authorities per user. In tutorial 02.07 exactly this becomes the standard Spring Security schema, used by `JdbcUserDetailsManager`:

```mermaid
erDiagram
    USERS ||--o{ AUTHORITIES : has
    USERS {
        varchar username PK "User.withUsername"
        varchar password "password(...)"
        boolean enabled "disabled(...)"
    }
    AUTHORITIES {
        varchar username FK
        varchar authority "roles(...) / authorities(...)"
    }
```

*Figure 11.1 - Preview (02.07): where each builder call will be stored.*

> **Security considerations for the future tables**
>
> - The standard schema stores only `enabled`. Locking and expiry (12.06) need extra columns or a custom `UserDetailsService`.
> - Store user names normalised (for example in lower case) and with a unique index, so that `Bob` and `bob` cannot both exist.
> - Passwords are stored as hashes only (01.04).

### H2 file database

The series uses an H2 file database (`jdbc:h2:file:./database/securitydb`) from the first tutorial that stores data. Tutorial 01.03 stores nothing on disk: the users are created in memory from code. This chapter previews how the same three users will look once they live in H2.

### Configuration (preview)

```properties
spring.datasource.url=jdbc:h2:file:./database/securitydb
spring.datasource.username=sa
spring.datasource.password=
spring.h2.console.enabled=true
spring.h2.console.path=/h2-console
```

### H2 Console

From 02.07 on, the console shows the `USERS` and `AUTHORITIES` tables. Like any administration tool it must be protected with an admin rule, and bob would be the user to open it:

```java
.requestMatchers("/h2-console/**").hasRole("ADMIN")
```

> *Screenshot placeholder: H2 console with the USERS table (from tutorial 02.07 on)*

### Useful queries (from 02.07 on)

```sql
SELECT u.username, u.enabled, a.authority
FROM users u JOIN authorities a ON a.username = u.username
ORDER BY u.username, a.authority;
```

Expected rows for the users of this tutorial: alice / true / ROLE_USER, bob / true / ROLE_ADMIN, bob / true / ROLE_USER, carol / false / ROLE_USER.

### Inspecting data

In this tutorial, inspect the store through `GET /api/admin/users/{username}` as bob. From 02.07 on, stop the application before opening the H2 file with another tool; file mode allows one process at a time.

## 12. Docker Guide

### Dockerfile

The jar is built on your machine with `./mvnw package`; the Dockerfile only copies it onto a JRE image and runs it as a non-root user.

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

The build context holds only the jar, so the image cannot pick up source files, docs or local settings by accident.

### docker-compose.yml

```yaml
services:
  app:
    build: .
    image: tutorial-01-03-in-memory-user-details-manager
    container_name: tutorial-01-03-in-memory-user-details-manager
    ports:
      - "8080:8080"
    # No environment variables for the users: they are defined in code (UserConfig).
```

### Environment variables

| Variable | Effect in 01.02 | Effect in 01.03 |
| --- | --- | --- |
| `SPRING_SECURITY_USER_NAME` | changed the user name | none: the auto-configuration backed off |
| `SPRING_SECURITY_USER_PASSWORD` | changed the password | none |
| `SPRING_SECURITY_USER_ROLES` | changed the roles | none |

The users are part of the jar. To change a password in this tutorial you change `UserConfig`, rebuild and redeploy. That is one of the reasons the in-memory store does not fit real users; module 30 shows how secrets are injected properly.

### Running locally

```bash
./mvnw package               # Windows: mvnw.cmd package
docker compose up --build
curl -u bob:bob-password     http://localhost:8080/api/admin/report     # 200
curl -u alice:alice-password http://localhost:8080/api/admin/report     # 403
curl -u carol:carol-password http://localhost:8080/api/admin/report     # 401
docker compose down
```

> **Rebuild the jar first**
>
> `docker compose up --build` copies whatever jar is in `target/`. After a code change, for example a new user in `UserConfig`, run `./mvnw package` again, or the image runs the old users. Without a jar the build stops at the `COPY` step.

### Verify the container

```bash
curl -i -u bob:bob-password http://localhost:8080/api/admin/report     # 200: row 12
curl -i -u carol:carol-password http://localhost:8080/api/hello        # 401: row 5
```

## 13. Testing Guide

The project has 48 tests in seven classes. Run them with `./mvnw test`. Requests build the HTTP Basic header by hand with the helper `BasicAuth`, which now has one method per user; `spring-security-test` arrives in 01.14.

```java
public static String bob() {
    return basic("bob", "bob-password");
}
```

### Unit tests: UserBuilderTests

For the first time in this series there is logic we can test without Spring: the `User` builder and the `InMemoryUserDetailsManager` are plain Java objects. Unit tests run in milliseconds and pin down exactly how they behave.

```java
@Test
void theLastCallOfRolesOrAuthoritiesWins() {
    UserDetails user = User.withUsername("bob").password("{noop}x")
            .roles("ADMIN")
            .authorities("report:read")
            .build();
    assertThat(user.getAuthorities()).extracting(GrantedAuthority::getAuthority)
            .containsExactly("report:read");
}
```

| Test | What it verifies |
| --- | --- |
| `rolesAddTheRolePrefix` | `roles("USER", "ADMIN")` stores `ROLE_USER`, `ROLE_ADMIN`. |
| `aRoleThatAlreadyStartsWithThePrefixIsRejected` | `roles("ROLE_ADMIN")` throws `IllegalArgumentException`. |
| `authoritiesAreStoredExactlyAsWritten` | `authorities(...)` adds no prefix. |
| `theLastCallOfRolesOrAuthoritiesWins` | The second call replaces the first. |
| `allFourAccountFlagsAreTrueByDefault` | Flags default to `true`. |
| `theBuilderFlagsAreWrittenNegatively` | `disabled(true)` → `isEnabled() == false`. |
| `aUserWithoutPasswordCanBeBuilt` | The password is optional (passwordless logins, module 24). |

### Unit tests: InMemoryUserDetailsManagerTests

Each test creates its own manager in `@BeforeEach`, so the application's users are never touched and the tests cannot influence each other. `@AfterEach` clears the `SecurityContextHolder`, which two tests fill.

```java
@Test
void withoutAnAuthenticationManagerTheOldPasswordIsNotChecked() {
    SecurityContextHolder.getContext().setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated("alice", null, List.of()));

    manager.changePassword("this-is-not-the-old-password", "{noop}new-password");

    assertThat(manager.loadUserByUsername("alice").getPassword()).isEqualTo("{noop}new-password");
}
```

| Test | What it verifies |
| --- | --- |
| `loadUserByUsernameFindsAStoredUser` | The stored password comes back with its prefix. |
| `anUnknownUserThrowsUsernameNotFoundException` | The contract of `UserDetailsService`. |
| `lookupIgnoresTheCaseOfTheUserName` | `Alice` and `ALICE` find `alice`. |
| `everyLookupReturnsANewCopy` | Two lookups: equal, but not the same object. |
| `createUserAddsAUserAtRuntime` | `createUser` + `userExists`. |
| `createUserRefusesAnExistingName` | `IllegalArgumentException`. |
| `updateUserReplacesTheStoredUser` | New authorities after `updateUser`. |
| `deleteUserRemovesTheUser` | `userExists` is false afterwards. |
| `changePasswordNeedsAnAuthenticatedUser` | `AccessDeniedException` with an empty context. |
| `changePasswordChangesThePasswordOfTheCurrentUser` | The user in the context gets the new password. |
| `withoutAnAuthenticationManagerTheOldPasswordIsNotChecked` | A wrong old password is accepted. |

### Integration tests: InMemoryUsersTests and SpringBootBacksOffTests

```java
@SpringBootTest(properties = {
        "spring.security.user.name=ghost",
        "spring.security.user.password=ghost-password",
        "spring.security.user.roles=ADMIN"})
@AutoConfigureMockMvc
class SpringBootBacksOffTests {
    @Test
    void theUserFromThePropertiesCannotLogIn() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, basic("ghost", "ghost-password")))
                .andExpect(status().isUnauthorized());
    }
}
```

| Test | What it verifies |
| --- | --- |
| `ourInMemoryUserDetailsManagerIsTheOnlyUserDetailsService` | Exactly one `UserDetailsService` bean, and it is ours. |
| `aliceHasRoleUserOnly`, `bobHasRoleUserAndRoleAdmin` | Stored authorities and password. |
| `carolExistsButIsDisabled` | `isEnabled()` false, the other flags true. |
| `springBootsDefaultUserIsGone` | No user called `user`. |
| `userNamesAreCaseInsensitiveInMemory` | Same as the unit test, on the real bean. |
| `theUserFromThePropertiesIsNotCreated`, `theUserFromThePropertiesCannotLogIn` | `spring.security.user.*` is ignored. |

### Security tests: AccessMatrixTests

15 tests through the real filters with MockMvc: every user against every access level.

```java
@Test
void bobOnAdminEndpointGets200() throws Exception {
    mockMvc.perform(get("/api/admin/report").header(HttpHeaders.AUTHORIZATION, bob()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("Admin report: 42 new orders today."));
}
```

| Test | Expected |
| --- | --- |
| `anonymousCallerIsAnonymousUser` | 200, `anonymousUser` |
| `bobIsAuthenticatedWithBothRolesAndThePasswordFactor` | 200, `ROLE_ADMIN`, `ROLE_USER`, `FACTOR_PASSWORD` |
| `userNameIsCaseInsensitiveButThePrincipalKeepsTheStoredName` | `ALICE` → 200, name `alice` |
| `passwordIsCaseSensitive` | 401 |
| `disabledCarolGets401EvenWithTheCorrectPassword` | 401 + `WWW-Authenticate` |
| `disabledCarolGets401EvenOnThePublicEndpoint` | 401 |
| `aliceOnUserEndpointGets200`, `bobOnUserEndpointGets200` | 200 |
| `anonymousCallerOnAdminEndpointGets401` | 401 |
| `aliceOnAdminEndpointGets403` | 403 |
| `bobOnAdminEndpointGets200` | 200 |
| `bobWithWrongPasswordGets401` | 401 |
| `bobCanReadTheUserStoreWithoutSeeingPasswords` | 200, carol disabled, no `password` field |
| `bobGets404ForAnUnknownUser` | 404 |
| `aliceMayNotReadTheUserStore` | 403 |

### Security tests: SecurityEventsTests

The client sees 401 for every failed login; the events show the real reason.

```java
@Test
void theAccountFlagsAreCheckedBeforeThePassword() throws Exception {
    mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, basic("carol", "wrong")))
            .andExpect(status().isUnauthorized());

    assertThat(events.stream(AuthenticationFailureDisabledEvent.class)).hasSize(1);
    assertThat(events.stream(AuthenticationFailureBadCredentialsEvent.class)).isEmpty();
}
```

| Test | What it verifies |
| --- | --- |
| `bobIsAuthenticatedAndNotDenied` | One success event, no denied event. |
| `disabledCarolFailsWithADisabledEvent` | `AuthenticationFailureDisabledEvent` and the log line. |
| `theAccountFlagsAreCheckedBeforeThePassword` | Wrong password for carol: still a disabled event. |
| `anUnknownUserLooksLikeAWrongPassword` | mallory: `AuthenticationFailureBadCredentialsEvent`. |

### Security tests: RealServerStatusCodeTests

A real Tomcat on a random port, called with the JDK `HttpClient`: bob 200, alice 403 with Spring Boot's JSON error body, carol 401 with `WWW-Authenticate: Basic`.

### Behaviour matrix coverage

| Row | Test |
| --- | --- |
| 1 | `anonymousCallerIsAnonymousUser` |
| 2 | `bobIsAuthenticatedWithBothRolesAndThePasswordFactor` |
| 3 | `userNameIsCaseInsensitiveButThePrincipalKeepsTheStoredName` |
| 4 | `passwordIsCaseSensitive` |
| 5 | `disabledCarolGets401EvenWithTheCorrectPassword`, `disabledCarolFailsWithADisabledEvent` |
| 6 | `disabledCarolGets401EvenOnThePublicEndpoint` |
| 7 | `theAccountFlagsAreCheckedBeforeThePassword` |
| 8 | `anUnknownUserLooksLikeAWrongPassword` |
| 9 | `bobWithWrongPasswordGets401` |
| 10 | `anonymousCallerOnAdminEndpointGets401` |
| 11 | `aliceOnAdminEndpointGets403` |
| 12 | `bobOnAdminEndpointGets200` |
| 13 | `bobCanReadTheUserStoreWithoutSeeingPasswords` |
| 14 | `bobGets404ForAnUnknownUser` |
| 15 | `aliceMayNotReadTheUserStore` |

### Manual tests with curl and Swagger

The curl commands of Chapter 3 cover the most important rows; Chapter 10 shows the same checks in Swagger UI.

### Manual tests with Postman

Import `postman/collection.json` and `postman/environment.json` and select *Tutorial 01.03 - Local*. The environment holds the three users (`aliceUsername`, `bobPassword`, ...). Run the whole collection with the Collection Runner: each request has test scripts.

| # | Request | Expected |
| --- | --- | --- |
| 1 | `GET /api/public/whoami` anonymous | 200, `anonymousUser` |
| 2 | `GET /api/public/whoami` as bob | 200, `ROLE_USER` + `ROLE_ADMIN` |
| 3 | `GET /api/public/whoami` as `ALICE` | 200, name `alice` |
| 4 | `GET /api/hello` as carol | 401 + `WWW-Authenticate` |
| 5 | `GET /api/user/profile` as alice | 200 |
| 6 | `GET /api/admin/report` as alice | 403 |
| 7 | `GET /api/admin/report` as bob | 200 |
| 8 | `GET /api/admin/users/carol` as bob | 200, `enabled: false`, no password |
| 9 | `GET /api/admin/users/mallory` as bob | 404 |
| 10 | `GET /api/admin/users/bob` as alice | 403 |

## Part 5 · Produce

What goes wrong in real projects, what changes in production, and how to talk about it in an interview.

## 14. Common Mistakes

### 1 · Mixing spring.security.user.* with a custom user store

> **❌ Wrong approach**
>
> ```properties
spring.security.user.name=ops
spring.security.user.password=${OPS_PASSWORD}
# ... and a UserDetailsService bean in UserConfig
```

**Why it happens.** The properties worked in 01.02, so they stay, and a deployment script keeps setting the variable. **Risk.** The team believes an `ops` account exists. Nothing reads the properties; the account is gone, and nobody notices until it is needed in an incident.

> **✅ Correct approach**
>
> Remove the properties when you declare a `UserDetailsService` bean.

**Verification.** `SpringBootBacksOffTests` fails if a user from properties can log in.

### 2 · Passwords without an encoder prefix

> **❌ Wrong approach**
>
> ```text
.password("bob-password")
```

**Why it happens.** The prefix looks like noise and is left out. **Risk.** Every login of that user fails with "There is no PasswordEncoder mapped for the id null".

> **✅ Correct approach**
>
> ```text
.password("{noop}bob-password")   // {bcrypt}... from 01.04 on
```

**Verification.** Row 2 of the matrix: Bob logs in.

### 3 · User.withDefaultPasswordEncoder() in real code

> **❌ Wrong approach**
>
> ```text
User.withDefaultPasswordEncoder().username("bob").password("bob-password")
```

**Why it happens.** It hashes the password and looks like a secure shortcut. **Risk.** The plain-text password stays in the source code and the jar; only the copy in memory is hashed. The method is deprecated for this reason.

> **✅ Correct approach**
>
> Store hashes produced at registration or offline (01.04), and keep secrets out of the code (module 30).

**Verification.** A search of the code base for the method finds nothing; stored passwords start with `{bcrypt}`.

### 4 · roles(...) followed by authorities(...)

> **❌ Wrong approach**
>
> ```text
.roles("ADMIN").authorities("report:read")
```

**Why it happens.** Both calls look additive. **Risk.** `ROLE_ADMIN` silently disappears; Bob gets 403 on every admin page.

> **✅ Correct approach**
>
> ```text
.authorities("ROLE_ADMIN", "report:read")
```

**Verification.** The unit test `theLastCallOfRolesOrAuthoritiesWins`, and row 12 of the matrix.

### 5 · Letting UsernameNotFoundException escape a controller

> **❌ Wrong approach**
>
> ```java
UserDetails user = userDetailsManager.loadUserByUsername(username);   // no userExists check
```

**Why it happens.** `loadUserByUsername` looks like an ordinary finder method. **Risk.** The exception is an `AuthenticationException`. `ExceptionTranslationFilter` answers 401 with `WWW-Authenticate` to a perfectly authenticated administrator.

> **✅ Correct approach**
>
> Check with `userExists` first, or catch the exception and return 404, as `AdminUserController` does.

**Verification.** Row 14: `bobGets404ForAnUnknownUser`.

### 6 · Returning UserDetails as JSON

> **❌ Wrong approach**
>
> ```java
@GetMapping("/{username}")
public UserDetails findUser(@PathVariable String username) { ... }
```

**Why it happens.** It is the object at hand, and Jackson serialises it without complaint. **Risk.** The stored password, later its hash, becomes part of the API response.

> **✅ Correct approach**
>
> Map to a DTO without credentials, like `UserSummaryResponse`.

**Verification.** Row 13: `bobCanReadTheUserStoreWithoutSeeingPasswords` asserts there is no `password` field.

### 7 · Trusting changePassword to check the old password

> **❌ Wrong approach**
>
> ```text
manager.changePassword(oldPasswordFromForm, newPassword);
```

**Why it happens.** The method takes the old password as a parameter, so it surely checks it. **Risk.** Without an `AuthenticationManager` any old password is accepted: anybody with a stolen session can change the password and lock the owner out.

> **✅ Correct approach**
>
> ```text
manager.setAuthenticationManager(authenticationManager);
```

**Verification.** `withoutAnAuthenticationManagerTheOldPasswordIsNotChecked` shows the gap; Exercise 5 closes it.

## 15. Production Considerations

### Scalability

Every instance holds its own copy of the users. Users created at runtime on one instance do not exist on the others and vanish on restart. For a fixed set of technical accounts that is fine; for anything that changes, the store must be shared: a database (module 02) or an identity provider (modules 08 to 10).

### Performance

A lookup is a `HashMap` access: effectively free. The cost of a login is the password check, which becomes deliberate and expensive with BCrypt in 01.04. HTTP Basic repeats that check on every request; sessions (module 11) and tokens (module 03) avoid it.

### Monitoring

Count failures per reason. `AuthenticationFailureDisabledEvent` and `AuthenticationFailureLockedEvent` show people who were switched off and keep trying; many `AuthenticationFailureBadCredentialsEvent`s for unknown names suggest user name guessing.

### Logging

Log the user name and the reason, never the password. Be aware that a log line "user=carol reason=DisabledException" itself reveals account states: protect logs like any other sensitive data (module 29).

### Observability

Spring Security's observations record authentication outcomes, including the failing exception, so a dashboard can split 401 responses into "unknown user / wrong password" and "account disabled or locked" (module 29).

### Security risks

- **Credentials in source code.** Even with hashes (01.04), users defined in code are visible to everyone with repository access.
- **User name enumeration.** Keep the default `hideUserNotFoundExceptions`; be careful with custom failure handlers and login pages that print the exception message.
- **Lost changes.** A user disabled at runtime is enabled again after a restart: a security fix that silently disappears.
- **Plain-text passwords** with `{noop}`: acceptable here only because it is a tutorial.

### Best practices

- Use the in-memory store for tests, demos and a few technical accounts only.
- Depend on `UserDetailsService` / `UserDetailsManager` interfaces so the store can be replaced.
- Prefer flags over deletion to switch accounts off.
- Expose users through DTOs, never through `UserDetails`.

### Containerization and cloud deployment

Every container holds its own copy of the in-memory store. A user created at runtime on one instance does not exist on the others, and disappears when the container is replaced. In containers, treat the in-memory store as read-only configuration.

### Configuration and secrets

If a small service keeps technical accounts in memory, read their password hashes from environment variables or a secret store, never from source code. Module 30 covers secrets management.

### Maintenance and upgrades

Adding or removing a user means a code change and a redeployment. That is acceptable for a fixed set of technical accounts and nothing else; module 02 moves users to a database where changes need no deployment.

## 16. Interview Preparation

### Beginner questions

**1. What is a UserDetailsService?**

**Short answer:** The interface Spring Security uses to load a user by name: `loadUserByUsername(String)`.

**Detailed explanation:** It returns a `UserDetails` or throws `UsernameNotFoundException`. It never sees the password the client sent; comparing passwords is the job of `DaoAuthenticationProvider`.

**Real-world context:** Every user store in a real project, from a JPA repository to LDAP, is plugged in through this one interface.

**2. What does a UserDetails contain?**

**Short answer:** User name, stored password, authorities and four account flags.

**Detailed explanation:** The flags are enabled, account non-locked, account non-expired and credentials non-expired. `User` is the immutable standard implementation, built with `User.withUsername(...)`.

**Real-world context:** A user profile service often mixes login data with personal data; knowing this list tells you what the login actually needs.

**3. What is the difference between roles("ADMIN") and authorities("ADMIN")?**

**Short answer:** `roles` stores `ROLE_ADMIN`, `authorities` stores `ADMIN`.

**Detailed explanation:** `hasRole("ADMIN")` matches the first, `hasAuthority("ADMIN")` the second. Both builder methods replace the list, so the last call wins.

**Real-world context:** A team migrates from roles to fine-grained permissions (module 06) and mixes both in one builder call; half the rules start answering 403.

### Intermediate questions

**4. Why is spring.security.user.* ignored once you define an InMemoryUserDetailsManager bean?**

**Short answer:** `UserDetailsServiceAutoConfiguration` backs off.

**Detailed explanation:** It is annotated with `@ConditionalOnMissingBean` for `UserDetailsService`, `AuthenticationProvider`, `AuthenticationManager` and a few OAuth2 types. The condition report (`--debug`) lists it under negative matches.

**Real-world context:** After moving users into code, a deployment still sets `SPRING_SECURITY_USER_PASSWORD` for an account that no longer exists.

**5. A disabled user logs in with the correct password. What happens?**

**Short answer:** 401, caused by `DisabledException`.

**Detailed explanation:** The pre-authentication checks run before the password check, so even a wrong password produces `DisabledException`. It is an authentication failure, so the status is 401, not 403. `AuthenticationFailureDisabledEvent` is published.

**Real-world context:** Help desks get "my password is right but I cannot log in" from leavers and locked accounts; the server log tells them which flag is set.

**6. Why does an unknown user name produce BadCredentialsException?**

**Short answer:** To prevent user name enumeration.

**Detailed explanation:** `DaoAuthenticationProvider.hideUserNotFoundExceptions` is true by default, and the provider also runs the password encoder once for an unknown user so the response time does not give the answer away.

**Real-world context:** Penetration tests try to enumerate user names on the login page first; identical answers are what they check.

**7. What is the difference between UserDetailsService and UserDetailsManager?**

**Short answer:** `UserDetailsManager` adds create, update, delete, change password and exists.

**Detailed explanation:** Login only needs `UserDetailsService`. Registration, administration and password changes need the manager. `InMemoryUserDetailsManager` and `JdbcUserDetailsManager` implement both.

**Real-world context:** An admin UI that creates users needs the manager; a read-only login only needs the service.

### Senior questions

**8. How does Spring Security connect your UserDetailsService bean to the login?**

**Short answer:** `InitializeUserDetailsBeanManagerConfigurer` wraps it in a `DaoAuthenticationProvider`.

**Detailed explanation:** It looks for exactly one `UserDetailsService` bean, plus an optional `PasswordEncoder` and `UserDetailsPasswordService`. With two candidates it logs a warning and wires none: then you must configure the `AuthenticationManager` or providers yourself (01.07, 01.08).

**Real-world context:** "My custom UserDetailsService is never called" is usually two beans of that type, or a custom `AuthenticationProvider` that replaced the default.

**9. What are the traps of InMemoryUserDetailsManager.changePassword?**

**Short answer:** It changes the current user's password, and it checks the old password only if an `AuthenticationManager` is set.

**Detailed explanation:** The user comes from the `SecurityContextHolder`; without one it throws `AccessDeniedException`. Re-authentication with the old password requires `setAuthenticationManager(...)`.

**Real-world context:** A password change form without a re-authentication check lets anyone with a hijacked session take over the account.

**10. Why can a UsernameNotFoundException in a controller produce a 401?**

**Short answer:** It is an `AuthenticationException`.

**Detailed explanation:** `ExceptionTranslationFilter` inspects the cause chain of exceptions that leave the servlet, finds the `AuthenticationException` and starts authentication through the entry point. Business code should translate it into 404 or a domain exception.

**Real-world context:** An admin endpoint suddenly asks a logged-in administrator to log in again; the cause is an authentication exception thrown from business code.

### Architect questions

**11. When is an in-memory user store acceptable in production?**

**Short answer:** For a small, fixed set of technical accounts, with hashed passwords injected from secrets.

**Detailed explanation:** Examples: an actuator or metrics user. It is not acceptable for human users: no shared state between instances, changes lost on restart, every change is a deployment.

**Real-world context:** Small internal services with two or three technical accounts, read from secrets at startup, use exactly this setup in production.

**12. Why is UserDetailsService such a small interface, and what does that buy you?**

**Short answer:** Separation of concerns: stores only find users, providers decide about logins.

**Detailed explanation:** Password encoding, flag checks, events, timing protection and factor authorities are implemented once in the provider and work unchanged for memory, JDBC, JPA or a custom store. Replacing the store is a one-bean change.

**Real-world context:** Teams that keep users in a third-party identity provider write a few lines of `UserDetailsService` and reuse the whole login machinery.

**13. Should account status be modelled with the four UserDetails flags?**

**Short answer:** Use them as the interface to Spring Security, not necessarily as your data model.

**Detailed explanation:** A domain may have richer states (pending verification, suspended until a date, locked after failures). A custom `UserDetailsService` maps them onto the four flags, so Spring Security refuses the login with the right exception (modules 02 and 12).

**Real-world context:** Account lockout, contract end dates and forced password changes all map onto these flags; richer states (pending approval, suspended for fraud) usually live next to them in the domain model.

## Part 6 · Practice

Make the knowledge your own: exercises, a summary, where to read more, and what comes next.

## 17. Hands-On Exercises

Each exercise starts from the finished project. Run `./mvnw test` before and after.

#### Exercise 1 · Add a locked user (Extend)

**Goal.** See a second account flag at work.

**Hints.** Add `dave` with `.accountLocked(true)`. Predict the status code and the event before you run anything, then add a test in `SecurityEventsTests` for `AuthenticationFailureLockedEvent`.

**Expected result.** 401 for dave, with `LockedException` in the log, even with a wrong password: the lock is checked before the password.

#### Exercise 2 · Expired credentials (Modify)

**Goal.** Find the one flag that is checked after the password.

**Hints.** Add `erin` with `.credentialsExpired(true)`. Log in with the correct and with a wrong password, and compare with the security flow in Chapter 9.

**Expected result.** Correct password: `CredentialsExpiredException`. Wrong password: `BadCredentialsException`, unlike carol, because this flag is checked only after the password matched.

#### Exercise 3 · Two user stores (Break)

**Goal.** See what happens when Spring Security cannot choose.

**Hints.** Add a second `@Bean UserDetailsService` with one user. Start the application and read the warning in the log. Try to log in as bob and as the new user.

**Expected result.** Nobody can log in with a password: no `DaoAuthenticationProvider` was built. Remove the bean again.

#### Exercise 4 · Authorities instead of roles (Modify)

**Goal.** Understand what the builder stores.

**Hints.** Give bob `.authorities("ROLE_ADMIN", "ROLE_USER", "report:read")` and change the report rule to `hasAuthority("report:read")`. Then try `.roles("ADMIN").authorities("report:read")`.

**Expected result.** The first version passes the tests. The second one drops `ROLE_ADMIN`, and the user store endpoint answers 403 for bob.

#### Exercise 5 · A safe changePassword (Fix)

**Goal.** Close the gap shown by `withoutAnAuthenticationManagerTheOldPasswordIsNotChecked`.

**Hints.** In `InMemoryUserDetailsManagerTests`, create a `ProviderManager` with a `DaoAuthenticationProvider` for the manager itself and pass it to `setAuthenticationManager(...)`.

**Expected result.** A wrong old password now fails with `BadCredentialsException`; the correct one still works.

#### Exercise 6 · Remove the userExists check (Break)

**Goal.** See an authentication exception escape from business code.

**Hints.** Delete the `userExists` check in `AdminUserController` and call `/api/admin/users/mallory` as bob with curl.

**Expected result.** 401 with `WWW-Authenticate` for an authenticated administrator. Fix it by catching `UsernameNotFoundException` and returning 404; row 14 passes again.

#### Exercise 7 · Reactivate Carol at runtime (Extend)

**Goal.** Use the manager to change a user while the application runs.

**Hints.** In a test, load carol, build a copy with `User.withUserDetails(carol).disabled(false).build()` and call `updateUser`. Then log in as carol with MockMvc.

**Expected result.** Carol gets 200. Restart the application and she is disabled again: changes in memory do not survive.

## 18. Summary

### Back to the bookshop

Bob reads the sales report, Alice still cannot, and Carol's account is switched off without being deleted. The access rules did not change at all: the difference is entirely in the user store. And the administrator page shows who exists and what they may do, without a single password in the response.

### What was learned

Spring Security asks a user store one question: `loadUserByUsername`. The answer is a `UserDetails` with a name, a stored password, authorities and four flags. We built three users with the `User` builder and returned them in an `InMemoryUserDetailsManager` bean; that bean made Spring Boot's own user disappear. bob, with `ROLE_ADMIN`, finally reached the admin report without any change to the authorization rules. carol showed that a stored user with a correct password can still be refused, and the events showed why. As a `UserDetailsManager`, the same bean can create, update and delete users and change passwords at runtime.

### Key takeaways

- A `UserDetailsService` finds users; `DaoAuthenticationProvider` decides about logins.
- Declaring a `UserDetailsService` bean switches off `spring.security.user.*`.
- `roles` adds `ROLE_`, `authorities` does not; the last call wins.
- Account flags fail the login with 401; locked, disabled and expired are checked before the password.
- Unknown users look like wrong passwords, by design.
- In-memory users are per instance and lost on restart: tests, demos and technical accounts only.

### Important classes

`UserDetailsService`, `UserDetailsManager`, `InMemoryUserDetailsManager`, `UserDetails`, `User`, `User.UserBuilder`, `DaoAuthenticationProvider`, `ProviderManager`, `UsernameNotFoundException`, `DisabledException`, `LockedException`, `AuthenticationFailureDisabledEvent`, `UserDetailsServiceAutoConfiguration`.

### Important annotations

`@Configuration`, `@Bean`, `@RestController`, `@GetMapping`, `@PathVariable`, `@SpringBootTest(properties = ...)`, `@BeforeEach`, `@AfterEach`, `@RecordApplicationEvents`.

### Important design patterns

- **Strategy**: `UserDetailsService` is an exchangeable strategy for finding users.
- **Template Method**: `AbstractUserDetailsAuthenticationProvider` fixes the algorithm, `DaoAuthenticationProvider` fills in `retrieveUser` and the password check.
- **Builder**: `User.withUsername(...)...build()` for immutable users.
- **Defensive copy**: every lookup returns a new `User`.
- **Convention over configuration with back-off**: Spring Boot provides a user until you provide your own.

## 19. Further Reading

### Official Spring documentation

- In-memory authentication: [docs.spring.io/spring-security/reference/servlet/authentication/passwords/in-memory.html](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/in-memory.html)
- UserDetailsService: [docs.spring.io/spring-security/reference/servlet/authentication/passwords/user-details-service.html](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/user-details-service.html)
- UserDetails: [docs.spring.io/spring-security/reference/servlet/authentication/passwords/user-details.html](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/user-details.html)
- DaoAuthenticationProvider: [docs.spring.io/spring-security/reference/servlet/authentication/passwords/dao-authentication-provider.html](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/dao-authentication-provider.html)
- Authentication events: [docs.spring.io/spring-security/reference/servlet/authentication/events.html](https://docs.spring.io/spring-security/reference/servlet/authentication/events.html)
- Spring Boot security auto-configuration: [docs.spring.io/spring-boot/reference/web/spring-security.html](https://docs.spring.io/spring-boot/reference/web/spring-security.html)

### OWASP references

- OWASP Authentication Cheat Sheet, "Authentication and Error Messages": [cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html)
- OWASP Top 10, A07 Identification and Authentication Failures: [owasp.org/Top10/A07_2021-Identification_and_Authentication_Failures](https://owasp.org/Top10/A07_2021-Identification_and_Authentication_Failures/)
- OWASP Web Security Testing Guide, Testing for Account Enumeration: [owasp.org/www-project-web-security-testing-guide](https://owasp.org/www-project-web-security-testing-guide/)

### RFC references

- RFC 7617 - The 'Basic' HTTP Authentication Scheme
- RFC 9110 - HTTP Semantics: 401 Unauthorized and `WWW-Authenticate`

### In this series

01.02 Authentication vs Authorization · 01.04 PasswordEncoder · 01.07 AuthenticationManager · 01.08 AuthenticationProvider · 01.14 Testing Secured Endpoints · 02.07 JPA Users · 02.08 Database Authentication · 12.06 Account Lockout · 12.08 User Enumeration Prevention

## 20. Next Tutorial

### 01.04 PasswordEncoder

Every password in this tutorial is stored as plain text behind `{noop}`. Anybody who can read `UserConfig`, the jar or a memory dump knows all passwords.

Tutorial 01.04 replaces them with BCrypt hashes. You will learn what the `{id}` prefix really is, how `DelegatingPasswordEncoder` picks an encoder, why a hash must be slow and salted, how to declare a `PasswordEncoder` bean, and how `InMemoryUserDetailsManager`, as a `UserDetailsPasswordService`, upgrades an old hash after a successful login. The three users stay; only their passwords change.

```mermaid
flowchart TB
    A["01.01 Default Security"] --> B["01.02 Authentication vs Authorization"] --> C["01.03 InMemoryUserDetailsManager"] --> D["01.04 PasswordEncoder"] --> E["01.05 HTTP Basic"] --> F["01.06 SecurityFilterChain"]
    style C fill:#5fa035,color:#fff
```

*Figure 20.1 - The road ahead in module 01.*

> **A problem this project cannot handle yet**
>
> Open `UserConfig.java`: every password is there in plain text. So is the jar, so is every heap dump. Anybody who can read the code knows Bob's password. 01.04 makes sure that even the application itself no longer knows it.

## Appendix A: Annotation Reference

Every annotation used in this tutorial. The users are defined with a `@Bean` method; no security annotation is needed to replace Spring Boot's user.

#### @SpringBootApplication

- **Purpose:** Component scanning plus auto-configuration.
- **Lifecycle:** Processed at startup; auto-configurations are evaluated after our beans are registered, which is why `UserDetailsServiceAutoConfiguration` can see our bean and back off.
- **Example:** `InMemoryUserDetailsManagerApplication`.
- **Common mistake:** Placing it in a sub-package so that `config` is not scanned: the generated user of 01.01 comes back.
- **Related:** `@EnableAutoConfiguration`.

#### @Configuration

- **Purpose:** Declares a class that contributes beans.
- **Lifecycle:** Parsed at startup; `@Bean` methods are proxied so they return singletons.
- **Example:** `UserConfig`, `SecurityConfig`, `SecurityEventsConfig`, `OpenApiConfig`.
- **Common mistake:** Putting users and rules into one large class; two classes keep "who exists" apart from "who may do what".
- **Related:** `@Bean`.

#### @Bean

- **Purpose:** Registers the method's return value as a bean.
- **Lifecycle:** Called once at startup.
- **Example:** `InMemoryUserDetailsManager userDetailsService()`.
- **Common mistake:** Declaring the return type as `UserDetailsService` and then injecting `UserDetailsManager`. Spring may only know the declared return type when it resolves the injection, so the lookup can fail; declare the most specific type you need.
- **Related:** `@Primary`, `@Qualifier`.

#### @Component

- **Purpose:** Marks a class for component scanning.
- **Example:** `SecurityEventLogger`.
- **Common mistake:** Forgetting it on a listener: its `@EventListener` methods never run.
- **Related:** `@Service`.

#### @EventListener

- **Purpose:** Registers a method as listener for the event type of its parameter.
- **Lifecycle:** Called synchronously on the request thread.
- **Example:** `onAuthenticationFailure(AbstractAuthenticationFailureEvent)` receives `AuthenticationFailureDisabledEvent` too, because it is a subclass.
- **Common mistake:** Listening for `AuthenticationFailureBadCredentialsEvent` only and missing disabled or locked accounts.
- **Related:** `@Async`.

#### @RestController, @RequestMapping, @GetMapping

- **Purpose:** JSON controller, path prefix, `GET` mapping.
- **Lifecycle:** Invoked only after the security filters allowed the request.
- **Example:** `AdminUserController` at `/api/admin/users`.
- **Common mistake:** A new admin controller under a path that no admin rule covers, for example `/api/users/admin`: it falls into `anyRequest().authenticated()`.
- **Related:** `@PostMapping`.

#### @PathVariable

- **Purpose:** Binds a URL template variable to a parameter.
- **Example:** `findUser(@PathVariable String username)`.
- **Common mistake:** Compiling without `-parameters` and without a name in the annotation; Spring Boot's Maven plugin configuration enables `-parameters`, so the short form works here.
- **Related:** `@RequestParam`.

#### @OpenAPIDefinition, @Info, @SecurityScheme, @SecurityRequirement, @Tag, @Operation, @ApiResponse

- **Purpose:** Swagger metadata, the HTTP Basic scheme and per-endpoint documentation.
- **Lifecycle:** Read by springdoc when the document is built.
- **Example:** `@ApiResponse(responseCode = "404", description = "No such user")`.
- **Common mistake:** Believing they secure anything.
- **Related:** `@Parameter`.

#### @SpringBootTest

- **Purpose:** Starts the full application context. With `properties = {...}` it adds test properties; with `webEnvironment = RANDOM_PORT` it starts a real server.
- **Lifecycle:** Contexts are cached per configuration; extra properties create a separate context.
- **Example:** `SpringBootBacksOffTests`.
- **Common mistake:** Changing users in a shared context and breaking other test classes; change users only in unit tests or with `@DirtiesContext`.
- **Related:** `@TestPropertySource`.

#### @AutoConfigureMockMvc

- **Purpose:** `MockMvc` wired with the security filters.
- **Example:** `AccessMatrixTests`.
- **Common mistake:** Expecting the error forward to `/error`; MockMvc does not perform it. Package in Boot 4: `org.springframework.boot.webmvc.test.autoconfigure`.
- **Related:** `@WebMvcTest`.

#### @RecordApplicationEvents, @ExtendWith(OutputCaptureExtension.class)

- **Purpose:** Record published events; capture log output.
- **Example:** `SecurityEventsTests` checks `AuthenticationFailureDisabledEvent` and the log line.
- **Common mistake:** Asserting on events published on another thread.
- **Related:** `ApplicationEvents`, `CapturedOutput`.

#### @BeforeEach, @AfterEach, @Test

- **Purpose:** JUnit 5 lifecycle and test methods.
- **Example:** A fresh `InMemoryUserDetailsManager` before each test; `SecurityContextHolder.clearContext()` after each test.
- **Common mistake:** Forgetting to clear the `SecurityContextHolder`: it is thread-local and leaks into the next test on the same thread.
- **Related:** `@BeforeAll`.

## Appendix B: Class Reference

#### UserDetailsService

- **Purpose:** Load a user by name.
- **Methods:** `loadUserByUsername(String)`.
- **Relationships:** Called by `DaoAuthenticationProvider`; implemented by `InMemoryUserDetailsManager`, `JdbcUserDetailsManager` and custom JPA services.
- **Usage:** The type Spring Boot looks for before it backs off.

#### UserDetailsManager

- **Purpose:** Read and write access to a user store.
- **Methods:** `createUser`, `updateUser`, `deleteUser`, `changePassword`, `userExists`.
- **Relationships:** Extends `UserDetailsService`.
- **Usage:** Injected into `AdminUserController`.

#### InMemoryUserDetailsManager

- **Purpose:** A `UserDetailsManager` backed by a map.
- **Methods:** Constructors with `UserDetails...`, a `Collection` or `Properties`; the manager methods; `updatePassword` (`UserDetailsPasswordService`); `setAuthenticationManager`.
- **Relationships:** Created by Spring Boot in 01.01 and 01.02, by `UserConfig` here.
- **Usage:** Tests, demos, technical accounts.

#### UserDetails and User

- **Purpose:** A stored user, and its immutable standard implementation.
- **Methods:** `getUsername`, `getPassword`, `getAuthorities`, the four flag methods; `User.withUsername(...)`, `User.withUserDetails(...)`.
- **Relationships:** Returned by every `UserDetailsService`; becomes the principal of the authenticated token.
- **Usage:** alice, bob and carol.

#### User.UserBuilder

- **Purpose:** Fluent construction of a `User`.
- **Methods:** `password`, `roles`, `authorities`, `disabled`, `accountLocked`, `accountExpired`, `credentialsExpired`, `passwordEncoder`, `build`.
- **Usage:** `UserConfig`, `UserBuilderTests`.

#### DaoAuthenticationProvider

- **Purpose:** Username and password login against a `UserDetailsService`.
- **Methods:** `authenticate`, `retrieveUser`, `additionalAuthenticationChecks`, `setHideUserNotFoundExceptions`, `setPasswordEncoder`.
- **Relationships:** Subclass of `AbstractUserDetailsAuthenticationProvider`; registered by `InitializeUserDetailsBeanManagerConfigurer`; used by `ProviderManager`.
- **Usage:** In depth in 01.08.

#### InitializeUserDetailsBeanManagerConfigurer

- **Purpose:** Turns a single `UserDetailsService` bean into a `DaoAuthenticationProvider` of the global `AuthenticationManager`.
- **Relationships:** Part of `AuthenticationConfiguration`.
- **Usage:** The reason `SecurityConfig` needs no reference to the users.

#### UserDetailsServiceAutoConfiguration

- **Purpose:** Spring Boot's fallback user from `spring.security.user.*`.
- **Relationships:** Conditional on a missing `UserDetailsService`, `AuthenticationProvider` or `AuthenticationManager`.
- **Usage:** Active in 01.01 and 01.02, inactive here.

#### UsernameNotFoundException, DisabledException, LockedException, AccountExpiredException, CredentialsExpiredException

- **Purpose:** Why a login failed.
- **Relationships:** All extend `AuthenticationException`; each has its own failure event (`AuthenticationFailureDisabledEvent`, `AuthenticationFailureLockedEvent`, ...). `UsernameNotFoundException` is converted into `BadCredentialsException`.
- **Usage:** carol and mallory.

#### UserDetailsPasswordService

- **Purpose:** Lets a provider store an upgraded password hash.
- **Methods:** `updatePassword(UserDetails, String)`.
- **Relationships:** Implemented by `InMemoryUserDetailsManager`; used by `DaoAuthenticationProvider`.
- **Usage:** Tutorial 01.04 and 12.03.

#### SpringAuthorizationEventPublisher, AuthenticationSuccessEvent, AbstractAuthenticationFailureEvent

- **Purpose:** Unchanged from 01.02: publish and represent security decisions.
- **Usage:** `SecurityEventLogger` now shows the failure reason of each login.
