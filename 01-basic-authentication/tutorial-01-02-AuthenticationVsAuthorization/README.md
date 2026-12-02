# 01.02 - Authentication vs Authorization

**Spring Security From Beginner To Architect** · Module 01 Basic Authentication · Step 2 of 15

Who are you, and what may you do? The two questions of security, where Spring Security answers each one, and why one failure is 401 and the other 403.

| Material | Where |
|---|---|
| Full guide (PDF) | [pdf/tutorial-01-02-guide.pdf](pdf/tutorial-01-02-guide.pdf) |
| Postman | [postman/collection.json](postman/collection.json), [postman/environment.json](postman/environment.json) |
| Extra docs | [docs/](docs/) |

Quick start (user `alice`, password `alice-password`):

```bash
./mvnw spring-boot:run      # Windows: mvnw.cmd spring-boot:run
./mvnw test
```

## Table of Contents

- [1. Introduction](#1-introduction)
- [2. Learning Objectives](#2-learning-objectives)
- [3. Key Concepts](#3-key-concepts)
- [4. Project Overview](#4-project-overview)
- [5. Folder Structure](#5-folder-structure)
- [6. Step-by-Step Implementation](#6-step-by-step-implementation)
- [7. Source Code Deep Dive](#7-source-code-deep-dive)
- [8. Spring Internals](#8-spring-internals)
- [9. Database Design](#9-database-design)
- [10. Swagger/OpenAPI Guide](#10-swaggeropenapi-guide)
- [11. H2 Database Guide](#11-h2-database-guide)
- [12. Docker Guide](#12-docker-guide)
- [13. Testing Guide](#13-testing-guide)
- [14. Common Mistakes](#14-common-mistakes)
- [15. Production Considerations](#15-production-considerations)
- [16. Interview Preparation](#16-interview-preparation)
- [17. Hands-On Exercises](#17-hands-on-exercises)
- [18. Further Reading](#18-further-reading)
- [19. Summary](#19-summary)
- [20. Next Tutorial](#20-next-tutorial)
- [Appendix A: Annotation Reference](#appendix-a-annotation-reference)
- [Appendix B: Class Reference](#appendix-b-class-reference)

## 1. Introduction

### The problem

In tutorial 01.01 Spring Boot protected every endpoint with a single rule: *you must be logged in*. That rule mixes two different questions into one. A real application has to answer both of them, separately, for every request:

1. **Who are you?** This is **authentication**. The caller proves an identity, usually with a user name and password.
2. **What may you do?** This is **authorization**. The application decides whether *this* identity may perform *this* action on *this* resource.

A bank customer who logs in successfully is authenticated. That does not mean they may open the bank's admin console or read another customer's account. Mixing the two questions leads to the most common class of security bug in web applications: *broken access control*, number one in the OWASP Top 10. The application checks that somebody is logged in, but forgets to check whether that somebody is allowed.

### Why this solution was created

Spring Security separates the two questions by design. Authentication is done by *authentication filters* early in the filter chain; they turn credentials into an `Authentication` object. Authorization is done by the `AuthorizationFilter`, the very last filter, which only looks at that `Authentication` object and the request. The two phases never know about each other's internals. That is why you can replace HTTP Basic with JWT or OAuth2 later without touching a single authorization rule, and change authorization rules without touching login.

The HTTP specification makes the same separation with two status codes: `401 Unauthorized` for a missing or failed authentication, and `403 Forbidden` for a known caller who is not allowed. Spring Security maps its two phases onto exactly these codes.

### Real world business examples

- **Online shop.** Everybody may browse products (no authentication). Customers may see their own orders (authentication + ownership). Only staff may change prices (authentication + role).
- **Hospital system.** A nurse and a doctor log in the same way. Both are authenticated. Only the doctor may prescribe medication: the difference is purely authorization.
- **Support ticket after a release.** "I get 403 since yesterday" and "I get 401 since yesterday" point to completely different teams. 401 points to login, passwords, tokens or the identity provider; 403 points to roles, permissions and access rules. Knowing the difference saves hours.

### Common use cases

- Public endpoints (product catalogue, health, documentation) next to protected ones.
- Endpoints for every logged-in user next to endpoints for administrators.
- Diagnosing access problems from status codes and logs.
- Auditing: recording who logged in and who was refused what.

### When NOT to use what you build here

> **This step is a teaching setup**
>
> The single user `alice` is configured in `application.properties` with a plain-text password. That is acceptable for learning one concept at a time and nothing else. Tutorial 01.03 defines several users in code, 01.04 hashes passwords, and module 02 stores users in a database.

The URL-based rules written here are the right tool for coarse decisions ("only admins under `/api/admin`"). They are the wrong tool for decisions that depend on the data itself ("only the owner of order 42"). Those belong in method security (module 07) or in the service layer.

## 2. Learning Objectives

After completing this tutorial you will understand:

1. **Authentication vs authorization.** The two questions of security, in which order they are answered and why the order cannot be reversed.
2. **401 vs 403.** Which failure produces which status code, and why the name *Unauthorized* of 401 is misleading.
3. **The anonymous caller.** Why a request without credentials still has an `Authentication` object (`anonymousUser`, `ROLE_ANONYMOUS`).
4. **Why anonymous callers get 401, not 403.** The decision inside `ExceptionTranslationFilter` between the entry point and the access denied handler.
5. **Why wrong credentials fail even on public endpoints.** Authentication runs before authorization.
6. **Roles and authorities.** How `spring.security.user.roles=USER` becomes `ROLE_USER`, and what the Spring Security 7 factor authority `FACTOR_PASSWORD` means.
7. **Authorization rules.** `permitAll()`, `authenticated()` and `hasRole()` in a first, small `SecurityFilterChain`.
8. **Security events.** How to make both phases visible with `AuthenticationSuccessEvent` and `AuthorizationDeniedEvent`.
9. **Testing an access matrix.** Every endpoint, every kind of caller, one test each, with MockMvc and with a real server.

## 3. Key Concepts

Some of these concepts appeared in 01.01. Here they are explained from the point of view of the two questions. Read them in order.

### Authentication

**Authentication** answers *"who are you?"*. The caller presents *credentials* and the server verifies them. The result is either an authenticated identity or a failure. Authentication says nothing about permissions: a successfully authenticated caller may still be allowed to do nothing at all.

### Authorization

**Authorization** answers *"what may you do?"*. It takes an identity (possibly anonymous) and a request, and returns *granted* or *denied*. It never looks at passwords. In Spring Security, authorization works only with the `Authentication` object that authentication left behind, mainly its *authorities*.

|  | Authentication | Authorization |
| --- | --- | --- |
| Question | Who are you? | What may you do? |
| Input | credentials (password, token, certificate) | `Authentication` + request (+ resource) |
| Output | an `Authentication` with principal and authorities | an `AuthorizationDecision`: granted or denied |
| Spring component | authentication filters, `AuthenticationManager` | `AuthorizationFilter`, `AuthorizationManager` |
| Failure exception | `AuthenticationException` | `AccessDeniedException` |
| HTTP status on failure | 401 Unauthorized | 403 Forbidden |
| Changes when… | you switch login technology | business rules change |

### Principal

The **principal** is the identity that authentication established: here `alice`. For an anonymous caller the principal is the string `anonymousUser`.

### Credentials

The secret that proves the identity: here the password `alice-password`. Authorization never sees it; Spring Security erases it from the `Authentication` after a successful login.

### GrantedAuthority

An **authority** is a permission string attached to an `Authentication`, for example `ROLE_USER` or `orders:write`. Authorization rules compare required authorities with granted ones. Spring Security does not interpret the strings; their meaning is yours.

### Role

A **role** is an authority whose name starts with `ROLE_`. The prefix is a convention that lets `hasRole("ADMIN")` be written without it: `hasRole("ADMIN")` checks the authority `ROLE_ADMIN`. Roles usually describe *who someone is* in the organisation (user, admin); finer-grained authorities describe *what they may do*. Tutorial 01.11 and module 05 go deeper.

### Factor authority (Spring Security 7)

Since Spring Security 7, every successful authentication also adds a **factor authority** that records *how* the identity was proven. A password login adds `FACTOR_PASSWORD`; other mechanisms add for example `FACTOR_OTT` or `FACTOR_WEBAUTHN`. Authorization rules can require several factors, which is the basis of the built-in multi-factor support (module 13). In this tutorial you will see `FACTOR_PASSWORD` appear next to `ROLE_USER`.

### Anonymous authentication

A request without credentials is not left with an empty security context. `AnonymousAuthenticationFilter` puts an `AnonymousAuthenticationToken` into it, with the principal `anonymousUser` and the authority `ROLE_ANONYMOUS`. Authorization rules can therefore treat "nobody" like any other caller, and code never has to check for `null`. `permitAll()` lets it through; `authenticated()` does not.

### Authentication entry point

The `AuthenticationEntryPoint` *starts* authentication when a caller needs one. For HTTP Basic it answers `401` with `WWW-Authenticate: Basic realm="Realm"`, which tells the client how to authenticate. For form login it redirects to `/login`. Tutorial 01.12 writes a custom one.

### Access denied handler

The `AccessDeniedHandler` handles a caller who *is* authenticated but not allowed. The default one answers `403 Forbidden`. It does not ask for credentials, because new credentials would not help: the identity is known, it just lacks permission. Tutorial 01.13 writes a custom one.

### 401 Unauthorized and 403 Forbidden

RFC 9110 defines `401` as "the request lacks valid authentication credentials" and requires a `WWW-Authenticate` header telling the client how to authenticate. `403` means "the server understood the request but refuses to fulfil it"; authenticating (again) will not change the answer. The name *Unauthorized* is a historical mistake: 401 is about authentication.

> **Memory hook**
>
> **401**: "I don't know who you are. Tell me." **403**: "I know exactly who you are. No."

### SecurityFilterChain and authorizeHttpRequests

A `SecurityFilterChain` bean replaces the default chain of Spring Boot. Inside it, `authorizeHttpRequests` lists *request matchers* with a rule each. Rules are evaluated from top to bottom and the **first match wins**. This tutorial uses only the four simplest rules: `permitAll()`, `authenticated()`, `hasRole()` and the catch-all `anyRequest()`. Tutorial 01.06 is dedicated to the chain itself.

### Security events

Spring Security publishes Spring application events at important moments: `AuthenticationSuccessEvent` and subclasses of `AbstractAuthenticationFailureEvent` for authentication, `AuthorizationDeniedEvent` and `AuthorizationGrantedEvent` for authorization. Any bean can listen with `@EventListener`. Authorization events are only published when an `AuthorizationEventPublisher` bean exists.

## 4. Project Overview

The finished project is a Spring Boot 4.2 application on Java 21 with one user, four endpoints with four different access levels, Swagger UI, and a logger that shows each security phase. The table below is the **access matrix**: the heart of this tutorial. Every cell is covered by a test.

| Endpoint | Rule | Anonymous | alice (ROLE_USER) | Wrong password |
| --- | --- | --- | --- | --- |
| `GET /api/public/whoami` | `permitAll()` | 200 | 200 | 401 |
| `GET /api/hello` | `authenticated()` | 401 | 200 | 401 |
| `GET /api/user/profile` | `hasRole("USER")` | 401 | 200 | 401 |
| `GET /api/admin/report` | `hasRole("ADMIN")` | 401 | **403** | 401 |

Read the table column by column. The *anonymous* column is decided by authorization (does the rule accept an anonymous caller?). The *wrong password* column is decided by authentication alone, before any rule is looked at. Only the *alice* column shows real authorization decisions about a known user, and it contains the only `403`.

### Architecture diagram

```mermaid
flowchart TB
    Client["Client<br/>curl, Postman, browser"] -->|HTTP| Tomcat["Embedded Tomcat"]
    Tomcat --> FCP["FilterChainProxy"]
    FCP --> AUTHN["Authentication filters<br/>who are you?"]
    AUTHN -. "loads alice" .-> UDS["InMemoryUserDetailsManager<br/>from spring.security.user.*"]
    AUTHN --> AUTHZ["AuthorizationFilter<br/>what may you do?"]
    AUTHZ -. "rules" .-> CFG["SecurityConfig<br/>authorizeHttpRequests"]
    AUTHZ -->|granted| DS["DispatcherServlet"]
    DS --> AC["AccessController"]
    AUTHN -. "events" .-> LOG["SecurityEventLogger"]
    AUTHZ -. "events" .-> LOG
```

*Figure 4.1 - Architecture. Authentication and authorization are two separate stages of the same filter chain.*

### Component diagram

```mermaid
flowchart TB
    PROPS["application.properties<br/>spring.security.user.*"]:::ours --> SP["SecurityProperties"]:::boot
    SP --> UDSAC["UserDetailsService-<br/>AutoConfiguration"]:::boot
    UDSAC --> IMUDM["InMemoryUserDetailsManager<br/>alice, ROLE_USER"]:::sec
    SC["SecurityConfig"]:::ours --> SFC["SecurityFilterChain"]:::sec
    SFC --> AF["AuthorizationFilter"]:::sec
    SFC --> BAF["BasicAuthenticationFilter"]:::sec
    BAF --> AM["AuthenticationManager"]:::sec
    AM --> IMUDM
    SEC["SecurityEventsConfig"]:::ours --> AEP["SpringAuthorization-<br/>EventPublisher"]:::sec
    AF --> AEP
    AEP --> SEL["SecurityEventLogger"]:::ours
    AM -. "auth events" .-> SEL
    AF -->|granted| AC["AccessController"]:::ours
    classDef boot fill:#e3edf2,stroke:#2e6e8e
    classDef sec fill:#eef3ef,stroke:#5fa035
    classDef ours fill:#fbeee3,stroke:#d9822b
```

*Figure 4.2 - Components. Blue: Spring Boot auto-configuration. Green: Spring Security beans. Orange: our code and configuration.*

### Request flow diagram

```mermaid
flowchart TB
    R["Incoming request"] --> H{"Authorization header?"}
    H -- "yes" --> V{"Credentials valid?"}
    V -- "no" --> F401["401<br/>authentication failed"]
    V -- "yes" --> AU["Authenticated: alice<br/>ROLE_USER, FACTOR_PASSWORD"]
    H -- "no" --> AN["Anonymous: anonymousUser<br/>ROLE_ANONYMOUS"]
    AU --> RULE{"Rule allows<br/>this caller?"}
    AN --> RULE
    RULE -- "yes" --> OK["200 from the controller"]
    RULE -- "no, anonymous" --> A401["401<br/>please authenticate"]
    RULE -- "no, authenticated" --> A403["403<br/>forbidden"]
```

*Figure 4.3 - Request flow. Two of the three rejections are 401; only a known caller without permission gets 403.*

### Security flow diagram

```mermaid
flowchart TB
    subgraph AUTHN ["Phase 1: authentication"]
        B["BasicAuthenticationFilter"] --> AN["AnonymousAuthenticationFilter"]
    end
    subgraph AUTHZ ["Phase 2: authorization"]
        E["ExceptionTranslationFilter"] --> A["AuthorizationFilter"]
    end
    AN --> E
    A --> C["AccessController"]
    B -. "bad credentials" .-> EP401["entry point: 401"]
    A -. "AccessDeniedException" .-> E
    E -. "anonymous" .-> EP["entry point: 401"]
    E -. "authenticated" .-> ADH["AccessDeniedHandler: 403"]
```

*Figure 4.4 - Security flow. ExceptionTranslationFilter sits in front of AuthorizationFilter so it can catch its exception and choose between 401 and 403.*

### Sequence diagram

```mermaid
sequenceDiagram
    participant C as curl
    participant B as BasicAuthenticationFilter
    participant M as AuthenticationManager
    participant X as ExceptionTranslationFilter
    participant A as AuthorizationFilter
    C->>B: GET /api/admin/report, Basic alice
    B->>M: authenticate(alice, password)
    M-->>B: authenticated, ROLE_USER
    Note over B: AuthenticationSuccessEvent
    B->>X: continue
    X->>A: continue
    A->>A: hasRole("ADMIN")? denied
    Note over A: AuthorizationDeniedEvent
    A-->>X: throw AccessDeniedException
    X->>X: anonymous? no
    X-->>C: 403 Forbidden
```

*Figure 4.5 - alice is authenticated first and denied second.*

## 5. Folder Structure

```text
tutorial-01-02-AuthenticationVsAuthorization/
├── README.md                       this guide in Markdown (same chapters)
├── pom.xml                         same dependencies as 01.01
├── mvnw, mvnw.cmd, .mvn/           Maven wrapper
├── Dockerfile                      runtime image for the packaged jar
├── docker-compose.yml              runs the image on port 8080
├── postman/
│   ├── collection.json             9 requests: the access matrix
│   └── environment.json            baseUrl, alice, alice-password
├── docs/
│   ├── architecture.md             the two phases and the rule table
│   ├── request-flow.md             sequence diagrams for 401 and 403
│   ├── annotations.md              every annotation and property
│   └── interview-questions.md      questions with answers
├── database/schema/README.md       no database in this step
├── pdf/tutorial-01-02-guide.pdf    this guide
└── src/
    ├── main/java/com/snncoding/security/authnvsauthz/
    │   ├── AuthenticationVsAuthorizationApplication.java
    │   ├── config/
    │   │   ├── SecurityConfig.java          authorization rules
    │   │   └── OpenApiConfig.java
    │   ├── events/
    │   │   ├── SecurityEventsConfig.java    publishes authorization events
    │   │   └── SecurityEventLogger.java     logs both phases
    │   └── web/
    │       ├── AccessController.java        four access levels
    │       └── dto/
    │           ├── CallerResponse.java
    │           └── MessageResponse.java
    ├── main/resources/
    │   └── application.properties           the user alice
    └── test/java/com/snncoding/security/authnvsauthz/
        ├── BasicAuth.java                   builds the Basic header
        ├── AuthenticationVsAuthorizationApplicationTests.java
        └── web/
            ├── AccessMatrixTests.java
            ├── SecurityEventsTests.java
            └── RealServerStatusCodeTests.java
```

| Folder / package | Purpose |
| --- | --- |
| `authnvsauthz` (root) | The application class. *authn* and *authz* are the common abbreviations for authentication and authorization. |
| `config` | Configuration: the authorization rules (`SecurityConfig`) and the Swagger description. |
| `events` | Everything about observing security decisions. Kept apart because it is optional: delete the package and the access rules still work. |
| `web`, `web/dto` | The REST controller and its JSON records. No security code in here. |
| `src/main/resources` | `application.properties`: the user, its password and its role. |
| `src/test/java` | Three kinds of tests: bean checks, the access matrix with MockMvc, and a real HTTP server. |

> **What changed compared to 01.01**
>
> New: a fixed user in `application.properties`, `SecurityConfig` with authorization rules, the `events` package. Gone: the generated password and the `POST /api/echo` endpoint (CSRF is not the topic of this step). The `pom.xml` has exactly the same dependencies.

## 6. Step-by-Step Implementation

We build the project in nine small steps. Steps 1 to 4 write the code, steps 5 and 6 observe the two phases from the outside, step 7 makes them visible from the inside, and steps 8 and 9 add documentation and tests.

### Step 1 · Create the project

**Goal**

A Spring Boot 4.2 project with web, security and Swagger, like the end state of 01.01.

**Expected outcome**

`./mvnw spring-boot:run` starts and every endpoint is protected by the default security.

**Files created**

`pom.xml`, Maven wrapper, `AuthenticationVsAuthorizationApplication.java`, `application.properties`.

**Code changes**

Generate the project at [start.spring.io](https://start.spring.io): Maven, Java 21, Spring Boot 4.2.0, group `com.snncoding.security`, artifact `tutorial-01-02-authentication-vs-authorization`, package `com.snncoding.security.authnvsauthz`, dependencies *Spring Web* and *Spring Security*. Add springdoc. The dependency list is identical to 01.01:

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

**Why it is needed**

Nothing new has to be added to the build to separate authentication from authorization: both live in `spring-security-core`, `-config` and `-web`, which the starter already brings. This tutorial is about using what is already there.

**Common mistakes**

- Adding `spring-security-test` now. This series introduces it in 01.14; until then the tests build the `Authorization` header by hand so you can see what is sent.

### Step 2 · Give the user a name, a password and a role

**Goal**

Replace the generated `user` with a known user that carries a role.

**Expected outcome**

No "generated security password" in the log. You can log in as `alice` / `alice-password`, and alice holds the authority `ROLE_USER`.

**Files changed**

`application.properties`

**Code changes**

```properties
spring.application.name=tutorial-01-02-authentication-vs-authorization

# AUTHENTICATION: who are you?
spring.security.user.name=alice
spring.security.user.password=alice-password
# Becomes the authority ROLE_USER. Alice does NOT have ROLE_ADMIN.
spring.security.user.roles=USER

springdoc.swagger-ui.path=/swagger-ui.html
springdoc.api-docs.path=/v3/api-docs
logging.level.com.snncoding.security.authnvsauthz.events=INFO
```

**Why it is needed**

To see authorization at work we need a user whose permissions we know. `spring.security.user.*` is the smallest possible change: Spring Boot still builds the `InMemoryUserDetailsManager` of 01.01, it just uses our values instead of `user` and a random UUID. Each role in `spring.security.user.roles` becomes an authority with the prefix `ROLE_`. The password has no `{id}` prefix, so Spring Boot stores it as `{noop}alice-password`.

Notice which line belongs to which question. Name and password are *authentication* data: they prove who you are. The role is *authorization* data: it is carried along so that later rules can decide what you may do.

**Common mistakes**

- Writing `spring.security.user.roles=ROLE_USER`. Spring adds the prefix itself and rejects a role that already starts with `ROLE_` at startup.
- Expecting several users from these properties. They describe exactly one user; several users are defined in code in 01.03.
- Committing real passwords in `application.properties`. Fine for a tutorial user, never for a real one (module 30).

### Step 3 · Write endpoints with different access levels

**Goal**

One endpoint per kind of authorization rule.

**Files created**

`web/AccessController.java`, `web/dto/CallerResponse.java`, `web/dto/MessageResponse.java`.

**Code changes**

```java
@RestController
@RequestMapping("/api")
public class AccessController {

    @GetMapping("/public/whoami")
    public CallerResponse whoAmI() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean realLogin = !(authentication instanceof AnonymousAuthenticationToken);
        return new CallerResponse(
                authentication.getName(),
                realLogin && authentication.isAuthenticated(),
                authentication.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority).sorted().toList(),
                authentication.getClass().getSimpleName());
    }

    @GetMapping("/hello")
    public MessageResponse hello() {
        return new MessageResponse("Hello, you are authenticated!");
    }

    @GetMapping("/user/profile")
    public MessageResponse profile() {
        return new MessageResponse("Your profile: you have the role USER.");
    }

    @GetMapping("/admin/report")
    public MessageResponse adminReport() {
        return new MessageResponse("Admin report: 42 new orders today.");
    }
}

public record CallerResponse(String name, boolean authenticated,
                             List<String> authorities, String type) { }
public record MessageResponse(String message) { }
```

**Why it is needed**

Each URL will get a different rule in step 4. The paths are grouped by audience (`/public`, `/user`, `/admin`), so one matcher per group is enough.

`whoAmI()` is a window into authentication: it returns exactly what Spring Security knows about the caller. It reads the `SecurityContextHolder` directly, which is a first look at a topic covered fully in 01.09 and 01.10. Note the check for `AnonymousAuthenticationToken`: an anonymous token returns `true` from `isAuthenticated()`, a classic trap.

> **No security in the controller**
>
> The controller contains no `if (isAdmin)`. All decisions are made before the request reaches it. Mixing checks into controllers is how endpoints get forgotten.

**Common mistakes**

- Using `authentication.isAuthenticated()` alone to detect a real login. It is `true` for anonymous callers as well. Use `AuthenticationTrustResolver` or check the token type.

### Step 4 · Write the authorization rules

**Goal**

Tell Spring Security which caller may reach which URL.

**Files created**

`config/SecurityConfig.java`

**Code changes**

```java
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/error").permitAll()
                .requestMatchers("/api/public/**").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/user/**").hasRole("USER")
                .anyRequest().authenticated())
            .httpBasic(Customizer.withDefaults())
            .formLogin(Customizer.withDefaults());
        return http.build();
    }
}
```

**Why it is needed**

The default chain of 01.01 has only one rule, `anyRequest().authenticated()`, so it can never produce a 403 for a logged-in user. Declaring our own `SecurityFilterChain` bean makes Spring Boot back off and use ours instead.

| Line | Meaning |
| --- | --- |
| `authorizeHttpRequests(...)` | Configures the `AuthorizationFilter`: phase 2, authorization. |
| `requestMatchers("/error").permitAll()` | Error pages are reachable by everyone. Without it a 403 is forwarded to a protected `/error` and shows up as 401 (you saw this in 01.01). |
| `requestMatchers("/api/public/**").permitAll()` | Anyone, including anonymous callers. |
| `hasRole("ADMIN")` | Requires the authority `ROLE_ADMIN`. alice does not have it. |
| `hasRole("USER")` | Requires `ROLE_USER`. alice has it. |
| `anyRequest().authenticated()` | Everything else, including `/api/hello` and Swagger: any non-anonymous caller. |
| `httpBasic(...)`, `formLogin(...)` | Phase 1, authentication: the same two mechanisms Spring Boot enabled by default. Without them nobody could log in at all. |

The rules are checked from top to bottom and the first matching one decides. That is why the specific rules come first and `anyRequest()` comes last; Spring Security refuses to start if anything follows `anyRequest()`.

> **A first look only**
>
> `SecurityFilterChain`, `HttpSecurity` and request matchers are the topic of tutorial 01.06. Here we use the smallest possible chain so that authorization has something to decide.

**Common mistakes**

- Putting `anyRequest().authenticated()` first. Spring Security fails at startup, because no rule after it could ever match.
- Writing `hasRole("ROLE_ADMIN")`. `hasRole` adds the prefix itself; use `hasAuthority("ROLE_ADMIN")` if you want to spell it out.
- Forgetting `httpBasic()` and `formLogin()`. A custom chain only has what you configure; without a login mechanism every protected request is 403 or 401 forever.

### Step 5 · Observe authentication: 401

**Goal**

See the three ways to end up at 401.

```bash
# 1. Anonymous on the public endpoint: allowed, and look who you are
curl -i http://localhost:8080/api/public/whoami
HTTP/1.1 200
{"name":"anonymousUser","authenticated":false,
 "authorities":["ROLE_ANONYMOUS"],"type":"AnonymousAuthenticationToken"}

# 2. alice on the same endpoint
curl -i -u alice:alice-password http://localhost:8080/api/public/whoami
HTTP/1.1 200
{"name":"alice","authenticated":true,
 "authorities":["FACTOR_PASSWORD","ROLE_USER"],"type":"UsernamePasswordAuthenticationToken"}

# 3. Wrong password, even on the PUBLIC endpoint
curl -i -u alice:wrong http://localhost:8080/api/public/whoami
HTTP/1.1 401
WWW-Authenticate: Basic realm="Realm", charset="UTF-8"

# 4. Anonymous on the admin endpoint: 401, not 403
curl -i http://localhost:8080/api/admin/report
HTTP/1.1 401
WWW-Authenticate: Basic realm="Realm", charset="UTF-8"
```

**Step-by-step explanation**

1. **Request 1.** No header, so `BasicAuthenticationFilter` does nothing. `AnonymousAuthenticationFilter` sets `anonymousUser` with `ROLE_ANONYMOUS`. `permitAll()` accepts it.
2. **Request 2.** The same endpoint now shows alice, her role from step 2, and `FACTOR_PASSWORD`, which Spring Security 7 adds to record that she proved her identity with a password.
3. **Request 3.** `BasicAuthenticationFilter` tries to authenticate and fails. It calls the entry point itself and stops the chain. `AuthorizationFilter` never runs, so `permitAll()` never gets a say. Wrong credentials are always an error, never a silent fallback to anonymous.
4. **Request 4.** The caller is anonymous and `hasRole("ADMIN")` denies. The denial is the same as alice's in step 6, but `ExceptionTranslationFilter` sees an anonymous caller and responds with "please authenticate" (401 and `WWW-Authenticate`) instead of "forbidden".

> **Why 401 for an anonymous caller is correct**
>
> A 403 would tell the client: "logging in will not help". That may be false: an admin who forgot to send credentials would be allowed after logging in. 401 invites the client to authenticate and try again.

### Step 6 · Observe authorization: 403

**Goal**

See a known user being refused.

```bash
# alice may see her profile (ROLE_USER)
curl -i -u alice:alice-password http://localhost:8080/api/user/profile
HTTP/1.1 200
{"message":"Your profile: you have the role USER."}

# alice may not see the admin report (no ROLE_ADMIN)
curl -i -u alice:alice-password http://localhost:8080/api/admin/report
HTTP/1.1 403
{"timestamp":"...","status":403,"error":"Forbidden","path":"/api/admin/report"}
```

**Step-by-step explanation**

1. `BasicAuthenticationFilter` authenticates alice. Phase 1 succeeds.
2. `AuthorizationFilter` evaluates the first matching rule, `hasRole("ADMIN")`, against alice's authorities `[ROLE_USER, FACTOR_PASSWORD]`: denied. It throws `AccessDeniedException`.
3. `ExceptionTranslationFilter` catches it, sees an authenticated (non-anonymous) caller and calls the `AccessDeniedHandler`: `403`, and no `WWW-Authenticate` header, because other credentials would not change anything.
4. Tomcat forwards the 403 to `/error`. Because `/error` is permitted, Spring Boot renders its JSON error body and the client sees the honest 403.

> **Try it without the /error rule**
>
> Remove `requestMatchers("/error").permitAll()` and call the admin report as alice again. With HTTP Basic you still get 403, because the authentication is kept in a request attribute for the error dispatch. With other set-ups (for example a CSRF rejection before authentication, as in 01.01) the error dispatch is anonymous and the 403 turns into a 401. Permitting `/error` removes the whole class of confusion.

A browser behaves the same way, it just starts differently: `curl -H "Accept: text/html" .../api/admin/report` without credentials gets `302` to `/login` (form login's entry point) instead of 401. After logging in as alice the browser shows the 403 error page.

### Step 7 · Make both phases visible with events

**Goal**

One log line per phase, so the order becomes visible.

**Files created**

`events/SecurityEventsConfig.java`, `events/SecurityEventLogger.java`.

**Code changes**

```java
@Configuration
public class SecurityEventsConfig {

    @Bean
    AuthorizationEventPublisher authorizationEventPublisher(ApplicationEventPublisher publisher) {
        return new SpringAuthorizationEventPublisher(publisher);
    }
}

@Component
public class SecurityEventLogger {

    @EventListener
    public void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
        log.info("AUTHENTICATION success: user={} authorities={}",
                event.getAuthentication().getName(), event.getAuthentication().getAuthorities());
    }

    @EventListener
    public void onAuthenticationFailure(AbstractAuthenticationFailureEvent event) {
        log.info("AUTHENTICATION failure: user={} reason={}",
                event.getAuthentication().getName(),
                event.getException().getClass().getSimpleName());
    }

    @EventListener
    public void onAuthorizationDenied(AuthorizationDeniedEvent<?> event) {
        String target = event.getSource() instanceof HttpServletRequest request
                ? request.getMethod() + " " + request.getRequestURI()
                : String.valueOf(event.getSource());
        log.info("AUTHORIZATION denied: user={} target={}",
                event.getAuthentication().get().getName(), target);
    }
}
```

**Expected outcome**

```text
AUTHENTICATION failure: user=alice reason=BadCredentialsException
AUTHORIZATION denied: user=anonymousUser target=GET /api/admin/report
AUTHENTICATION success: user=alice authorities=[ROLE_USER, FactorGrantedAuthority [authority=FACTOR_PASSWORD, ...]]
AUTHORIZATION denied: user=alice target=GET /api/admin/report
```

**Why it is needed**

The log proves the order of the phases: alice's request produces a success line from authentication *and then* a denied line from authorization. A wrong password produces only a failure line: authorization was never reached. An anonymous call produces only a denied line: there was no authentication attempt at all.

Authentication events work out of the box because Spring Boot registers a `DefaultAuthenticationEventPublisher`. Authorization events do not: `AuthorizationFilter` publishes nothing until an `AuthorizationEventPublisher` bean exists. `SpringAuthorizationEventPublisher` publishes denials only; granted decisions are far too frequent to publish by default.

**Common mistakes**

- Calling `event.getAuthentication().get()` outside the request. In `AuthorizationDeniedEvent` it is a lazy `Supplier` that reads the security context of the current thread; after the request it is empty.
- Logging the credentials. Never log `getCredentials()` or the `Authorization` header.

### Step 8 · Document the API with Swagger

**Goal**

Swagger UI can log in as alice and documents 401 and 403 per endpoint.

**Files created**

`config/OpenApiConfig.java`; `@Tag`, `@Operation` and `@ApiResponse` on `AccessController`.

```java
@GetMapping("/admin/report")
@Operation(summary = "Returns an admin report",
        description = "Rule: hasRole('ADMIN'). Alice gets 403.")
@ApiResponse(responseCode = "200", description = "Report returned")
@ApiResponse(responseCode = "401", description = "Not authenticated")
@ApiResponse(responseCode = "403", description = "Authenticated, but without ROLE_ADMIN")
public MessageResponse adminReport() { ... }
```

**Why it is needed**

API consumers need to know which failures to expect. Documenting 401 and 403 separately tells them which one means "fix your credentials" and which one means "ask for a permission".

### Step 9 · Prove the access matrix with tests

**Goal**

Every cell of the access matrix from chapter 4 is a test.

**Files created**

`BasicAuth.java`, `AuthenticationVsAuthorizationApplicationTests.java`, `web/AccessMatrixTests.java`, `web/SecurityEventsTests.java`, `web/RealServerStatusCodeTests.java`.

```bash
./mvnw test

Tests run: 3,  Failures: 0 -- in AuthenticationVsAuthorizationApplicationTests
Tests run: 11, Failures: 0 -- in AccessMatrixTests
Tests run: 3,  Failures: 0 -- in RealServerStatusCodeTests
Tests run: 3,  Failures: 0 -- in SecurityEventsTests
```

Chapter 13 explains each test.

## 7. Source Code Deep Dive

### SecurityConfig.java

**Purpose.** Defines the authorization rules and the authentication mechanisms of the application.

**Responsibilities.**

- Declares one `SecurityFilterChain` bean, which replaces Spring Boot's default chain.
- Maps URL patterns to authorization rules (`permitAll`, `hasRole`, `authenticated`).
- Enables HTTP Basic and form login, so callers can authenticate.

**Lifecycle.** `securityFilterChain(HttpSecurity)` runs once at startup. Spring injects a fresh, prototype-scoped `HttpSecurity` builder; `http.build()` turns the configuration into a `DefaultSecurityFilterChain` with 16 filters, which `FilterChainProxy` uses for every request.

**Relationships.** Its existence makes `SpringBootWebSecurityConfiguration` back off. The rules end up inside an `AuthorizationManager` used by `AuthorizationFilter`. If an `AuthorizationEventPublisher` bean exists, the `AuthorizationFilter` gets it too.

**Methods.** `securityFilterChain(HttpSecurity http)`: package-private `@Bean` method; it does not need to be public.

### AccessController.java

**Purpose.** Four endpoints, each protected by a different rule.

**Responsibilities.** Returns JSON. Contains no security decision: if a method runs, the filters have already allowed the request.

**Lifecycle.** Stateless singleton; safe for concurrent requests.

**Relationships.** Reads `SecurityContextHolder` in `whoAmI()`; uses the two DTO records.

| Method | Mapping | Rule | Explanation |
| --- | --- | --- | --- |
| `whoAmI()` | `GET /api/public/whoami` | `permitAll()` | Describes the current `Authentication`: name, real login or not, authorities, class. |
| `hello()` | `GET /api/hello` | `authenticated()` | Any logged-in caller. |
| `profile()` | `GET /api/user/profile` | `hasRole("USER")` | alice: 200. |
| `adminReport()` | `GET /api/admin/report` | `hasRole("ADMIN")` | alice: 403. Nobody in this tutorial can reach it; 01.03 adds an admin. |

### SecurityEventsConfig.java

**Purpose.** Switches on authorization events.

**Responsibilities.** Registers `SpringAuthorizationEventPublisher`, which forwards authorization denials to Spring's `ApplicationEventPublisher`.

**Lifecycle.** Singleton created at startup, before the filter chain is built, so the chain can pick it up.

**Relationships.** Found by `AuthorizeHttpRequestsConfigurer` and handed to `AuthorizationFilter`.

### SecurityEventLogger.java

**Purpose.** Writes one INFO line per security event.

**Responsibilities.** Three `@EventListener` methods: authentication success, authentication failure (any subclass of `AbstractAuthenticationFailureEvent`), authorization denied.

**Lifecycle.** Listener methods run synchronously, on the request thread, at the moment the event is published.

**Relationships.** Receives events from `ProviderManager` (through `DefaultAuthenticationEventPublisher`) and from `AuthorizationFilter` (through `SpringAuthorizationEventPublisher`).

### OpenApiConfig.java

**Purpose.** Swagger description of the API and its HTTP Basic scheme. Documentation only, exactly as in 01.01.

### CallerResponse, MessageResponse

**Purpose.** Immutable JSON records. `CallerResponse` has four fields: `name`, `authenticated`, `authorities` (sorted, so the output is stable) and `type`.

### application.properties

| Property | Explanation |
| --- | --- |
| `spring.security.user.name` | User name of the single in-memory user. Authentication data. |
| `spring.security.user.password` | Its password, stored as `{noop}alice-password`. Because it is set, nothing is generated or logged. |
| `spring.security.user.roles` | Comma-separated roles; each becomes `ROLE_<name>`. Authorization data. |
| `logging.level...events` | Keeps the event logger at INFO. |
| `springdoc.*` | Swagger paths, as in 01.01. |

## 8. Spring Internals

### The two phases in the chain

```text
HTTP request
   ↓
FilterChainProxy → our SecurityFilterChain
   ↓
HeaderWriterFilter, CsrfFilter, LogoutFilter ...
   ↓
PHASE 1: AUTHENTICATION (who are you?)
   UsernamePasswordAuthenticationFilter   POST /login (form)
   BasicAuthenticationFilter              Authorization: Basic ...
      → AuthenticationManager → DaoAuthenticationProvider
      → InMemoryUserDetailsManager (alice)
      failure: entry point → 401, chain stops
   AnonymousAuthenticationFilter          nobody? → anonymousUser
   ↓   SecurityContextHolder now holds an Authentication, never null
PHASE 2: AUTHORIZATION (what may you do?)
   ExceptionTranslationFilter             wraps the rest, catches exceptions
   AuthorizationFilter                    rules from authorizeHttpRequests
      denied → AccessDeniedException
         anonymous     → entry point         → 401
         authenticated → AccessDeniedHandler → 403
   ↓   granted
DispatcherServlet → AccessController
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
| 14 | **`AnonymousAuthenticationFilter`** |
| 15 | **`ExceptionTranslationFilter`** |
| 16 | **`AuthorizationFilter`** |

*Read left to right, top to bottom. Green: filters 7, 11 and 14 answer "who are you?", filters 15 and 16 answer "what may you do?". Bold: the filters used in this tutorial.*

*Figure 8.1 - The 16 filters of our chain. The list is identical to the default chain of 01.01, because we enabled the same features again; only the rules inside filter 16 changed.*

```text
DEBUG o.s.s.web.DefaultSecurityFilterChain : Will secure any request with filters:
DisableEncodeUrlFilter, WebAsyncManagerIntegrationFilter, SecurityContextHolderFilter,
HeaderWriterFilter, CsrfFilter, LogoutFilter, UsernamePasswordAuthenticationFilter,
DefaultResourcesFilter, DefaultLoginPageGeneratingFilter, DefaultLogoutPageGeneratingFilter,
BasicAuthenticationFilter, RequestCacheAwareFilter, SecurityContextHolderAwareRequestFilter,
AnonymousAuthenticationFilter, ExceptionTranslationFilter, AuthorizationFilter
```

### Internal classes, in execution order

| Class | Phase | What it does in this tutorial |
| --- | --- | --- |
| `BasicAuthenticationFilter` | authentication | Decodes the header with `BasicAuthenticationConverter`, calls the `AuthenticationManager`. On success stores the result in the `SecurityContextHolder` *and* in the request-attribute `SecurityContextRepository`. On failure calls the entry point directly and does not continue the chain. |
| `ProviderManager` | authentication | The `AuthenticationManager`. Asks `DaoAuthenticationProvider`, publishes success or failure events, erases credentials. |
| `DaoAuthenticationProvider` | authentication | Loads alice, checks account flags, compares passwords (`{noop}`), copies her authorities into the result and adds `FACTOR_PASSWORD`. |
| `AnonymousAuthenticationFilter` | authentication | If the context is still empty, supplies an `AnonymousAuthenticationToken`. |
| `ExceptionTranslationFilter` | authorization | Calls the rest of the chain inside a `try`. Turns `AccessDeniedException` into 401 (anonymous, via entry point) or 403 (via `AccessDeniedHandlerImpl`). |
| `AuthorizationFilter` | authorization | Asks `RequestMatcherDelegatingAuthorizationManager` for a decision. Publishes the result, throws `AuthorizationDeniedException` (a subclass of `AccessDeniedException`) when denied. |
| `RequestMatcherDelegatingAuthorizationManager` | authorization | Holds our five rules in order; delegates to the first whose matcher matches. |
| `AuthorityAuthorizationManager` | authorization | Implements `hasRole`/`hasAuthority`: is one of the required authorities among the granted ones? |
| `AuthenticatedAuthorizationManager` | authorization | Implements `authenticated()`: not null, authenticated and not anonymous. |

### How ExceptionTranslationFilter chooses between 401 and 403

```mermaid
flowchart TB
    EX["AccessDeniedException<br/>from AuthorizationFilter"] --> Q{"Is the caller anonymous<br/>(or remember-me)?"}
    Q -- "yes" --> SAVE["save request in RequestCache"]
    SAVE --> EP["AuthenticationEntryPoint<br/>Basic: 401 + WWW-Authenticate<br/>browser: 302 /login"]
    Q -- "no" --> ADH["AccessDeniedHandler<br/>403 Forbidden"]
    AEX["AuthenticationException"] --> EP
```

*Figure 8.2 - The decision that separates the two status codes.*

Simplified from the Spring Security source:

```java
private void handleAccessDeniedException(...) {
    Authentication authentication = securityContextHolderStrategy.getContext().getAuthentication();
    boolean isAnonymous = authenticationTrustResolver.isAnonymous(authentication);
    if (isAnonymous || authenticationTrustResolver.isRememberMe(authentication)) {
        sendStartAuthentication(request, response, chain,
                new InsufficientAuthenticationException("Full authentication is required ..."));
    } else {
        accessDeniedHandler.handle(request, response, exception);
    }
}
```

### How hasRole is evaluated

```mermaid
flowchart TB
    R["GET /api/admin/report"] --> M1{"/error ?"}
    M1 -- no --> M2{"/api/public/** ?"}
    M2 -- no --> M3{"/api/admin/** ?"}
    M3 -- yes --> AAM["AuthorityAuthorizationManager<br/>required: ROLE_ADMIN"]
    AAM --> G{"granted authorities<br/>contain ROLE_ADMIN?"}
    G -- "alice: ROLE_USER,<br/>FACTOR_PASSWORD" --> D["AuthorizationDecision(false)"]
```

*Figure 8.3 - First match wins. The /api/user/** and anyRequest() rules are never consulted for this URL.*

### Where the authorities come from

`UserDetailsServiceAutoConfiguration` builds alice with `User.withUsername("alice").password("{noop}alice-password").roles("USER")`. `roles("USER")` stores the authority `ROLE_USER`. On login, `DaoAuthenticationProvider` creates a `UsernamePasswordAuthenticationToken` with these authorities plus a `FactorGrantedAuthority` named `FACTOR_PASSWORD`. The stored user itself does not hold the factor authority; it belongs to the *login*, not to the user.

### Why a failed login never reaches authorization

`BasicAuthenticationFilter` handles its own failures: it clears the context, calls `AuthenticationEntryPoint.commence(...)` and returns without calling `chain.doFilter`. That design is intentional: if bad credentials fell back to anonymous, a client with an expired password would silently get anonymous content and never notice the problem.

## 9. Database Design

This tutorial has **no database**. alice lives in memory, built from `spring.security.user.*`. There is no ER diagram, no table, no index in this step.

It is still worth looking at how the two concepts will map to tables, because the separation you learned here is also a separation in the data model. In tutorial 02.07 users move to a database with the standard Spring Security schema:

```mermaid
erDiagram
    USERS ||--o{ AUTHORITIES : has
    USERS {
        varchar username PK "authentication"
        varchar password "authentication"
        boolean enabled "authentication"
    }
    AUTHORITIES {
        varchar username FK
        varchar authority "authorization, e.g. ROLE_USER"
    }
```

*Figure 9.1 - Preview (02.07): the user row answers "who", the authority rows answer "what".*

> **Security considerations for the future tables**
>
> - Passwords are stored as hashes only (01.04).
> - A unique index on `authorities(username, authority)` prevents duplicate grants.
> - Who may *change* the authorities table is itself an authorization question: an endpoint that lets users edit their own roles is a privilege escalation bug.

## 10. Swagger/OpenAPI Guide

### How to start Swagger

1. Start the application: `./mvnw spring-boot:run`.
2. Open <http://localhost:8080/swagger-ui.html>.
3. Swagger UI falls under `anyRequest().authenticated()`, so the browser is redirected to `/login`. Sign in as `alice` / `alice-password`.

> *Screenshot placeholder: the login page before Swagger UI*

### How to authenticate

Click **Authorize**, enter `alice` / `alice-password` in the *basicAuth* dialog and confirm. Swagger UI now sends the `Authorization: Basic` header with each call.

> *Screenshot placeholder: the Authorize dialog with basicAuth*

> **Session versus header**
>
> After the form login the browser also has a session cookie. Swagger UI calls therefore stay authenticated even if you click **Logout** in the Authorize dialog. To test anonymous calls, use curl or Postman, or open Swagger UI in a private window.

### How to test endpoints

Expand `GET /api/admin/report`, click **Try it out** and **Execute**. The response is `403` with Spring Boot's JSON error body. Then execute `GET /api/user/profile`: `200`. Same user, same login, different authorization.

> *Screenshot placeholder: GET /api/admin/report in Swagger UI with response 403*

### Endpoint reference

| Endpoint | Rule | Responses | Example body |
| --- | --- | --- | --- |
| `GET /api/public/whoami` | `permitAll()` | 200; 401 (wrong credentials) | `{"name":"alice","authenticated":true,"authorities":["FACTOR_PASSWORD","ROLE_USER"],"type":"UsernamePasswordAuthenticationToken"}` |
| `GET /api/hello` | `authenticated()` | 200; 401 | `{"message":"Hello, you are authenticated!"}` |
| `GET /api/user/profile` | `hasRole("USER")` | 200; 401; 403 | `{"message":"Your profile: you have the role USER."}` |
| `GET /api/admin/report` | `hasRole("ADMIN")` | 200; 401; 403 | `{"status":403,"error":"Forbidden","path":"/api/admin/report"}` for alice |

## 11. H2 Database Guide

The series uses an H2 file database (`jdbc:h2:file:./database/securitydb`) from the first tutorial that stores data. Tutorial 01.02 stores nothing: the user comes from `application.properties`. This chapter therefore shows how the console will be opened later, because it is a perfect authorization example.

### Configuration (preview)

```properties
spring.datasource.url=jdbc:h2:file:./database/securitydb
spring.datasource.username=sa
spring.datasource.password=
spring.h2.console.enabled=true
spring.h2.console.path=/h2-console
```

### H2 Console

The H2 console is an administration tool with full read and write access to the database. Exposing it is an *authorization* decision, and with today's knowledge the rule writes itself:

```java
.requestMatchers("/h2-console/**").hasRole("ADMIN")
```

It would be a mistake to use `permitAll()` for it, even locally, if the port can be reached from other machines. Later tutorials also relax CSRF and frame options for this path, for local development only.

> *Screenshot placeholder: H2 console login screen (from tutorial 02.07 on)*

### Useful queries (from 02.07 on)

```sql
SELECT u.username, a.authority
FROM users u JOIN authorities a ON a.username = u.username
ORDER BY u.username;
```

### Inspecting data

The file lives under `./database/` and survives restarts. Stop the application before opening it with another tool; H2 file mode allows one process at a time.

## 12. Docker Guide

### Dockerfile

The jar is built on your machine with `./mvnw package`; the Dockerfile only copies it onto a JRE image and runs it as a non-root user. The image holds no JDK, no Maven and no source code.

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
    image: tutorial-01-02-authentication-vs-authorization
    container_name: tutorial-01-02-authentication-vs-authorization
    ports:
      - "8080:8080"
    environment:
      SPRING_SECURITY_USER_PASSWORD: alice-password
```

### Environment variables

| Variable | Property | Effect |
| --- | --- | --- |
| `SPRING_SECURITY_USER_NAME` | `spring.security.user.name` | Overrides the user name. |
| `SPRING_SECURITY_USER_PASSWORD` | `spring.security.user.password` | Overrides the password. Set in compose, so you can change it without rebuilding. |
| `SPRING_SECURITY_USER_ROLES` | `spring.security.user.roles` | Try `USER,ADMIN`: alice now gets 200 on the admin report, without any code change. Authorization data changed, authentication did not. |

### Running locally

```bash
./mvnw package               # Windows: mvnw.cmd package
docker compose up --build
curl -u alice:alice-password http://localhost:8080/api/user/profile     # 200
curl -u alice:alice-password http://localhost:8080/api/admin/report     # 403
docker compose down

# add SPRING_SECURITY_USER_ROLES: USER,ADMIN under environment, then:
docker compose up
curl -u alice:alice-password http://localhost:8080/api/admin/report     # 200
```

> **Production note**
>
> Environment variables are better than a password in the image, but they are visible to anyone who can inspect the container. Module 30 uses Docker secrets and Vault.

> **Rebuild the jar first**
>
> `docker compose up --build` copies whatever jar is in `target/`. After a code change, run `./mvnw package` again, or the image runs the old code. Without a jar the build stops at the `COPY` step.

## 13. Testing Guide

The project has 20 tests in four classes. Run them with `./mvnw test`. All requests build the HTTP Basic header by hand with the helper `BasicAuth`; `spring-security-test` arrives in 01.14.

```java
public static String basic(String username, String password) {
    String credentials = username + ":" + password;
    return "Basic " + Base64.getEncoder()
            .encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
}
```

### Unit tests

There is no business logic to unit test: every decision in this tutorial is taken by Spring Security's filters, which only exist in a running application context. All tests are therefore integration tests. Isolated unit tests with Mockito appear once services contain logic.

### Integration tests: AuthenticationVsAuthorizationApplicationTests

Checks the authentication data: which user exists and which authorities it holds.

```java
@Test
void aliceIsStoredWithRoleUserOnly() {
    UserDetails alice = userDetailsService.loadUserByUsername("alice");
    assertThat(alice.getAuthorities())
            .extracting(GrantedAuthority::getAuthority)
            .containsExactly("ROLE_USER");
    assertThat(alice.getPassword()).isEqualTo("{noop}alice-password");
}
```

| Test | What it verifies |
| --- | --- |
| `userComesFromApplicationProperties` | The user is `alice` and no password was generated. |
| `aliceIsStoredWithRoleUserOnly` | Stored authorities are exactly `ROLE_USER` (no factor authority: that belongs to a login). |
| `theGeneratedDefaultUserNoLongerExists` | Loading `user` throws `UsernameNotFoundException`. |

### Security tests: AccessMatrixTests

One test per cell of the access matrix, through the real filters with MockMvc.

```java
@Test
void aliceWithoutRoleAdminOnAdminEndpointGets403() throws Exception {
    mockMvc.perform(get("/api/admin/report").header(HttpHeaders.AUTHORIZATION, alice()))
            .andExpect(status().isForbidden())
            .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));
}

@Test
void anonymousCallerOnAdminEndpointGets401Not403() throws Exception {
    mockMvc.perform(get("/api/admin/report"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("Basic")));
}
```

| Test | Expected |
| --- | --- |
| `anonymousCallerMayCallPublicEndpointAndIsAnonymousUser` | 200, `anonymousUser`, `ROLE_ANONYMOUS` |
| `aliceOnPublicEndpointIsAuthenticatedWithRoleUser` | 200, `alice`, `ROLE_USER` + `FACTOR_PASSWORD` |
| `wrongPasswordFailsEvenOnPublicEndpointBecauseAuthenticationRunsFirst` | 401 |
| `anonymousCallerOnAuthenticatedEndpointGets401` | 401 + `WWW-Authenticate` |
| `aliceOnAuthenticatedEndpointGets200` | 200 |
| `unknownUserGets401LikeAWrongPassword` | 401 |
| `anonymousCallerOnUserEndpointGets401` | 401 |
| `aliceWithRoleUserOnUserEndpointGets200` | 200 |
| `anonymousCallerOnAdminEndpointGets401Not403` | 401 + `WWW-Authenticate` |
| `aliceWithoutRoleAdminOnAdminEndpointGets403` | 403, no `WWW-Authenticate` |
| `wrongPasswordOnAdminEndpointGets401BecauseAuthenticationFailsFirst` | 401 |

### Security tests: SecurityEventsTests

`@RecordApplicationEvents` records every event published during a test; `OutputCaptureExtension` captures the log. Together they prove the *order* of the phases.

```java
assertThat(events.stream()
        .filter(e -> e instanceof AuthenticationSuccessEvent || e instanceof AuthorizationDeniedEvent)
        .map(e -> e.getClass().getSimpleName()))
        .containsExactly("AuthenticationSuccessEvent", "AuthorizationDeniedEvent");
```

| Test | What it verifies |
| --- | --- |
| `aliceOnAdminEndpointIsFirstAuthenticatedThenDenied` | Success event, then denied event, in that order. |
| `wrongPasswordStopsAtAuthenticationAndNeverReachesAuthorization` | One bad-credentials event, no authorization event. |
| `anonymousCallerIsDeniedByAuthorizationWithoutAnyAuthenticationAttempt` | No success event; one denied event for `anonymousUser`. |

### Security tests: RealServerStatusCodeTests

`@SpringBootTest(webEnvironment = RANDOM_PORT)` starts a real Tomcat; the JDK `HttpClient` calls it. Unlike MockMvc, a real server performs the error forward to `/error`, so these tests prove that the client really receives 401, 403 and 200, and that the 403 comes with Spring Boot's JSON error body.

| Test | Expected |
| --- | --- |
| `anonymousCallerOnAdminEndpointGets401` | 401 |
| `aliceOnAdminEndpointGets403WithJsonErrorBody` | 403, body contains `"status":403` |
| `aliceOnUserEndpointGets200` | 200 |

### Manual tests with Postman

Import `postman/collection.json` and `postman/environment.json` and select *Tutorial 01.02 - Local*. The environment already contains alice's credentials. Run the whole collection with the Collection Runner: each request has test scripts.

| # | Request | Expected |
| --- | --- | --- |
| 1 | `GET /api/public/whoami` anonymous | 200, `anonymousUser` |
| 2 | `GET /api/public/whoami` as alice | 200, `ROLE_USER` |
| 3 | `GET /api/public/whoami` wrong password | 401 |
| 4 | `GET /api/hello` anonymous | 401 + `WWW-Authenticate` |
| 5 | `GET /api/hello` as alice | 200 |
| 6 | `GET /api/user/profile` as alice | 200 |
| 7 | `GET /api/admin/report` anonymous | 401 |
| 8 | `GET /api/admin/report` as alice | 403, no `WWW-Authenticate` |
| 9 | `GET /api/admin/report` wrong password | 401 |

> **Postman and cookies**
>
> Postman keeps the `JSESSIONID` cookie between requests. That does not affect this collection: an HTTP Basic login is not stored in the session, so every request is authenticated (or not) by its own `Authorization` header. If you log in through the form in a browser-like way, the session *does* remember you; clear the cookies before testing anonymous calls.

## 14. Common Mistakes

> **❌ Treating "logged in" as "allowed"**
>
> Protecting admin functions with `authenticated()` only. Every customer can then call them. This is broken access control, OWASP A01.

> **✅ Correct approach**
>
> Give every endpoint an explicit rule that names the required role or authority, and test the "authenticated but not allowed" case for each one.

> **❌ Returning 403 for a missing login (or 401 for a missing role)**
>
> Clients and monitoring then draw the wrong conclusion: a 403 tells a client that logging in will not help; a 401 sends a user with a valid login back to the login page forever.

> **✅ Correct approach**
>
> Let `ExceptionTranslationFilter` decide. If you write your own entry point or access denied handler (01.12, 01.13), keep 401 for authentication and 403 for authorization.

> **❌ Checking roles inside controllers**
>
> `if (!user.isAdmin()) return ResponseEntity.status(403)...` in every method. The one method where it is forgotten is the vulnerability.

> **✅ Correct approach**
>
> Central rules in the `SecurityFilterChain` for URLs, method security for business rules (module 07). Controllers stay free of security code.

> **❌ Wrong rule order**
>
> `.requestMatchers("/api/**").authenticated()` before `.requestMatchers("/api/admin/**").hasRole("ADMIN")`. The first rule matches admin URLs too, so every logged-in user gets in.

> **✅ Correct approach**
>
> Specific matchers first, general ones later, `anyRequest()` last. Write a test for the most sensitive URL with a user who must be refused.

> **❌ hasRole("ROLE_ADMIN") or roles=ROLE_USER**
>
> Doubling the prefix: Spring rejects `roles("ROLE_USER")` at startup, and `hasRole("ROLE_ADMIN")` is rejected when the chain is built.

> **✅ Correct approach**
>
> `hasRole("ADMIN")` with `roles("ADMIN")`, or `hasAuthority("ROLE_ADMIN")` when you want to spell out the full authority.

> **❌ isAuthenticated() to detect a real user**
>
> `AnonymousAuthenticationToken.isAuthenticated()` returns `true`.

> **✅ Correct approach**
>
> Use `AuthenticationTrustResolver.isAuthenticated(authentication)` or check for `AnonymousAuthenticationToken`, as `whoAmI()` does.

> **❌ Protecting /error**
>
> Real errors (403, 400, 500) are hidden behind a 401 whenever the error dispatch has no authentication.

> **✅ Correct approach**
>
> `requestMatchers("/error").permitAll()`. Spring Boot's error body contains no sensitive data by default (no stack trace, no message).

## 15. Production Considerations

### Scalability

Authorization rules on URLs are evaluated in memory, per request, with no shared state: they scale with the number of instances. The weak point is authentication data: a user defined in properties must be identical on every instance, and changing a role means redeploying. Real systems keep users and authorities in a database or an identity provider (modules 02, 08, 10).

### Performance

URL rules are cheap: a handful of path comparisons. Authentication is the expensive phase, especially with slow password hashes (01.04) and HTTP Basic, which re-authenticates on every request. Keep the rule list short and ordered so the common paths match early; avoid rules that call databases on every request without caching (module 06 caches permissions).

### Monitoring

Count the two phases separately. Many `AuthenticationFailureBadCredentialsEvent`s from one IP mean brute force (module 12). Many `AuthorizationDeniedEvent`s from one *authenticated* user mean either a broken client or someone probing for endpoints they should not see. A spike of 401 after a release points to login; a spike of 403 points to a changed rule.

### Logging

Log the user name, the target and the outcome, never the credentials. The event logger of this tutorial is a minimal version; module 29 adds request ids, structured logging and persistence for audit trails.

### Observability

Spring Security's Micrometer integration records observations for both phases, so authentication and authorization show up in metrics and traces with their outcome. Module 29 wires them into dashboards.

### Security risks

- **Broken access control**: a missing or too-broad rule. The only reliable defence is a complete access matrix test.
- **Information disclosure through 403**: a 403 confirms that a resource exists. For per-object access (another customer's order) many APIs answer 404 instead.
- **Privilege escalation**: any endpoint that changes roles is itself an admin endpoint.
- **Plain-text password in properties**: acceptable here only because it is a tutorial.

### Best practices

- Deny by default: end the rule list with `anyRequest().authenticated()` or even `denyAll()`.
- Principle of least privilege: give users the smallest set of authorities they need.
- Keep authentication and authorization independently replaceable, as Spring Security does.
- Test every "authenticated but not allowed" combination, not only the happy path.

## 16. Interview Preparation

### Beginner questions

**1. What is the difference between authentication and authorization?**

**Answer:** Authentication establishes who the caller is; authorization decides what that caller may do.

**Explanation:** Authentication must come first: you cannot decide permissions for an unknown identity. In Spring Security, authentication filters run early in the chain, `AuthorizationFilter` runs last.

**2. What do 401 and 403 mean?**

**Answer:** 401: authentication missing or failed. 403: authenticated, but not allowed.

**Explanation:** Despite its name, 401 Unauthorized is about authentication. It must carry a `WWW-Authenticate` header telling the client how to authenticate; 403 does not, because new credentials would not change the answer.

**3. What is a role in Spring Security?**

**Answer:** An authority with the prefix `ROLE_`.

**Explanation:** `roles("USER")` stores `ROLE_USER`; `hasRole("USER")` checks for `ROLE_USER`. `hasAuthority` checks the exact string.

### Intermediate questions

**4. An anonymous user calls an admin-only endpoint. 401 or 403? Why?**

**Answer:** 401.

**Explanation:** `AuthorizationFilter` denies and throws `AccessDeniedException`. `ExceptionTranslationFilter` sees an anonymous caller and starts authentication through the entry point instead of calling the access denied handler. Logging in might help, so 403 would be wrong.

**5. Why does a wrong password fail on a permitAll() endpoint?**

**Answer:** Authentication happens before authorization, and failed authentication ends the request.

**Explanation:** `BasicAuthenticationFilter` calls the entry point on failure and does not continue the chain. Falling back to anonymous would hide expired or wrong credentials from the client.

**6. What is AnonymousAuthenticationToken and why does it exist?**

**Answer:** The `Authentication` of a caller without credentials: `anonymousUser` with `ROLE_ANONYMOUS`.

**Explanation:** It removes `null` checks and lets rules treat anonymous callers uniformly. Its `isAuthenticated()` returns `true`, so use `AuthenticationTrustResolver` to tell it apart.

**7. How are URL authorization rules evaluated?**

**Answer:** In declaration order; the first matching rule decides.

**Explanation:** `RequestMatcherDelegatingAuthorizationManager` walks the list. Specific matchers go first, `anyRequest()` last; Spring refuses rules after `anyRequest()`.

### Senior questions

**8. Where exactly is the 401 vs 403 decision made, and how would you customise each response?**

**Answer:** In `ExceptionTranslationFilter`. Customise with an `AuthenticationEntryPoint` (401) and an `AccessDeniedHandler` (403).

**Explanation:** Configure them with `http.exceptionHandling(e -> e.authenticationEntryPoint(...).accessDeniedHandler(...))`. Authentication failures inside `BasicAuthenticationFilter` use the entry point configured on `httpBasic()`.

**9. What is FACTOR_PASSWORD?**

**Answer:** A factor authority added by Spring Security 7 when a user authenticates with a password.

**Explanation:** It records *how* the identity was proven, so authorization can require multiple factors (password and one-time token, for example). It belongs to the authentication result, not to the stored user.

**10. How do you audit denied requests?**

**Answer:** Register an `AuthorizationEventPublisher` and listen for `AuthorizationDeniedEvent`.

**Explanation:** `SpringAuthorizationEventPublisher` publishes denials only. Authentication events come from Boot's `DefaultAuthenticationEventPublisher`. The authentication inside an authorization event is a lazy supplier: read it during the request.

### Architect questions

**11. Why is it valuable that Spring Security keeps the two phases separate?**

**Answer:** Each can change without the other: switch from Basic to JWT or OAuth2 without touching rules, or change rules without touching login.

**Explanation:** The only contract between them is the `Authentication` object and its authorities. That is also why identity providers (Keycloak, Entra ID) can own authentication while the application keeps authorization.

**12. URL rules, method security or domain checks: where does authorization belong?**

**Answer:** In layers: coarse URL rules at the edge, business rules on service methods, object-level checks (ownership) close to the data.

**Explanation:** URL rules cannot see "order 42 belongs to alice". Defence in depth means a missing URL rule is caught by the method rule and vice versa. Modules 05 to 07 build these layers.

**13. 403 or 404 for a resource the user may not access?**

**Answer:** It depends on whether the existence of the resource is itself sensitive.

**Explanation:** For admin features 403 is honest and helps support. For per-object data in multi-tenant systems, 404 avoids leaking which ids exist (module 14).

## 17. Hands-On Exercises

### Exercise 1 · Make alice an admin

Change `spring.security.user.roles` to `USER,ADMIN`. Which cells of the access matrix change? Which tests fail? Notice that you changed authorization data without touching authentication.

### Exercise 2 · Break the rule order

Add `.requestMatchers("/api/**").authenticated()` right after the `/api/public/**` rule. Predict the status of alice on `/api/admin/report`, then run the tests. Which test catches the mistake?

### Exercise 3 · hasAuthority

Replace `hasRole("USER")` with `hasAuthority("ROLE_USER")`, then with `hasAuthority("USER")`. Explain each result.

### Exercise 4 · Require the password factor

Change the user rule to `.requestMatchers("/api/user/**").hasAllAuthorities("ROLE_USER", "FACTOR_PASSWORD")`. Does alice still get in? What would a login without a password (for example a one-time token, module 24) need?

### Exercise 5 · Log granted decisions

Listen for `AuthorizationGrantedEvent` in `SecurityEventLogger`. Why does nothing appear? Look at `SpringAuthorizationEventPublisher` and find out how to publish granted events too. Why is that off by default?

### Exercise 6 · Remove /error from the rules

Delete the `/error` rule and call the admin report as alice with curl. Then send `POST /api/hello` as alice. Explain why the first stays 403 while the second becomes 401 (hint: which filter rejects the POST, and was alice authenticated at that moment?).

## 18. Further Reading

### Official Spring documentation

- Authentication architecture: [docs.spring.io/spring-security/reference/servlet/authentication/architecture.html](https://docs.spring.io/spring-security/reference/servlet/authentication/architecture.html)
- Authorization architecture: [docs.spring.io/spring-security/reference/servlet/authorization/architecture.html](https://docs.spring.io/spring-security/reference/servlet/authorization/architecture.html)
- Authorize HttpServletRequests: [docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html](https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html)
- Handling security exceptions (ExceptionTranslationFilter): [docs.spring.io/spring-security/reference/servlet/architecture.html](https://docs.spring.io/spring-security/reference/servlet/architecture.html)
- Anonymous authentication: [docs.spring.io/spring-security/reference/servlet/authentication/anonymous.html](https://docs.spring.io/spring-security/reference/servlet/authentication/anonymous.html)
- Authorization events: [docs.spring.io/spring-security/reference/servlet/authorization/events.html](https://docs.spring.io/spring-security/reference/servlet/authorization/events.html)
- Multi-factor authentication: [docs.spring.io/spring-security/reference/servlet/authentication/mfa.html](https://docs.spring.io/spring-security/reference/servlet/authentication/mfa.html)

### OWASP references

- OWASP Top 10, A01 Broken Access Control: [owasp.org/Top10/A01_2021-Broken_Access_Control](https://owasp.org/Top10/A01_2021-Broken_Access_Control/)
- OWASP Authorization Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html)
- OWASP Authentication Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html)

### RFC references

- RFC 9110 - HTTP Semantics: 401 Unauthorized, 403 Forbidden and the `WWW-Authenticate` header
- RFC 7617 - The 'Basic' HTTP Authentication Scheme

### In this series

01.01 Default Security · 01.03 InMemoryUserDetailsManager · 01.06 SecurityFilterChain · 01.09 SecurityContext · 01.11 Roles · 01.12 AuthenticationEntryPoint · 01.13 AccessDeniedHandler · 05 Role Based Authorization · 07 Method Level Security · 13 Multi-Factor Authentication · 29 Security Auditing

## 19. Summary

### What was learned

Security asks two questions in a fixed order. Authentication filters answer *who are you?* and leave an `Authentication` in the security context: alice with `ROLE_USER` and `FACTOR_PASSWORD`, or `anonymousUser`. The `AuthorizationFilter` answers *what may you do?* by matching the request against ordered rules. `ExceptionTranslationFilter` turns a denial into 401 for anonymous callers and 403 for known ones; failed credentials end in 401 before authorization even starts. Events and tests made each step visible.

### Key takeaways

- 401 = authentication problem, 403 = authorization problem.
- An anonymous caller denied by a rule gets 401, because logging in might help.
- Wrong credentials fail everywhere, even on `permitAll()` endpoints.
- Roles are authorities with the `ROLE_` prefix; Spring Security 7 adds factor authorities on login.
- Rules are ordered, first match wins; deny by default.
- Permit `/error`, so status codes stay honest.

### Important classes

`Authentication`, `AnonymousAuthenticationToken`, `UsernamePasswordAuthenticationToken`, `GrantedAuthority`, `SecurityFilterChain`, `HttpSecurity`, `AuthorizationFilter`, `AuthorizationManager`, `ExceptionTranslationFilter`, `AuthenticationEntryPoint`, `AccessDeniedHandler`, `AccessDeniedException`, `AuthenticationException`, `SpringAuthorizationEventPublisher`.

### Important annotations

`@Configuration`, `@Bean`, `@Component`, `@EventListener`, `@RestController`, `@GetMapping`, `@SpringBootTest`, `@AutoConfigureMockMvc`, `@RecordApplicationEvents`, `@LocalServerPort`.

### Important design patterns

- **Separation of concerns**: authentication and authorization communicate only through the `Authentication` object.
- **Chain of Responsibility**: filters, and the ordered list of request matchers.
- **Strategy**: `AuthorizationManager`, `AuthenticationEntryPoint` and `AccessDeniedHandler` are exchangeable.
- **Null Object**: `AnonymousAuthenticationToken` instead of `null`.
- **Observer**: security events and `@EventListener`.

## 20. Next Tutorial

## 01.03 InMemoryUserDetailsManager

This tutorial had exactly one user, which is why nobody could ever reach the admin report. The `spring.security.user.*` properties cannot describe more.

Tutorial 01.03 defines users in code with an `InMemoryUserDetailsManager` bean: alice the user and an administrator, each with their own roles. You will see Spring Boot back off completely (no more `spring.security.user.*`), fill the empty cell of the access matrix with a 200 for the admin, and learn the `UserDetails` and `User` builder that every later user store (database, LDAP) also produces.

```mermaid
flowchart TB
    A["01.01 Default Security"] --> B["01.02 Authentication vs Authorization"] --> C["01.03 InMemoryUserDetailsManager"] --> D["01.04 PasswordEncoder"] --> E["01.05 HTTP Basic"] --> F["01.06 SecurityFilterChain"]
    style B fill:#5fa035,color:#fff
```

*Figure 20.1 - The road ahead in module 01.*

## Appendix A: Annotation Reference

Every annotation used in this tutorial. Security itself is configured with a `@Bean`, not with security annotations; method security annotations such as `@PreAuthorize` arrive in module 07.

### @SpringBootApplication

**Purpose.** Component scanning plus auto-configuration. **Lifecycle.** Processed at startup; auto-configuration runs after our beans, so the default chain backs off when `SecurityConfig` defines one. **Example.** `AuthenticationVsAuthorizationApplication`. **Common mistake.** Placing it in a sub-package so `config` is not scanned and the default chain stays active. **Related.** `@EnableAutoConfiguration`.

### @Configuration

**Purpose.** Declares a class that contributes beans. **Lifecycle.** Parsed at startup; `@Bean` methods are proxied to return singletons. **Example.** `SecurityConfig`, `SecurityEventsConfig`, `OpenApiConfig`. **Common mistake.** Adding `@EnableWebSecurity` out of habit: Spring Boot already enables web security. **Related.** `@Bean`.

### @Bean

**Purpose.** Registers the method's return value as a bean. **Lifecycle.** Called once at startup (singleton). **Example.** `securityFilterChain(HttpSecurity)`, `authorizationEventPublisher(...)`. **Common mistake.** Defining two `SecurityFilterChain` beans without `securityMatcher` and `@Order` (module 20). **Related.** `@Configuration`, `@Order`.

### @Component

**Purpose.** Marks a class for component scanning. **Lifecycle.** Singleton created at startup. **Example.** `SecurityEventLogger`. **Common mistake.** Forgetting it on a listener class: the `@EventListener` methods are then never registered. **Related.** `@Service`, `@Repository`.

### @EventListener

**Purpose.** Registers a method as a listener for the event type of its parameter. **Lifecycle.** Called synchronously on the publishing thread. **Example.** `onAuthorizationDenied(AuthorizationDeniedEvent<?>)`. **Common mistake.** Expecting authorization events without an `AuthorizationEventPublisher` bean. **Related.** `@TransactionalEventListener`, `@Async`.

### @RestController, @RequestMapping, @GetMapping

**Purpose.** JSON controller, common path prefix, `GET` mappings. **Lifecycle.** Registered at startup; invoked only after the security filters allowed the request. **Example.** `AccessController`. **Common mistake.** A path in the controller that no security rule anticipated, so it silently falls into `anyRequest()`. **Related.** `@PostMapping`.

### @OpenAPIDefinition, @Info, @SecurityScheme, @SecurityRequirement

**Purpose.** Swagger metadata and the HTTP Basic scheme. **Lifecycle.** Read by springdoc when the document is built. **Example.** `OpenApiConfig`. **Common mistake.** Believing they secure anything. **Related.** `@Tag`.

### @Tag, @Operation, @ApiResponse

**Purpose.** Group and document endpoints and their status codes. **Example.** `@ApiResponse(responseCode = "403", description = "Authenticated, but without ROLE_ADMIN")`. **Common mistake.** Documenting 401 and 403 with the same text. **Related.** `@Parameter`.

### @SpringBootTest

**Purpose.** Starts the full context; with `webEnvironment = RANDOM_PORT` also a real server. **Lifecycle.** Contexts are cached across test classes with the same configuration; `RANDOM_PORT` creates a separate one. **Example.** All test classes. **Common mistake.** Hard-coding port 8080 in tests. **Related.** `@LocalServerPort`.

### @AutoConfigureMockMvc

**Purpose.** `MockMvc` wired with the security filters. **Example.** `AccessMatrixTests`. **Common mistake.** Expecting it to perform the `/error` forward; it does not. Package in Boot 4: `org.springframework.boot.webmvc.test.autoconfigure`. **Related.** `@WebMvcTest`.

### @RecordApplicationEvents

**Purpose.** Records all application events published during each test into an injectable `ApplicationEvents`. **Lifecycle.** Cleared before every test method. **Example.** `SecurityEventsTests`. **Common mistake.** Asserting on events published on another thread. **Related.** `ApplicationEvents`.

### @ExtendWith(OutputCaptureExtension.class)

**Purpose.** Captures `System.out` and `System.err`, including log output, as a `CapturedOutput` parameter. **Example.** Checking the "AUTHORIZATION denied" log line. **Common mistake.** Asserting on output whose log level is switched off. **Related.** `CapturedOutput`.

### @LocalServerPort, @Autowired, @Test

**Purpose.** Inject the random server port; inject beans; mark JUnit 5 tests. **Common mistake.** Importing `org.junit.Test` (JUnit 4). **Related.** `@BeforeEach`.

## Appendix B: Class Reference

### Authentication

**Purpose.** The result of phase 1, the input of phase 2. **Methods.** `getName()`, `getPrincipal()`, `getAuthorities()`, `isAuthenticated()`, `getCredentials()`. **Relationships.** Produced by `AuthenticationManager`, stored in `SecurityContext`, read by `AuthorizationManager`. **Usage.** `whoAmI()` describes it.

### AnonymousAuthenticationToken

**Purpose.** The `Authentication` of a caller without credentials. **Methods.** As `Authentication`; `getName()` returns `anonymousUser`. **Relationships.** Created by `AnonymousAuthenticationFilter`; recognised by `AuthenticationTrustResolver.isAnonymous()`. **Usage.** Decides 401 vs 403 in `ExceptionTranslationFilter`.

### UsernamePasswordAuthenticationToken

**Purpose.** Request and result of a user name and password login. **Methods.** `unauthenticated(...)`, `authenticated(...)`. **Relationships.** Built by `BasicAuthenticationConverter`, returned by `DaoAuthenticationProvider`. **Usage.** The `type` alice sees in `whoami`.

### GrantedAuthority, SimpleGrantedAuthority, FactorGrantedAuthority

**Purpose.** A permission string. **Methods.** `getAuthority()`. **Relationships.** Held by `UserDetails` and `Authentication`; compared by `AuthorityAuthorizationManager`. `FactorGrantedAuthority` (Spring Security 7) also records when the factor was issued. **Usage.** `ROLE_USER`, `FACTOR_PASSWORD`.

### SecurityFilterChain / HttpSecurity

**Purpose.** The ordered filter list and its builder. **Methods.** `authorizeHttpRequests(...)`, `httpBasic(...)`, `formLogin(...)`, `build()`. **Relationships.** Our bean replaces Boot's default. **Usage.** `SecurityConfig`; in depth in 01.06.

### AuthorizationFilter

**Purpose.** Phase 2: grants or denies the request. **Methods.** `doFilter(...)`, `setAuthorizationEventPublisher(...)`. **Relationships.** Uses an `AuthorizationManager<HttpServletRequest>`; throws `AuthorizationDeniedException`. **Usage.** Configured by `authorizeHttpRequests`.

### AuthorizationManager and its implementations

**Purpose.** Decides access. **Methods.** `authorize(Supplier<Authentication>, T)`, returning an `AuthorizationResult`. **Implementations.** `RequestMatcherDelegatingAuthorizationManager` (the ordered rules), `AuthorityAuthorizationManager` (`hasRole`, `hasAuthority`), `AuthenticatedAuthorizationManager` (`authenticated()`), and a constant manager for `permitAll()`. **Usage.** Custom implementations in module 05.

### ExceptionTranslationFilter

**Purpose.** Turns security exceptions into HTTP responses. **Methods.** `doFilter(...)`, `sendStartAuthentication(...)`. **Relationships.** Uses `AuthenticationTrustResolver`, `AuthenticationEntryPoint`, `AccessDeniedHandler`, `RequestCache`. **Usage.** The 401/403 switch of this tutorial.

### AuthenticationEntryPoint

**Purpose.** Starts authentication. **Methods.** `commence(request, response, AuthenticationException)`. **Implementations.** `BasicAuthenticationEntryPoint` (401 + `WWW-Authenticate`), `LoginUrlAuthenticationEntryPoint` (302 to `/login`), `DelegatingAuthenticationEntryPoint`. **Usage.** Custom one in 01.12.

### AccessDeniedHandler

**Purpose.** Handles a denied, authenticated caller. **Methods.** `handle(request, response, AccessDeniedException)`. **Implementations.** `AccessDeniedHandlerImpl` (403 via `sendError`). **Usage.** Custom one in 01.13.

### AuthenticationException / AccessDeniedException

**Purpose.** The failure of each phase. **Subclasses.** `BadCredentialsException`, `UsernameNotFoundException`, `InsufficientAuthenticationException`; `AuthorizationDeniedException`. **Relationships.** Caught by `ExceptionTranslationFilter`, or handled directly by authentication filters. **Usage.** 401 and 403.

### AuthenticationTrustResolver

**Purpose.** Classifies an `Authentication`. **Methods.** `isAnonymous(...)`, `isRememberMe(...)`, `isFullyAuthenticated(...)`, `isAuthenticated(...)`. **Usage.** The correct way to detect a real login.

### SpringAuthorizationEventPublisher, AuthorizationDeniedEvent

**Purpose.** Publish and represent authorization denials. **Methods.** `publishAuthorizationEvent(...)`; `getAuthentication()` (a `Supplier`), `getSource()` (the request), `getAuthorizationResult()`. **Usage.** `SecurityEventsConfig` and `SecurityEventLogger`.

### AuthenticationSuccessEvent, AbstractAuthenticationFailureEvent

**Purpose.** Authentication outcomes. **Subclasses.** `AuthenticationFailureBadCredentialsEvent` and one per exception type. **Relationships.** Published by `ProviderManager` through `DefaultAuthenticationEventPublisher`, registered by Spring Boot. **Usage.** Module 12 builds brute force protection on them.
