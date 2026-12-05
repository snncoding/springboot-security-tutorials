# 01.02 - Authentication vs Authorization

**Spring Security From Beginner To Architect** · Module 01 Basic Authentication · Step 2 of 15

Who are you, and what may you do? Two questions, asked in a fixed order, and the reason one failure is a 401 and the other a 403.

| Material | Where |
|---|---|
| Full guide (PDF, English) | [pdf/tutorial-01-02-guide.pdf](pdf/tutorial-01-02-guide.pdf) |
| Full guide (PDF, Turkish) | [pdf/tutorial-01-02-guide-tr.pdf](pdf/tutorial-01-02-guide-tr.pdf) |
| Postman | [postman/collection.json](postman/collection.json), [postman/environment.json](postman/environment.json) |
| Extra docs | [docs/](docs/) |

Quick start (user `alice`, password `alice-password`):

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

### Monday morning at the bookshop

A small online bookshop has just moved its back office to a new REST API. Two people use it every day:

- **Alice** works in customer support. She looks up customers and answers their questions.
- **Bob** is the shop manager. Every morning he reads the sales report: how many orders came in, how much money the shop made.

The team followed tutorial 01.01 and switched on security. Every endpoint now says *"you must be logged in"*. Everybody was happy, until Alice, out of curiosity, typed the address of the sales report into her browser. She was logged in, so the application showed it to her. Margins, revenue, supplier prices: all of it.

Nobody broke in. Alice used her own, valid login. The application simply never asked the second question.

### Two questions, not one

Every request that reaches a secured application has to answer two different questions, in this order:

1. **Who are you?** The caller proves an identity, usually with a user name and a password. This is **authentication**.
2. **What may you do?** The application decides whether *this* identity may perform *this* action. This is **authorization**.

"You must be logged in" answers only the first question. Alice is who she says she is. That says nothing about whether she may read the sales report.

> **An everyday analogy**
>
> At the airport, passport control checks *who you are*. Your boarding pass decides *which plane you may board*. A valid passport does not get you into the cockpit.

### What happens if we ignore it

- **Data leaks from the inside.** Most damaging access problems are not hackers guessing passwords, but valid users reaching data that was never meant for them. OWASP ranks this, *broken access control*, as the number one web application risk.
- **Privilege escalation.** If a support account can reach manager functions, anyone who steals a support password owns the shop.
- **Confusing support tickets.** "I get an error since the release" is useless. "I get 401" and "I get 403" point to two different problems and two different teams: one is about logging in, the other about permissions.
- **Audits fail.** Regulations such as GDPR or PCI DSS require that people see only the data their job needs.

### Real-world examples

- **Hospital.** A nurse and a doctor log in the same way. Only the doctor may prescribe medication. The difference is purely authorization.
- **Online banking.** Every customer logs in. Each may see only their own accounts.
- **Company intranet.** Everybody reads the news page; only HR reads salaries.
- **Public APIs.** The product catalogue is open to everybody, orders need a login, and price changes need a staff role.

### Common use cases

- Public pages next to pages for logged-in users next to pages for administrators.
- Telling a client exactly why a request failed: "log in first" or "you are not allowed".
- Recording who logged in and who was refused what, for support and audits.

### When NOT to use what we build here

> **This tutorial is a teaching setup**
>
> The application has a single user whose password sits in a configuration file in plain text. That is fine for learning one idea at a time and for nothing else. Tutorial 01.03 adds more users, 01.04 hashes passwords, and module 02 moves users into a database.

The rules we write decide by *address*: "everything under `/api/admin` is for managers". They cannot decide by *data*: "only the customer who placed order 42 may see it". Rules about data belong in method security (module 07) and object-level checks (module 14).

> **The question for this tutorial**
>
> When Alice is refused the sales report, and a stranger without any login is refused the same report, should both get the same answer? And if not, how does the application know which answer to give?

## 2. What We Are Building

### Learning objectives

After this tutorial you will be able to:

1. Explain the difference between authentication and authorization, and why authentication always comes first.
2. Predict whether a refused request gets `401 Unauthorized` or `403 Forbidden`, and explain why.
3. Explain why a caller without any login still has an identity in Spring Security: the anonymous user.
4. Give a user a role and write access rules with `permitAll()`, `authenticated()` and `hasRole()`.
5. Make both decisions visible in the log with security events.
6. Prove every combination of caller and endpoint with automated tests.

### Actors

| Actor | Credentials | Role | In the story |
| --- | --- | --- | --- |
| Anonymous visitor | none | none | Anyone on the internet, or a script that forgot to send a login. |
| Alice | `alice` / `alice-password` | `USER` | Customer support: may use the normal back office, not the sales report. |
| Caller with a wrong password | `alice` / `wrong` | (none: never proven) | A typo, an expired password or somebody guessing. |
| Bob | arrives in 01.03 | `ADMIN` | The manager. This tutorial has one user only, so nobody can open the report yet. |

### Endpoints

| Method | Path | Who may call it | Returns |
| --- | --- | --- | --- |
| GET | `/api/public/whoami` | Everybody, even without a login | Who the application thinks you are |
| GET | `/api/hello` | Anybody who is logged in | A greeting |
| GET | `/api/user/profile` | Logged in with role `USER` | A profile message |
| GET | `/api/admin/report` | Logged in with role `ADMIN` | The sales report |

### Expected behaviour, in plain words

- The *whoami* page answers everybody, and tells them who they are: "anonymous" or "alice".
- Somebody who is not logged in and asks for a protected page is told: **"log in first"** (401).
- Alice, who is logged in but lacks the manager role, is told on the sales report: **"I know who you are, and no"** (403).
- A wrong password is rejected everywhere, even on the public page. The application never silently treats it as "no login".
- Every decision leaves a line in the log.

### Where this tutorial sits

|  | Tutorial | What it adds |
| --- | --- | --- |
| Previous | 01.01 Default Security | Spring Boot locks every endpoint; one generated user; only "logged in or not". |
| **This** | **01.02 Authentication vs Authorization** | **A known user with a role, first access rules, 401 vs 403.** |
| Next | 01.03 InMemoryUserDetailsManager | Several users defined in code, including Bob the manager. |

### The reader's view

```mermaid
flowchart TB
    subgraph YOU ["What you do"]
        A["Send a request<br/>with or without a login"]
    end
    subgraph APP ["What the application asks"]
        Q1{"Who are you?"}
        Q2{"What may you do?"}
    end
    subgraph SEE ["What you see"]
        R401["401<br/>log in first"]
        R403["403<br/>known, but not allowed"]
        R200["200<br/>the data"]
    end
    A --> Q1
    Q1 -- "wrong password" --> R401
    Q1 -- "proven, or no login at all" --> Q2
    Q2 -- "allowed" --> R200
    Q2 -- "not allowed, no login" --> R401
    Q2 -- "not allowed, logged in" --> R403
```

*Figure 2.1 - Reader perspective. Two questions, three possible answers.*

Read the diagram from the top. The first question can fail only one way: wrong credentials. The second question has three outcomes, and the difference between the two refusals is simply whether the caller is logged in.

### High-level architecture

```mermaid
flowchart TB
    C["Client<br/>curl, Postman, browser, Swagger UI"] -->|"HTTP + optional login"| APP
    subgraph APP ["Spring Boot application"]
        G1["Identity check<br/>who are you?"] --> G2["Access check<br/>what may you do?"]
        G2 -->|allowed| CTRL["REST endpoints<br/>public, hello, profile, report"]
        G1 -. "user and role" .-> CONF["Configuration<br/>alice, role USER"]
        G2 -. "rules" .-> RULES["Access rules<br/>per URL"]
        G1 -. "events" .-> LOG["Security log"]
        G2 -. "events" .-> LOG
    end
```

*Figure 2.2 - High-level architecture. Two checks stand between the client and the endpoints.*

The endpoints themselves contain no security code. Both checks happen before a request reaches them. Chapter 9 shows which Spring Security components play the two boxes.

## 3. See the Final Result First

This is what the finished application does. Start it later in Chapter 5 and run the same commands; for now, just read the answers. Each block shows the request, the status code and the body.

### What succeeds

```bash
# Anybody may ask "who am I?"
curl -i http://localhost:8080/api/public/whoami
HTTP/1.1 200
{"name":"anonymousUser","authenticated":false,
 "authorities":["ROLE_ANONYMOUS"],"type":"AnonymousAuthenticationToken"}

# Alice asks the same question
curl -i -u alice:alice-password http://localhost:8080/api/public/whoami
HTTP/1.1 200
{"name":"alice","authenticated":true,
 "authorities":["FACTOR_PASSWORD","ROLE_USER"],"type":"UsernamePasswordAuthenticationToken"}

# Alice opens her profile: she has the role USER
curl -i -u alice:alice-password http://localhost:8080/api/user/profile
HTTP/1.1 200
{"message":"Your profile: you have the role USER."}
```

Two surprises are worth noting already. A caller without a login is not "nobody": the application calls it `anonymousUser`. And Alice holds two permissions, her role and a marker that says she logged in with a password. Chapter 7 explains both.

### What is rejected

```bash
# A stranger asks for the sales report: "log in first"
curl -i http://localhost:8080/api/admin/report
HTTP/1.1 401
WWW-Authenticate: Basic realm="Realm", charset="UTF-8"

# Alice asks for the sales report: "I know you, and no"
curl -i -u alice:alice-password http://localhost:8080/api/admin/report
HTTP/1.1 403
{"timestamp":"...","status":403,"error":"Forbidden","path":"/api/admin/report"}

# Wrong password, even on the PUBLIC page
curl -i -u alice:wrong http://localhost:8080/api/public/whoami
HTTP/1.1 401
WWW-Authenticate: Basic realm="Realm", charset="UTF-8"
```

Look at the headers. Both 401 answers carry `WWW-Authenticate`: the server tells the client *how* to log in. The 403 has no such header, because logging in again would not change anything.

### What the log says

```text
AUTHENTICATION failure: user=alice reason=BadCredentialsException
AUTHORIZATION denied: user=anonymousUser target=GET /api/admin/report
AUTHENTICATION success: user=alice authorities=[ROLE_USER, FactorGrantedAuthority [authority=FACTOR_PASSWORD, ...]]
AUTHORIZATION denied: user=alice target=GET /api/admin/report
```

Each line belongs to one of the two questions. Alice's request to the report produces two lines: first she is recognised, then she is refused. The wrong password produces only one line: the second question is never asked.

### In a browser

A browser gets a friendlier version of the same answers. Without a login, opening `/api/admin/report` redirects to a login page (`302` to `/login`) instead of a bare 401. After signing in as Alice, the browser shows an error page with status 403.

> *Screenshot placeholder: the 403 error page after logging in as alice in the browser*

### The whole picture

| Endpoint | No login | Alice | Wrong password |
| --- | --- | --- | --- |
| `/api/public/whoami` | 200 | 200 | 401 |
| `/api/hello` | 401 | 200 | 401 |
| `/api/user/profile` | 401 | 200 | 401 |
| `/api/admin/report` | 401 | **403** | 401 |

This table is the target of the whole tutorial. There is exactly one 403 in it. By the end of Chapter 6 you will be able to explain every cell.

> **Checkpoint #1**
>
> **Question.** A stranger and Alice are both refused the sales report. Why does the stranger get 401 and Alice 403, when neither of them has the manager role?
>
> **Answer.** Because the right next step is different. The stranger might be Bob who forgot to send his login, so the application says "log in first". Alice is already known, and logging in again would not give her a role she does not have, so the application says "no".

## Part 2 · Build

Build the application in nine small steps, see progress after each one, and check every cell of the behaviour matrix.

## 4. Project Setup

### Technology stack

| Technology | Version | Role in this tutorial |
| --- | --- | --- |
| Java | 21 | Language and runtime (records for the JSON responses). |
| Spring Boot | 4.2.0 | Auto-configuration, embedded Tomcat, the default user. |
| Spring Security | 7.2.0 | Both checks: identity and access. |
| springdoc-openapi | 3.2.1 | Swagger UI. |
| Maven wrapper | 3.9 | Build without a global Maven install. |

Nothing new compared to 01.01. This tutorial is about *using* what the security starter already brings.

### Dependencies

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

| Dependency | What it adds | Why we need it |
| --- | --- | --- |
| `spring-boot-starter-webmvc` | Spring MVC, Jackson, embedded Tomcat | The REST endpoints. |
| `spring-boot-starter-security` | Spring Security core, config and web | Identity check, access rules, events. Everything this tutorial teaches lives here. |
| `springdoc-openapi-starter-webmvc-ui` | OpenAPI document and Swagger UI | Try the endpoints in the browser and document 401 and 403. |
| `spring-boot-starter-webmvc-test` | JUnit 5, AssertJ, MockMvc, Spring test support | Tests for every cell of the behaviour matrix. |

> **Not yet: spring-security-test**
>
> The series adds `spring-security-test` in 01.14. Until then the tests build the login header by hand, so you can see exactly what a client sends.

### Configuration

```properties
spring.application.name=tutorial-01-02-authentication-vs-authorization

# AUTHENTICATION: who are you?
spring.security.user.name=alice
spring.security.user.password=alice-password
# AUTHORIZATION data: becomes ROLE_USER. Alice does NOT have ROLE_ADMIN.
spring.security.user.roles=USER

springdoc.swagger-ui.path=/swagger-ui.html
springdoc.api-docs.path=/v3/api-docs
logging.level.com.snncoding.security.authnvsauthz.events=INFO
```

### Folder structure

```text
tutorial-01-02-AuthenticationVsAuthorization/
├── pom.xml                         same dependencies as 01.01
├── Dockerfile, .dockerignore       jar-only image                 (changed)
├── docker-compose.yml              sets alice's password          (changed)
├── postman/                        9 requests: the matrix          (changed)
├── docs/                           architecture, flow, questions   (changed)
├── pdf/tutorial-01-02-guide.pdf    this guide
└── src/
    ├── main/java/com/snncoding/security/authnvsauthz/
    │   ├── AuthenticationVsAuthorizationApplication.java
    │   ├── config/
    │   │   ├── SecurityConfig.java          access rules           (new)
    │   │   └── OpenApiConfig.java
    │   ├── events/                                                 (new)
    │   │   ├── SecurityEventsConfig.java    switches on access events
    │   │   └── SecurityEventLogger.java     one log line per decision
    │   └── web/
    │       ├── AccessController.java        four access levels     (new)
    │       └── dto/CallerResponse.java, MessageResponse.java
    ├── main/resources/application.properties   alice and her role  (changed)
    └── test/java/.../authnvsauthz/
        ├── BasicAuth.java                   builds the login header (new)
        ├── AuthenticationVsAuthorizationApplicationTests.java
        └── web/AccessMatrixTests.java, SecurityEventsTests.java,
                RealServerStatusCodeTests.java                      (new)
```

| Folder / package | Purpose |
| --- | --- |
| `authnvsauthz` | The root package. *authn* and *authz* are the usual short forms of authentication and authorization. |
| `config` | The access rules and the Swagger description. |
| `events` | Observing decisions. Optional: delete the package and the rules still work. |
| `web`, `web/dto` | The REST controller and its JSON records. No security code. |
| `src/test/java` | Stored-user checks, the matrix with MockMvc, the matrix with a real server, event order. |

> **Compared with 01.01**
>
> New: a fixed user with a role, our own access rules, the `events` package. Removed: the generated password and the `POST /api/echo` endpoint (CSRF is not this tutorial's topic; it returns in module 15).

## 5. Step-by-Step Implementation

Nine steps. Steps 1 to 4 write the code, steps 5 and 6 watch the two questions fail in different ways, step 7 makes them visible from the inside, steps 8 and 9 add documentation and tests. The application runs after every step.

### Step 1 · Create the project

- **Goal:** A running Spring Boot 4.2 project with web, security and Swagger.
- **Why it matters:** We start from the secure-by-default state of 01.01 and change it one piece at a time.
- **Files created:** `pom.xml`, Maven wrapper, `AuthenticationVsAuthorizationApplication.java`, `application.properties`
- **Files changed:** none

#### Code

Generate the project at [start.spring.io](https://start.spring.io): Maven, Java 21, Spring Boot 4.2.0, group `com.snncoding.security`, artifact `tutorial-01-02-authentication-vs-authorization`, package `com.snncoding.security.authnvsauthz`, dependencies *Spring Web* and *Spring Security*. Add springdoc as shown in Chapter 4.

```java
@SpringBootApplication
public class AuthenticationVsAuthorizationApplication {
    public static void main(String[] args) {
        SpringApplication.run(AuthenticationVsAuthorizationApplication.class, args);
    }
}
```

#### Explanation

With the security starter on the class path, Spring Boot locks every endpoint and creates one user called `user` with a random password, exactly as in 01.01.

#### Expected result

The application starts on port 8080 and prints `Using generated security password: ...`.

#### Verification

```bash
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
curl -i http://localhost:8080/anything      # 401
```

#### Common mistakes

- Adding `spring-security-test` now: it is not needed until 01.14.
- Choosing Spring Boot 3.x: the series uses Spring Security 7, which needs Boot 4.

### Step 2 · Give the user a name, a password and a role

- **Goal:** Replace the generated user with Alice, who carries the role `USER`.
- **Why it matters:** Access rules need a user whose permissions we know.
- **Files created:** none
- **Files changed:** `application.properties`

#### Code

```properties
spring.security.user.name=alice
spring.security.user.password=alice-password
spring.security.user.roles=USER
```

#### Explanation

Spring Boot still builds the same in-memory user as in 01.01; it now uses our values instead of `user` and a random password. Look at which line answers which question: name and password are *authentication* data, they prove who Alice is. The role is *authorization* data, carried along so that rules can later decide what she may do. Each role becomes a permission with the prefix `ROLE_`: Alice holds `ROLE_USER`.

#### Expected result

No generated password in the log. Alice can log in.

#### Verification

```bash
curl -i -u alice:alice-password http://localhost:8080/v3/api-docs   # 200: alice is logged in
curl -i -u user:whatever        http://localhost:8080/v3/api-docs   # 401: "user" is gone
```

#### Common mistakes

- Writing `roles=ROLE_USER`. Spring adds the prefix itself and refuses to start with a role that already has it.
- Expecting several users from these properties. They describe exactly one; 01.03 defines more in code.
- Committing a real password. Fine for a tutorial user, never for a real one (module 30).

### Step 3 · Write endpoints with different access levels

- **Goal:** One endpoint for each kind of access: everybody, logged in, role USER, role ADMIN.
- **Why it matters:** Each endpoint will get a different rule in step 4, so we can observe every outcome.
- **Files created:** `web/AccessController.java`, `web/dto/CallerResponse.java`, `web/dto/MessageResponse.java`
- **Files changed:** none

#### Code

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

#### Explanation

The paths are grouped by audience (`/public`, `/user`, `/admin`), so one rule per group is enough. `whoAmI()` is our window into the first question: it returns exactly what Spring Security knows about the caller. It checks for the anonymous type explicitly, because an anonymous caller also reports itself as "authenticated" (Chapter 7 explains this trap).

> **No security in the controller**
>
> There is no `if (isAdmin)` anywhere. Every decision is taken before a request reaches the controller. Security checks spread over controllers are how one endpoint gets forgotten.

#### Expected result

Alice can call all four endpoints, including the report: we have not written any rule yet.

#### Verification

```bash
curl -u alice:alice-password http://localhost:8080/api/admin/report
{"message":"Admin report: 42 new orders today."}      # the bug from Chapter 1
```

#### Common mistakes

- Using `isAuthenticated()` alone to detect a real login. It is `true` for the anonymous caller too.

> **Checkpoint #2**
>
> **Question.** After step 3, Alice can read the admin report. She has a valid login and the role USER. Which of the two questions has the application asked, and which has it skipped?
>
> **Answer.** It asked "who are you?" (Alice proved her identity) and skipped "what may you do?". The only rule is still 01.01's "any logged-in caller", which is exactly the problem of the story.

### Step 4 · Write the access rules

- **Goal:** Tell Spring Security which caller may reach which URL.
- **Why it matters:** This is the second question. Without it, "logged in" means "allowed everywhere".
- **Files created:** `config/SecurityConfig.java`
- **Files changed:** none

#### Code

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

#### Explanation

| Line | Meaning |
| --- | --- |
| `authorizeHttpRequests(...)` | The list of access rules: the second question. |
| `requestMatchers("/error").permitAll()` | Error pages are open, so a real 403 is shown as 403 (step 6 explains why). |
| `"/api/public/**"` → `permitAll()` | Everybody, with or without a login. |
| `"/api/admin/**"` → `hasRole("ADMIN")` | Needs `ROLE_ADMIN`. Alice does not have it. |
| `"/api/user/**"` → `hasRole("USER")` | Needs `ROLE_USER`. Alice has it. |
| `anyRequest().authenticated()` | Everything else, including `/api/hello` and Swagger: any real login. |
| `httpBasic(...)`, `formLogin(...)` | How callers log in: the first question. A custom configuration has only what you switch on. |

The rules are read from top to bottom and the **first match wins**. Specific paths first, `anyRequest()` last. Declaring this bean replaces Spring Boot's default configuration from 01.01.

> **A first look only**
>
> `SecurityFilterChain` and `HttpSecurity` get a whole tutorial in 01.06. Here we use the smallest configuration that lets the second question say "no".

#### Expected result

Alice can no longer read the report. The bug from Chapter 1 is fixed.

#### Verification

```bash
curl -i -u alice:alice-password http://localhost:8080/api/admin/report    # 403
curl -i -u alice:alice-password http://localhost:8080/api/user/profile    # 200
```

#### Common mistakes

- Putting `anyRequest()` first: Spring refuses to start, because no rule after it could ever match.
- Writing `hasRole("ROLE_ADMIN")`: `hasRole` adds the prefix itself. Use `hasAuthority("ROLE_ADMIN")` to spell it out.
- Forgetting `httpBasic()` and `formLogin()`: nobody can log in any more.

### Step 5 · Observe "who are you?" failing: 401

- **Goal:** See the three different ways to end up with 401.
- **Why it matters:** Knowing why a 401 happened is the first step of every login support ticket.
- **Files created:** none
- **Files changed:** none: observation only

#### Code

```bash
# A. Anonymous on the public page: allowed
curl -i http://localhost:8080/api/public/whoami                     # 200, anonymousUser

# B. Wrong password, even on the PUBLIC page
curl -i -u alice:wrong http://localhost:8080/api/public/whoami      # 401

# C. Anonymous on a page that needs a login
curl -i http://localhost:8080/api/hello                             # 401

# D. Anonymous on the admin page: 401, not 403
curl -i http://localhost:8080/api/admin/report                      # 401
```

#### Explanation

1. **A.** No login at all is not an error. The caller becomes the anonymous user, and the public rule accepts it.
2. **B.** A login that fails is an error, everywhere. The first question fails and the request ends there; the public rule is never consulted. If a wrong password quietly fell back to "anonymous", a client with an expired password would never notice.
3. **C and D.** The anonymous caller reaches the rules, and the rules say no. Because the caller is not logged in, the answer is "log in first", whatever the reason for the refusal.

Chapter 9 shows the exact place in Spring Security where B stops and where C and D are turned into 401.

#### Expected result

Every 401 carries `WWW-Authenticate: Basic realm="Realm"`.

#### Verification

Run the four commands; compare with the table at the end of Chapter 3.

#### Common mistakes

- Expecting a wrong password to be ignored on public pages.
- Expecting 403 for an anonymous caller on an admin page. A 403 would say "logging in will not help", which may be false: Bob would be allowed after logging in.

### Step 6 · Observe "what may you do?" failing: 403

- **Goal:** See a known user being refused.
- **Why it matters:** This is the case the story was about: a valid login, the wrong permission.
- **Files created:** none
- **Files changed:** none: observation only

#### Code

```bash
curl -i -u alice:alice-password http://localhost:8080/api/user/profile
HTTP/1.1 200
{"message":"Your profile: you have the role USER."}

curl -i -u alice:alice-password http://localhost:8080/api/admin/report
HTTP/1.1 403
{"timestamp":"...","status":403,"error":"Forbidden","path":"/api/admin/report"}
```

#### Explanation

1. The first question succeeds: Alice is Alice.
2. The second question looks for the first matching rule, `hasRole("ADMIN")`, and compares it with Alice's permissions `[ROLE_USER, FACTOR_PASSWORD]`: no match.
3. Alice is logged in, so the answer is "forbidden": 403, without `WWW-Authenticate`.
4. The server turns the 403 into Spring Boot's JSON error body by forwarding it to `/error`. That page is open (step 4), so the client sees an honest 403.

> **Why /error is permitted**
>
> If `/error` were protected, an error page rendered for a caller who is not logged in at that moment would itself be refused, and the real status would be replaced by a 401. With HTTP Basic, Alice's 403 happens to survive, but other failures (for example a rejected `POST`) turn into a misleading 401. Exercise 6 lets you see it.

#### Expected result

200 on the profile, 403 on the report.

#### Verification

In a browser: without a login, `/api/admin/report` redirects to `/login`. After signing in as Alice, the same address shows a 403 error page.

#### Common mistakes

- Treating 403 as a login problem and asking the user to log in again. It will never help.

> **Checkpoint #3**
>
> **Question.** Alice sends a *wrong* password to the admin report. Does she get 401 or 403?
>
> **Answer.** 401. The first question fails, so the second one is never asked. That the report would have refused her anyway does not matter: the application never learns who she is.

### Step 7 · Make both questions visible in the log

- **Goal:** One log line per decision, so the order of the two questions becomes visible.
- **Why it matters:** Support and audits need to know who logged in and who was refused what.
- **Files created:** `events/SecurityEventsConfig.java`, `events/SecurityEventLogger.java`
- **Files changed:** none

#### Code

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

    private static final Logger log = LoggerFactory.getLogger(SecurityEventLogger.class);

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

#### Explanation

Spring Security announces its decisions as Spring application events; any bean can listen with `@EventListener`. Login events are switched on by Spring Boot. Access events are not: they appear only after we register the publisher bean in `SecurityEventsConfig`. By default it announces refusals only, because "allowed" happens on nearly every request.

#### Expected result

```text
AUTHENTICATION failure: user=alice reason=BadCredentialsException
AUTHORIZATION denied: user=anonymousUser target=GET /api/admin/report
AUTHENTICATION success: user=alice authorities=[ROLE_USER, FactorGrantedAuthority [...]]
AUTHORIZATION denied: user=alice target=GET /api/admin/report
```

#### Verification

Repeat the requests of steps 5 and 6 and watch the console. Alice on the report: success, *then* denied. Wrong password: only a failure. Anonymous: only a denied line.

#### Common mistakes

- Reading `event.getAuthentication().get()` outside the request. It is evaluated lazily and is empty once the request is over.
- Logging the password or the `Authorization` header. Never.

### Step 8 · Document the API with Swagger

- **Goal:** Swagger UI can log in as Alice and documents 401 and 403 for each endpoint.
- **Why it matters:** API consumers must know which failure means "fix your login" and which means "ask for a permission".
- **Files created:** `config/OpenApiConfig.java`
- **Files changed:** `AccessController.java` (documentation annotations)

#### Code

```java
@GetMapping("/admin/report")
@Operation(summary = "Returns an admin report",
        description = "Rule: hasRole('ADMIN'). Alice gets 403.")
@ApiResponse(responseCode = "200", description = "Report returned")
@ApiResponse(responseCode = "401", description = "Not authenticated")
@ApiResponse(responseCode = "403", description = "Authenticated, but without ROLE_ADMIN")
public MessageResponse adminReport() { ... }
```

#### Explanation

`OpenApiConfig` declares an HTTP Basic scheme, exactly as in 01.01, so Swagger UI shows an **Authorize** button. The annotations only document; they protect nothing.

#### Expected result

Swagger UI lists four endpoints, each with its possible status codes.

#### Verification

Open `http://localhost:8080/swagger-ui.html`, log in as Alice, execute the admin report: 403. Chapter 10 has the details.

#### Common mistakes

- Documenting 401 and 403 with the same text.

### Step 9 · Prove the behaviour with tests

- **Goal:** Every cell of the matrix becomes an automated test.
- **Why it matters:** A missing or misordered rule is invisible until a test calls the endpoint as the wrong user.
- **Files created:** `BasicAuth.java`, `AccessMatrixTests.java`, `SecurityEventsTests.java`, `RealServerStatusCodeTests.java`
- **Files changed:** `AuthenticationVsAuthorizationApplicationTests.java`

#### Code

```java
@Test
void aliceWithoutRoleAdminOnAdminEndpointGets403() throws Exception {
    mockMvc.perform(get("/api/admin/report").header(HttpHeaders.AUTHORIZATION, alice()))
            .andExpect(status().isForbidden())
            .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));
}
```

#### Explanation

Each test sends one kind of caller to one endpoint and checks the status and the headers. Chapter 13 explains all 20 tests and maps them to the rows of Chapter 6.

#### Expected result

```bash
./mvnw test
Tests run: 20, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

#### Verification

Change `hasRole("ADMIN")` to `authenticated()` and run the tests again: the 403 test fails. Undo the change.

#### Common mistakes

- Testing only the happy path. The important tests are the refusals.
- Hard-coding port 8080 in tests that start a real server.

## 6. Verify the Behaviour

This tutorial is both an *authentication* and an *authorization* topic, so the matrix has one row per kind of caller (anonymous, valid login, wrong password, unknown user) on each access level. Run every request yourself; each row is also an automated test (Chapter 13).

### Behaviour matrix

| # | Scenario | Expected | Request | Evidence |
| --- | --- | --- | --- | --- |
| 1 | Anonymous, public page | 200 | `GET /api/public/whoami` | `anonymousUser`, `ROLE_ANONYMOUS` |
| 2 | Alice, public page | 200 | `-u alice:alice-password` `/api/public/whoami` | `alice`, `FACTOR_PASSWORD`, `ROLE_USER` |
| 3 | Wrong password, public page | 401 | `-u alice:wrong` `/api/public/whoami` | `WWW-Authenticate`; log: `AUTHENTICATION failure` |
| 4 | Anonymous, login needed | 401 | `GET /api/hello` | `WWW-Authenticate`; log: `AUTHORIZATION denied: user=anonymousUser` |
| 5 | Alice, login needed | 200 | `-u alice:alice-password` `/api/hello` | `Hello, you are authenticated!` |
| 6 | Unknown user | 401 | `-u mallory:x` `/api/hello` | Same response as a wrong password |
| 7 | Anonymous, role USER needed | 401 | `GET /api/user/profile` | `WWW-Authenticate` |
| 8 | Alice, role USER needed | 200 | `-u alice:alice-password` `/api/user/profile` | `you have the role USER` |
| 9 | Anonymous, role ADMIN needed | 401 | `GET /api/admin/report` | `WWW-Authenticate`; log: denied for `anonymousUser` |
| 10 | Alice, role ADMIN needed | 403 | `-u alice:alice-password` `/api/admin/report` | No `WWW-Authenticate`; JSON `"status":403`; log: success, then denied |
| 11 | Wrong password, role ADMIN needed | 401 | `-u alice:wrong` `/api/admin/report` | Log: failure only, no denied line |
| 12 | Browser, anonymous, admin page | 302 | `-H "Accept: text/html"` `/api/admin/report` | `Location: /login` |

### Why did this happen?

#### Rows 1 and 2: the public page shows who you are

Both callers pass, because the rule for `/api/public/**` accepts everybody. The interesting part is the body. Without a login you are not "nobody" but a placeholder identity called `anonymousUser`. With a login you are `alice`, and you carry your role plus a marker saying you proved yourself with a password.

#### Rows 3, 6 and 11: a failed login ends the request

The first question fails, so the application stops immediately and answers 401, whatever the rule for the page would have been. A public page does not help (row 3), and the log of row 11 has no access line: the second question was never asked. An unknown user name (row 6) gets exactly the same answer as a wrong password, so an attacker cannot use the response to find out which user names exist.

#### Rows 4, 7 and 9: no login, page not open

The anonymous caller passes the first question (there was nothing to check) and reaches the rules. The rules refuse. Because the caller is not logged in, the refusal becomes "log in first": 401 with instructions in `WWW-Authenticate`. Row 9 is the important one: the page is for administrators, yet the answer is still 401, because an administrator who forgot the login would be let in after logging in.

#### Rows 5 and 8: logged in and allowed

Both questions succeed. `/api/hello` needs any real login; `/api/user/profile` needs the role USER, which Alice has.

#### Row 10: logged in, not allowed

The only 403 of the matrix. Alice passes the first question and fails the second. The log shows both lines, in that order. There is no `WWW-Authenticate` header, because no login would change the answer.

#### Row 12: same decision, different client

For a browser, "log in first" is a redirect to a login page rather than a bare 401. The decision is the same as in row 9; only the way of asking for a login differs.

Chapter 9 shows the internal mechanism behind each group of rows.

### Request flow

```mermaid
flowchart TB
    R["Incoming request"] --> H{"Login sent?"}
    H -- "yes" --> V{"Login correct?"}
    V -- "no" --> F401["401<br/>rows 3, 6, 11"]
    V -- "yes" --> AU["Caller: alice<br/>ROLE_USER, FACTOR_PASSWORD"]
    H -- "no" --> AN["Caller: anonymousUser<br/>ROLE_ANONYMOUS"]
    AU --> RULE{"First matching rule<br/>allows this caller?"}
    AN --> RULE
    RULE -- "yes" --> OK["200<br/>rows 1, 2, 5, 8"]
    RULE -- "no, anonymous" --> A401["401 or 302 /login<br/>rows 4, 7, 9, 12"]
    RULE -- "no, logged in" --> A403["403<br/>row 10"]
```

*Figure 6.1 - Request flow. Every row of the matrix ends in one of the four boxes at the bottom.*

> **Checkpoint #4**
>
> **Question.** You change Alice's role to `USER,ADMIN` and restart. Which rows of the matrix change, and which tests fail?
>
> **Answer.** Only row 10 changes: 403 becomes 200. The tests that expect Alice to be refused the report fail, and so does the test that checks her stored roles. Name and password did not change, so no authentication row moves. You changed authorization data only.

## Part 3 · Understand

You have seen the behaviour. Now name the concepts, read the code as architecture, and look inside Spring Security.

## 7. Core Concepts

**Reused from 01.01:** Spring Boot's default security (every endpoint locked, HTTP Basic and form login) and the idea of a filter chain in front of the application. See 01.01, Chapter 7.

**Met here, taught later:** the `SecurityFilterChain` in depth (01.06), the `SecurityContext` (01.09, 01.10), roles in depth (01.11), custom 401 and 403 responses (01.12, 01.13), multi-factor login (module 13).

#### Authentication: "who are you?"

- **You see:** A 200 with your name on `whoami`, or a 401 for a wrong password (rows 2 and 3).
- **Spring stores:** An `Authentication` object: the principal (`alice`), the authorities, and whether it is authenticated. The password is erased from it after a successful login.
- **Why it matters:** It is the input for every later decision. Authorization never sees a password, only this object.
- **Mistakes:** Thinking that a successful login grants access. It only establishes identity.

#### Authorization: "what may you do?"

- **You see:** 200 or a refusal on a protected page (rows 8 and 10).
- **Spring stores:** Nothing per request. It evaluates the rules against the `Authentication` and the request and returns a decision: granted or denied.
- **Why it matters:** It is the check that was missing in the story. Broken access control is OWASP's number one risk.
- **Mistakes:** Protecting sensitive pages with "logged in" only.

|  | Authentication | Authorization |
| --- | --- | --- |
| Question | Who are you? | What may you do? |
| Input | Credentials (password, token, certificate) | `Authentication` + request |
| Output | `Authentication` with principal and authorities | Granted or denied |
| Failure | `AuthenticationException` → 401 | `AccessDeniedException` → 403 (or 401 if anonymous) |
| Changes when… | you switch login technology | business rules change |

#### Principal and credentials

- **You see:** `"name":"alice"` in `whoami`. You never see the password again after sending it.
- **Spring stores:** The principal is the identity; the credentials are the proof. Spring keeps the first and erases the second.
- **Why it matters:** Access rules can use the identity without ever touching secrets.
- **Mistakes:** Logging `getCredentials()` or the `Authorization` header.

#### Authority and role

- **You see:** `ROLE_USER` in Alice's `authorities`.
- **Spring stores:** A list of `GrantedAuthority` strings. A role is an authority whose name starts with `ROLE_`. `roles=USER` stores `ROLE_USER`; `hasRole("USER")` checks for `ROLE_USER`.
- **Why it matters:** Rules compare required authorities with granted ones. Spring does not interpret the strings; their meaning is yours.
- **Mistakes:** Doubling the prefix: `roles=ROLE_USER` or `hasRole("ROLE_ADMIN")`.

#### Factor authority (new in Spring Security 7)

- **You see:** `FACTOR_PASSWORD` next to `ROLE_USER` (row 2).
- **Spring stores:** A `FactorGrantedAuthority` added to the login result. It records *how* the identity was proven, and when. It belongs to the login, not to the stored user.
- **Why it matters:** Rules can require several factors (for example a password and a one-time code). This is the basis of multi-factor login (module 13).
- **Mistakes:** Expecting `containsExactly("ROLE_USER")` on a logged-in caller in tests.

#### The anonymous caller

- **You see:** `anonymousUser` with `ROLE_ANONYMOUS` (row 1).
- **Spring stores:** An `AnonymousAuthenticationToken` whenever no login was sent. The security context is never empty.
- **Why it matters:** Rules treat "nobody" like any other caller, and code never needs `null` checks. `permitAll()` accepts it; `authenticated()` does not.
- **Mistakes:** `isAuthenticated()` returns `true` for this token. Check the type, or use `AuthenticationTrustResolver`.

#### 401 Unauthorized and 403 Forbidden

- **You see:** 401 with `WWW-Authenticate` (rows 3, 4, 9); 403 without it (row 10).
- **Spring stores:** Nothing. Two strategies produce the responses: the *authentication entry point* ("please log in": 401 or a redirect to `/login`) and the *access denied handler* ("no": 403).
- **Why it matters:** RFC 9110 defines 401 as missing or invalid credentials and requires `WWW-Authenticate`. 403 means the server understood and refuses; logging in again will not help. The name "Unauthorized" is a historical mistake: 401 is about authentication.
- **Mistakes:** Returning 403 for a missing login, or 401 for a missing role.

> **Memory hook**
>
> **401**: "I don't know who you are. Tell me." **403**: "I know exactly who you are. No."

#### Ordered access rules

- **You see:** The five lines inside `authorizeHttpRequests`.
- **Spring stores:** An ordered list of (matcher, rule) pairs, built once at startup.
- **Why it matters:** The first matching rule decides; later rules are not consulted. Order is part of the security.
- **Mistakes:** A broad rule such as `/api/**` above a specific one such as `/api/admin/**`.

#### Security events

- **You see:** The `AUTHENTICATION` and `AUTHORIZATION` log lines.
- **Spring stores:** Nothing; events are published and forgotten. Login events are on by default in Spring Boot; access events need a publisher bean.
- **Why it matters:** Auditing, brute-force detection (module 12), support.
- **Mistakes:** Expecting access events without the publisher bean.

> **Checkpoint #5**
>
> **Question.** `whoami` for an anonymous caller returns `"authenticated":false`, yet the anonymous token's `isAuthenticated()` returns `true`. Why does our controller report `false`?
>
> **Answer.** Because `whoAmI()` first checks whether the object is an `AnonymousAuthenticationToken`. The anonymous token is a valid *identity object*, so it says it is authenticated, but it is not a *real login*. Code that needs a real login must check the type.

## 8. Source Code Deep Dive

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

*Figure 8.1 - Components. Blue: Spring Boot auto-configuration. Green: Spring Security. Orange: our code and configuration.*

Our code touches Spring Security in only three places: the rules (`SecurityConfig`), the event publisher (`SecurityEventsConfig`) and the listener (`SecurityEventLogger`). The user is configuration, not code. The controller depends on nothing security-related except reading the current caller.

### SecurityConfig

- **Purpose:** Defines how callers log in and which caller may reach which URL.
- **Responsibilities:** Declares one `SecurityFilterChain` bean; lists the access rules; enables HTTP Basic and form login.
- **Dependencies:** `HttpSecurity`, injected by Spring.
- **Lifecycle:** `securityFilterChain(...)` runs once at startup. `http.build()` produces a chain of 16 filters used for every request.
- **Relationships:** Its existence makes Spring Boot's default chain back off. The rules end up in the `AuthorizationFilter`.
- **Methods:** `securityFilterChain(HttpSecurity http)`: a package-private `@Bean` method; it does not need to be public.
- **Design:** All URL rules in one place, ordered from specific to general, ending with a deny-by-default `anyRequest().authenticated()`. The `/error` rule comes first so error pages never hide the real status.

### AccessController

- **Purpose:** Four endpoints, one per access level.
- **Responsibilities:** Return JSON. Make no security decision: if a method runs, access was already granted.
- **Dependencies:** `SecurityContextHolder` (only in `whoAmI()`), the two DTO records.
- **Lifecycle:** Stateless singleton; safe for concurrent requests.
- **Relationships:** Reached only through the security filters.
- **Design:** Paths grouped by audience (`/public`, `/user`, `/admin`) so one matcher per group is enough. Documentation annotations describe 401 and 403 separately.

| Method | Mapping | Rule | What it does |
| --- | --- | --- | --- |
| `whoAmI()` | `GET /api/public/whoami` | `permitAll()` | Describes the current caller: name, real login or not, sorted authorities, token class. |
| `hello()` | `GET /api/hello` | `authenticated()` | A greeting for any real login. |
| `profile()` | `GET /api/user/profile` | `hasRole("USER")` | Alice: 200. |
| `adminReport()` | `GET /api/admin/report` | `hasRole("ADMIN")` | Alice: 403. Bob arrives in 01.03. |

### SecurityEventsConfig

- **Purpose:** Switches on access events.
- **Responsibilities:** Registers a `SpringAuthorizationEventPublisher`, which forwards access refusals to Spring's event bus.
- **Dependencies:** `ApplicationEventPublisher`.
- **Lifecycle:** Singleton created before the filter chain is built, so the chain can pick it up.
- **Relationships:** Found by the `authorizeHttpRequests` configurer and handed to `AuthorizationFilter`.
- **Methods:** `authorizationEventPublisher(ApplicationEventPublisher)`.
- **Design:** Kept in its own package: observation is optional and can be removed without changing behaviour.

### SecurityEventLogger

- **Purpose:** One INFO line per security decision.
- **Responsibilities:** Listens for login success, login failure and access denied.
- **Dependencies:** SLF4J logger only.
- **Lifecycle:** Listener methods run synchronously on the request thread, at the moment the event is published.
- **Relationships:** Receives login events from `ProviderManager` and access events from `AuthorizationFilter`.
- **Methods:** `onAuthenticationSuccess`: logs name and authorities. `onAuthenticationFailure`: logs name and the exception type, never the password. `onAuthorizationDenied`: logs the caller and `METHOD /path`.
- **Design:** Listens for the abstract failure event, so every failure reason (bad password, unknown user, locked account) is covered by one method.

### OpenApiConfig, CallerResponse, MessageResponse

- **OpenApiConfig:** Swagger metadata and the HTTP Basic scheme. Documentation only, as in 01.01.
- **CallerResponse:** Immutable record: `name`, `authenticated`, `authorities` (sorted, so output is stable), `type`.
- **MessageResponse:** Immutable record with one `message`.

### application.properties

| Property | Question | Explanation |
| --- | --- | --- |
| `spring.security.user.name` | who | Name of the single in-memory user. |
| `spring.security.user.password` | who | Stored as `{noop}alice-password`: no hashing yet (01.04). |
| `spring.security.user.roles` | what | Comma-separated; each becomes `ROLE_<name>`. |
| `logging.level...events` | - | Keeps the event logger at INFO. |

## 9. Spring Security Internals

Now the boxes of Chapter 2 get their real names. Everything below happens inside one component: the security filter chain that sits in front of Spring MVC.

### The two questions in the filter chain

```text
HTTP request
   ↓
FilterChainProxy → our SecurityFilterChain
   ↓
HeaderWriterFilter, CsrfFilter, LogoutFilter ...
   ↓
QUESTION 1: WHO ARE YOU?
   UsernamePasswordAuthenticationFilter   POST /login (form)
   BasicAuthenticationFilter              Authorization: Basic ...
      → ProviderManager → DaoAuthenticationProvider → InMemoryUserDetailsManager
      failure: entry point → 401, the chain stops here
   AnonymousAuthenticationFilter          nothing sent? → anonymousUser
   ↓   the SecurityContext now always holds an Authentication
QUESTION 2: WHAT MAY YOU DO?
   ExceptionTranslationFilter             wraps the rest, catches exceptions
   AuthorizationFilter                    our rules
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

*Read left to right, top to bottom. Filters 7, 11 and 14 answer "who are you?"; filters 15 and 16 answer "what may you do?". Bold: the filters used in this tutorial.*

*Figure 9.1 - The 16 filters of our chain. The list is identical to 01.01's default chain, because we switched on the same features; only the rules inside filter 16 changed.*

You can print this list yourself: set `logging.level.org.springframework.security=DEBUG` and look for `Will secure any request with filters` at startup.

### Security flow

```mermaid
flowchart TB
    subgraph AUTHN ["Question 1: who are you?"]
        B["BasicAuthenticationFilter"] --> AN["AnonymousAuthenticationFilter"]
    end
    subgraph AUTHZ ["Question 2: what may you do?"]
        E["ExceptionTranslationFilter"] --> A["AuthorizationFilter"]
    end
    AN --> E
    A --> C["AccessController"]
    B -. "bad credentials" .-> EP401["entry point: 401"]
    A -. "AccessDeniedException" .-> E
    E -. "anonymous" .-> EP["entry point: 401"]
    E -. "authenticated" .-> ADH["AccessDeniedHandler: 403"]
```

*Figure 9.2 - Security flow. ExceptionTranslationFilter sits in front of AuthorizationFilter so it can catch its exception and choose between 401 and 403.*

Rows 3, 6 and 11 of the matrix leave through the dotted line at the top left. Rows 4, 7 and 9 leave through "anonymous", row 10 through "authenticated".

### Sequence: Alice and the admin report (row 10)

```mermaid
sequenceDiagram
    participant C as curl
    participant B as Basic filter
    participant M as ProviderManager
    participant X as ExceptionTranslation
    participant A as Authorization filter
    C->>B: GET /api/admin/report
    B->>M: authenticate(alice)
    M-->>B: ok, ROLE_USER
    Note over M: success event
    B->>X: next filter
    X->>A: next filter
    A->>A: hasRole ADMIN? no
    Note over A: denied event
    A-->>X: AccessDenied
    X->>X: anonymous? no
    X-->>C: 403 Forbidden
```

*Figure 9.3 - Alice is authenticated first and denied second; the two events appear in the same order in the log. "Basic filter" is BasicAuthenticationFilter, "ExceptionTranslation" is ExceptionTranslationFilter, "Authorization filter" is AuthorizationFilter.*

### Internal classes, in execution order

| Class | Question | What it does here |
| --- | --- | --- |
| `BasicAuthenticationFilter` | who | Decodes the header, calls the `AuthenticationManager`. On success stores the result in the `SecurityContextHolder` and in a request attribute. On failure calls the entry point itself and does *not* continue the chain. |
| `ProviderManager` | who | The `AuthenticationManager`. Delegates to a provider, publishes success or failure events, erases credentials. |
| `DaoAuthenticationProvider` | who | Loads Alice, checks account flags, compares the password, copies her authorities and adds `FACTOR_PASSWORD`. |
| `AnonymousAuthenticationFilter` | who | If the context is still empty, supplies an `AnonymousAuthenticationToken`. |
| `ExceptionTranslationFilter` | what | Runs the rest of the chain inside a `try`; turns `AccessDeniedException` into 401 or 403. |
| `AuthorizationFilter` | what | Asks the `AuthorizationManager` for a decision, publishes it, throws `AuthorizationDeniedException` when denied. |
| `RequestMatcherDelegatingAuthorizationManager` | what | Holds our five rules in order; delegates to the first whose matcher matches. |
| `AuthorityAuthorizationManager` | what | Implements `hasRole` and `hasAuthority`. |
| `AuthenticatedAuthorizationManager` | what | Implements `authenticated()`: present, authenticated and not anonymous. |

### How ExceptionTranslationFilter chooses between 401 and 403

```mermaid
flowchart TB
    EX["AccessDeniedException<br/>from AuthorizationFilter"] --> Q{"Is the caller anonymous<br/>(or remember-me)?"}
    Q -- "yes" --> SAVE["save the request in the RequestCache"]
    SAVE --> EP["AuthenticationEntryPoint<br/>Basic: 401 + WWW-Authenticate<br/>browser: 302 /login"]
    Q -- "no" --> ADH["AccessDeniedHandler<br/>403 Forbidden"]
    AEX["AuthenticationException"] --> EP
```

*Figure 9.4 - The decision that separates the two status codes.*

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

The entry point is a `DelegatingAuthenticationEntryPoint`: requests that look like a browser (`Accept: text/html`) get form login's redirect, everything else gets HTTP Basic's 401. That is row 12.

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

*Figure 9.5 - First match wins. The /api/user/** and anyRequest() rules are never consulted for this URL.*

### Where the authorities come from

`UserDetailsServiceAutoConfiguration` builds Alice with `User.withUsername("alice").password("{noop}alice-password").roles("USER")`. On login, `DaoAuthenticationProvider` creates a `UsernamePasswordAuthenticationToken` with these authorities plus a `FactorGrantedAuthority` named `FACTOR_PASSWORD`. The stored user does not hold the factor; it belongs to the login.

### Why a failed login never reaches the rules

`BasicAuthenticationFilter` handles its own failures: it clears the context, calls `AuthenticationEntryPoint.commence(...)` and returns without calling `chain.doFilter`. If bad credentials fell back to anonymous, a client with an expired password would silently get anonymous content and never notice.

### Why /error must be open

When a filter or controller sends an error, Tomcat forwards to `/error`, and the security chain runs again for that error dispatch. HTTP Basic keeps Alice's login in a request attribute, so the error dispatch still knows her. Failures that happen *before* a login is stored (such as a CSRF rejection of a `POST`) leave the error dispatch anonymous; if `/error` were protected, the client would see a 401 instead of the real status.

> **Checkpoint #6**
>
> **Question.** Both a stranger and Alice cause the same `AccessDeniedException` on the admin report. Which component turns one into 401 and the other into 403, and what does it look at?
>
> **Answer.** `ExceptionTranslationFilter`. It asks `AuthenticationTrustResolver` whether the current `Authentication` is anonymous. Anonymous: the entry point (401 or redirect). Otherwise: the access denied handler (403).

## Part 4 · Run and Test

Run the application through Swagger UI and Docker, see why there is no database yet, and read every test.

## 10. Swagger/OpenAPI Guide

### How to open Swagger UI

1. Start the application: `./mvnw spring-boot:run`.
2. Open <http://localhost:8080/swagger-ui.html>.
3. Swagger UI falls under `anyRequest().authenticated()`, so the browser is redirected to `/login` (row 12 of the matrix). Sign in as `alice` / `alice-password`.

> *Screenshot placeholder: the login page in front of Swagger UI*

### How to authenticate

This tutorial uses HTTP Basic. Click **Authorize**, enter `alice` / `alice-password` in the *basicAuth* dialog and confirm. Swagger UI now sends `Authorization: Basic ...` with each call.

> *Screenshot placeholder: the Authorize dialog with basicAuth*

> **Session versus header**
>
> After the form login the browser also holds a session cookie, so Swagger UI calls stay authenticated even after **Logout** in the Authorize dialog. To test anonymous calls, use curl or Postman, or a private browser window.

### How to test every endpoint

1. Expand `GET /api/public/whoami`, click **Try it out**, **Execute**: 200 with Alice's authorities.
2. `GET /api/hello`: 200.
3. `GET /api/user/profile`: 200.
4. `GET /api/admin/report`: 403 with Spring Boot's JSON error body. Same user, same login, different answer.

> *Screenshot placeholder: GET /api/admin/report in Swagger UI with response 403*

### Endpoint reference

| Endpoint | Who may call it | Success example | Rejections |
| --- | --- | --- | --- |
| `GET /api/public/whoami` | Everybody | 200 `{"name":"alice","authenticated":true,"authorities":["FACTOR_PASSWORD","ROLE_USER"],"type":"UsernamePasswordAuthenticationToken"}` | 401 for wrong credentials |
| `GET /api/hello` | Any real login | 200 `{"message":"Hello, you are authenticated!"}` | 401 |
| `GET /api/user/profile` | Role USER | 200 `{"message":"Your profile: you have the role USER."}` | 401; 403 without ROLE_USER |
| `GET /api/admin/report` | Role ADMIN | 200 `{"message":"Admin report: 42 new orders today."}` (from 01.03 on, for Bob) | 401; 403 `{"status":403,"error":"Forbidden"}` for Alice |

## 11. Database and H2 Guide

**This tutorial stores no data.** Alice lives in memory, built from `spring.security.user.*` at startup. There are no tables, no Flyway migrations and no H2 console yet. Persistence arrives in tutorial 02.07, which moves users into the H2 file database `jdbc:h2:file:./database/securitydb`.

One preview is useful, because the separation you learned here is also a separation in the data model. Spring Security's standard schema stores the two questions in two tables:

```mermaid
erDiagram
    USERS ||--o{ AUTHORITIES : has
    USERS {
        varchar username PK "who: authentication"
        varchar password "who: authentication"
        boolean enabled "who: authentication"
    }
    AUTHORITIES {
        varchar username FK
        varchar authority "what: e.g. ROLE_USER"
    }
```

*Figure 11.1 - Preview (02.07): the user row answers "who", the authority rows answer "what".*

When the H2 console arrives, opening it is itself an access decision: it gives full read and write access to the database, so it belongs behind `hasRole("ADMIN")`, never `permitAll()`.

## 12. Docker Guide

The jar is built on your machine first; the image builds nothing. It holds only a JRE and that jar, and runs it as a non-root user. No JDK, no Maven, no source code.

### Dockerfile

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
| `SPRING_SECURITY_USER_PASSWORD` | `spring.security.user.password` | Overrides the password. Set in compose, so it can change without rebuilding. |
| `SPRING_SECURITY_USER_ROLES` | `spring.security.user.roles` | Try `USER,ADMIN`: Alice gets 200 on the report without a code change. Authorization data changed, authentication did not. |

### Run

```bash
./mvnw package               # Windows: mvnw.cmd package
docker compose up --build
```

### Verify the container

```bash
curl -i -u alice:alice-password http://localhost:8080/api/admin/report     # 403, as in Chapter 3
curl -i -u alice:alice-password http://localhost:8080/api/user/profile     # 200
docker compose down
```

To see authorization data change from the outside, add `SPRING_SECURITY_USER_ROLES: USER,ADMIN` under `environment`, run `docker compose up` and call the report again: 200.

> **Rebuild the jar first**
>
> `docker compose up --build` copies whatever jar is in `target/`. After a code change, run `./mvnw package` again, or the image runs the old code. Without a jar the build stops at the `COPY` step.

> **Production note**
>
> Environment variables beat a password baked into the image, but anyone who can inspect the container can read them. Module 30 uses Docker secrets and Vault.

## 13. Testing Guide

20 tests in four classes cover every row of the behaviour matrix. Run them with the Maven wrapper:

```bash
./mvnw test                  # Windows: mvnw.cmd test

Tests run: 3,  Failures: 0 -- in AuthenticationVsAuthorizationApplicationTests
Tests run: 11, Failures: 0 -- in AccessMatrixTests
Tests run: 3,  Failures: 0 -- in RealServerStatusCodeTests
Tests run: 3,  Failures: 0 -- in SecurityEventsTests
```

All requests build the HTTP Basic header by hand; `spring-security-test` arrives in 01.14.

```java
public static String basic(String username, String password) {
    String credentials = username + ":" + password;
    return "Basic " + Base64.getEncoder()
            .encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
}
```

### Unit tests

There is no business logic to unit test: every decision is taken by Spring Security's filters, which exist only in a running application context. All tests are integration tests. Isolated unit tests appear once services contain logic.

### Integration tests: the stored user

**What are we verifying?** Which user exists and which authorities it holds. **Why does it matter?** Every row of the matrix depends on Alice having exactly `ROLE_USER`.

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

| Test | Verifies |
| --- | --- |
| `userComesFromApplicationProperties` | The user is `alice`; no password was generated. |
| `aliceIsStoredWithRoleUserOnly` | Stored authorities are exactly `ROLE_USER`: no factor, that belongs to a login. |
| `theGeneratedDefaultUserNoLongerExists` | Loading `user` throws `UsernameNotFoundException`. |

### Security tests: AccessMatrixTests

**What are we verifying?** Status and headers for every caller on every endpoint, through the real filters with MockMvc. **Why does it matter?** A misordered or missing rule shows up as one failing cell.

```java
@Test
void anonymousCallerOnAdminEndpointGets401Not403() throws Exception {
    mockMvc.perform(get("/api/admin/report"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("Basic")));
}
```

| Matrix row | Test | Expected |
| --- | --- | --- |
| 1 | `anonymousCallerMayCallPublicEndpointAndIsAnonymousUser` | 200, `anonymousUser` |
| 2 | `aliceOnPublicEndpointIsAuthenticatedWithRoleUser` | 200, `ROLE_USER` + `FACTOR_PASSWORD` |
| 3 | `wrongPasswordFailsEvenOnPublicEndpointBecauseAuthenticationRunsFirst` | 401 |
| 4 | `anonymousCallerOnAuthenticatedEndpointGets401` | 401 + `WWW-Authenticate` |
| 5 | `aliceOnAuthenticatedEndpointGets200` | 200 |
| 6 | `unknownUserGets401LikeAWrongPassword` | 401 |
| 7 | `anonymousCallerOnUserEndpointGets401` | 401 |
| 8 | `aliceWithRoleUserOnUserEndpointGets200` | 200 |
| 9 | `anonymousCallerOnAdminEndpointGets401Not403` | 401 + `WWW-Authenticate` |
| 10 | `aliceWithoutRoleAdminOnAdminEndpointGets403` | 403, no `WWW-Authenticate` |
| 11 | `wrongPasswordOnAdminEndpointGets401BecauseAuthenticationFailsFirst` | 401 |

### Security tests: SecurityEventsTests

**What are we verifying?** The *order* of the two questions, through the events and the log. **Why does it matter?** It proves that a failed login never reaches the rules, and that Alice is recognised before she is refused.

```java
assertThat(events.stream()
        .filter(e -> e instanceof AuthenticationSuccessEvent || e instanceof AuthorizationDeniedEvent)
        .map(e -> e.getClass().getSimpleName()))
        .containsExactly("AuthenticationSuccessEvent", "AuthorizationDeniedEvent");
```

| Matrix row | Test | Verifies |
| --- | --- | --- |
| 10 | `aliceOnAdminEndpointIsFirstAuthenticatedThenDenied` | Success event, then denied event. |
| 11 | `wrongPasswordStopsAtAuthenticationAndNeverReachesAuthorization` | One bad-credentials event, no access event. |
| 9 | `anonymousCallerIsDeniedByAuthorizationWithoutAnyAuthenticationAttempt` | No success event; one denied event for `anonymousUser`. |

### Security tests: RealServerStatusCodeTests

**What are we verifying?** The status the client really receives from a real Tomcat on a random port. **Why does it matter?** MockMvc does not perform the forward to `/error`; a real server does. These tests prove that the `/error` rule keeps the 403 honest.

| Matrix row | Test | Expected |
| --- | --- | --- |
| 9 | `anonymousCallerOnAdminEndpointGets401` | 401 |
| 10 | `aliceOnAdminEndpointGets403WithJsonErrorBody` | 403, body contains `"status":403` |
| 8 | `aliceOnUserEndpointGets200` | 200 |

Row 12 (browser redirect) is a manual test: see below.

### Manual tests with curl

Every row of Chapter 6 is a curl command. For row 12:

```bash
curl -i -H "Accept: text/html" http://localhost:8080/api/admin/report
HTTP/1.1 302
Location: /login
```

### Manual tests with Swagger

Follow Chapter 10: log in as Alice and execute the four endpoints. Expect 200, 200, 200, 403.

### Manual tests with Postman

Import `postman/collection.json` and `postman/environment.json` and select *Tutorial 01.02 - Local*. Run the collection with the Collection Runner; each request has test scripts.

| # | Request | Expected | Matrix row |
| --- | --- | --- | --- |
| 1 | `GET /api/public/whoami` anonymous | 200, `anonymousUser` | 1 |
| 2 | `GET /api/public/whoami` as alice | 200, `ROLE_USER` | 2 |
| 3 | `GET /api/public/whoami` wrong password | 401 | 3 |
| 4 | `GET /api/hello` anonymous | 401 + `WWW-Authenticate` | 4 |
| 5 | `GET /api/hello` as alice | 200 | 5 |
| 6 | `GET /api/user/profile` as alice | 200 | 8 |
| 7 | `GET /api/admin/report` anonymous | 401 | 9 |
| 8 | `GET /api/admin/report` as alice | 403, no `WWW-Authenticate` | 10 |
| 9 | `GET /api/admin/report` wrong password | 401 | 11 |

> **Postman and cookies**
>
> Postman keeps the `JSESSIONID` cookie, but an HTTP Basic login is not stored in the session, so every request is judged by its own header. Only a form login is remembered by the session; clear cookies before testing anonymous calls after one.

## Part 5 · Produce

What goes wrong in real projects, what changes in production, and how to talk about it in an interview.

## 14. Common Mistakes

### 1 · Treating "logged in" as "allowed"

> **❌ Wrong approach**
>
> ```java
.requestMatchers("/api/admin/**").authenticated()
```

**Why it happens.** The default security of 01.01 "works", so nobody adds the second question. **Risk.** Every customer can call admin functions: broken access control, OWASP A01. This is the story of Chapter 1.

> **✅ Correct approach**
>
> ```java
.requestMatchers("/api/admin/**").hasRole("ADMIN")
```

**Verification.** A test with a logged-in user *without* the role expects 403 (`aliceWithoutRoleAdminOnAdminEndpointGets403`).

### 2 · Wrong rule order

> **❌ Wrong approach**
>
> ```java
.requestMatchers("/api/**").authenticated()
.requestMatchers("/api/admin/**").hasRole("ADMIN")   // never reached
```

**Why it happens.** Rules are read like a list of independent statements, but the first match wins. **Risk.** The admin rule is dead code; every logged-in user gets in, and nothing warns you.

> **✅ Correct approach**
>
> Specific matchers first, general ones later, `anyRequest()` last.

**Verification.** The same 403 test fails with the wrong order and passes with the right one (Exercise 2).

### 3 · Swapping 401 and 403

> **❌ Wrong approach**
>
> ```java
// in a hand-written handler
if (user == null) response.setStatus(403);
if (!user.isAdmin()) response.setStatus(401);
```

**Why it happens.** The name "401 Unauthorized" sounds like authorization. **Risk.** Clients draw the wrong conclusion: a 403 tells a client that logging in will not help; a 401 sends a logged-in user back to the login page forever. Monitoring sends alerts to the wrong team.

> **✅ Correct approach**
>
> Let `ExceptionTranslationFilter` decide. If you customise the responses (01.12, 01.13), keep 401 for "who" and 403 for "what".

**Verification.** Rows 9 and 10 of the matrix: same endpoint, 401 for anonymous, 403 for Alice.

### 4 · Checking roles inside controllers

> **❌ Wrong approach**
>
> ```java
@GetMapping("/admin/report")
public ResponseEntity<?> report(Authentication auth) {
    if (!auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN")))
        return ResponseEntity.status(403).build();
    ...
}
```

**Why it happens.** It feels explicit and local. **Risk.** The one method where the check is forgotten is the vulnerability, and nothing lists which endpoints are protected.

> **✅ Correct approach**
>
> Central URL rules in the `SecurityFilterChain`; business rules with method security (module 07). Controllers stay free of security code.

**Verification.** A search for `ROLE_` in the `web` package finds nothing, and the access matrix tests still pass.

### 5 · Doubling the ROLE_ prefix

> **❌ Wrong approach**
>
> ```properties
spring.security.user.roles=ROLE_USER
.requestMatchers("/api/admin/**").hasRole("ROLE_ADMIN")
```

**Why it happens.** The authority is called `ROLE_USER`, so people write it in full everywhere. **Risk.** The application refuses to start: Spring rejects a role that already starts with `ROLE_`, and `hasRole` rejects the prefix too. Annoying in development, and a failed deployment if it reaches production.

> **✅ Correct approach**
>
> `roles=USER` with `hasRole("USER")`, or `hasAuthority("ROLE_USER")` when you want the full string.

**Verification.** The application starts and `whoami` shows `ROLE_USER`, not `ROLE_ROLE_USER`.

### 6 · isAuthenticated() to detect a real login

> **❌ Wrong approach**
>
> ```text
if (authentication.isAuthenticated()) { showAccountMenu(); }
```

**Why it happens.** The method name promises exactly that. **Risk.** The anonymous token returns `true`; anonymous visitors see logged-in features.

> **✅ Correct approach**
>
> ```text
new AuthenticationTrustResolverImpl().isAuthenticated(authentication)
// or: !(authentication instanceof AnonymousAuthenticationToken)
```

**Verification.** Row 1: `whoami` returns `"authenticated":false` for an anonymous caller.

### 7 · Protecting /error

> **❌ Wrong approach**
>
> No `/error` rule, so the error page falls under `anyRequest().authenticated()`.

**Why it happens.** `/error` is invisible: no controller of ours maps it. **Risk.** Real errors (400, 403, 500) arrive as 401 whenever the error dispatch has no login. Debugging becomes guesswork.

> **✅ Correct approach**
>
> `requestMatchers("/error").permitAll()`. Spring Boot's error body contains no stack trace or message by default.

**Verification.** `RealServerStatusCodeTests` sees 403 with a JSON body; Exercise 6 shows the 401 without the rule.

## 15. Production Considerations

### Security risks and best practices

- **Deny by default.** End the rules with `anyRequest().authenticated()`, or `denyAll()` for an API where every path is listed.
- **Least privilege.** Give each user the smallest set of authorities their job needs.
- **Test the refusals.** A complete access matrix test is the only reliable defence against broken access control.
- **403 can leak information.** It confirms that a resource exists. For per-object data (another customer's order) many APIs answer 404 instead (module 14).
- **Privilege escalation.** Any endpoint that changes roles is itself an admin endpoint.
- **Plain-text passwords.** Acceptable here only because this is a tutorial; 01.04 hashes them.

### Performance

URL rules are cheap: a handful of path comparisons per request. The expensive part is authentication, especially with slow password hashes (01.04) and HTTP Basic, which re-checks the password on every request. Keep the rule list short; never call a database inside a rule on every request without caching (module 06).

### Scalability

Rules are evaluated in memory with no shared state, so they scale with the number of instances. HTTP Basic is stateless: any instance can serve any request. The weak point is the user data: a user defined in properties must be identical on every instance, and a role change means a redeploy. Real systems keep users and roles in a database or an identity provider (modules 02, 08, 10).

### Observability, logging and monitoring

- **Log** the user name, the target (`METHOD /path`) and the outcome. **Never log** passwords, the `Authorization` header or tokens.
- Count the two kinds of failure separately. Many login failures from one IP suggest brute force (module 12). Many access refusals for one logged-in user suggest a broken client or someone probing.
- A spike of 401 after a release points to login; a spike of 403 points to a changed rule.
- Spring Security's Micrometer integration records both checks as observations, so they show up in metrics and traces (module 29).

### Containerization and cloud deployment

The image runs as a non-root user and contains only a JRE and the jar (Chapter 12). Behind a load balancer or API gateway, keep TLS in front of HTTP Basic: the header is only Base64, not encryption (01.05). Do not let a gateway rewrite 401 and 403 into one generic error.

### Configuration and secrets

Credentials and roles come from configuration, which makes them easy to override per environment (`SPRING_SECURITY_USER_*`) and easy to leak. Keep secrets out of the image and out of Git; use a secret store in production (module 30).

### Maintenance and upgrades

Spring Security 7 added factor authorities; code that compared authority lists exactly broke on upgrade. Prefer checks such as `hasRole` and `contains` over "exactly these authorities". Keep the access matrix tests: they are what tells you an upgrade changed behaviour.

## 16. Interview Preparation

### Beginner

**1. What is the difference between authentication and authorization?**

**Short answer:** Authentication establishes who the caller is; authorization decides what that caller may do.

**Explanation:** Authentication must come first: you cannot decide permissions for an unknown identity. In Spring Security the authentication filters run early in the chain and `AuthorizationFilter` runs last.

**Real world:** Airport: passport control is authentication, the boarding pass is authorization.

**2. What do 401 and 403 mean?**

**Short answer:** 401: authentication missing or failed. 403: authenticated, but not allowed.

**Explanation:** Despite its name, 401 Unauthorized is about authentication and carries `WWW-Authenticate`. 403 does not, because new credentials would not change the answer.

**Real world:** Support triage: 401 goes to the identity team, 403 to whoever owns roles and rules.

**3. What is a role in Spring Security?**

**Short answer:** An authority whose name starts with `ROLE_`.

**Explanation:** `roles("USER")` stores `ROLE_USER`; `hasRole("USER")` checks it; `hasAuthority` checks the exact string.

**Real world:** Roles describe job functions (support, manager); finer authorities such as `orders:refund` describe actions.

### Intermediate

**4. An anonymous user calls an admin-only endpoint. 401 or 403?**

**Short answer:** 401.

**Explanation:** `AuthorizationFilter` denies; `ExceptionTranslationFilter` sees an anonymous caller and starts authentication instead of calling the access denied handler. Logging in might help, so 403 would be wrong.

**Real world:** An admin whose session expired should see the login page, not "forbidden".

**5. Why does a wrong password fail on a permitAll() endpoint?**

**Short answer:** Authentication runs before authorization, and a failed login ends the request.

**Explanation:** `BasicAuthenticationFilter` calls the entry point and stops the chain. Falling back to anonymous would hide wrong or expired credentials.

**Real world:** A mobile app with a rotated password must learn about it immediately, not keep showing public data.

**6. What is AnonymousAuthenticationToken for?**

**Short answer:** It represents a caller without credentials: `anonymousUser` with `ROLE_ANONYMOUS`.

**Explanation:** It removes `null` checks and lets rules treat everyone uniformly. Its `isAuthenticated()` returns `true`; use `AuthenticationTrustResolver` to tell it apart.

**Real world:** Auditing "anonymousUser was denied GET /api/admin/report" is more useful than a null.

### Senior

**7. Where is the 401 vs 403 decision made, and how do you customise each?**

**Short answer:** In `ExceptionTranslationFilter`; customise with an `AuthenticationEntryPoint` and an `AccessDeniedHandler`.

**Explanation:** `http.exceptionHandling(e -> e.authenticationEntryPoint(...).accessDeniedHandler(...))`. Login failures inside `BasicAuthenticationFilter` use the entry point configured on `httpBasic()`.

**Real world:** APIs return RFC 9457 problem details for both, with different `type` values.

**8. What is FACTOR_PASSWORD?**

**Short answer:** A factor authority that Spring Security 7 adds on a password login.

**Explanation:** It records how and when the identity was proven, so rules can require several factors. It belongs to the login, not to the stored user.

**Real world:** "Changing the payout account needs password and one-time code" becomes one authorization rule.

**9. How do you audit refused requests?**

**Short answer:** Register an `AuthorizationEventPublisher` and listen for `AuthorizationDeniedEvent`.

**Explanation:** `SpringAuthorizationEventPublisher` publishes denials only. Login events come from Boot's `DefaultAuthenticationEventPublisher`. Read the event's authentication during the request: it is a lazy supplier.

**Real world:** Compliance audits ask "who tried to access payroll and was refused?".

### Architect

**10. Why is it valuable that Spring Security keeps the two phases separate?**

**Short answer:** Each can change without the other.

**Explanation:** The only contract between them is the `Authentication` object and its authorities. Switch from Basic to JWT or OAuth2 without touching rules, or change rules without touching login.

**Real world:** An identity provider (Keycloak, Entra ID) owns authentication; the application keeps authorization.

**11. URL rules, method security or domain checks: where does authorization belong?**

**Short answer:** In layers: coarse URL rules at the edge, business rules on service methods, ownership checks close to the data.

**Explanation:** URL rules cannot see "order 42 belongs to Alice". Defence in depth means one layer catches what another misses (modules 05 to 07).

**Real world:** A new endpoint added without a URL rule is still protected by the service method's rule.

**12. 403 or 404 for a resource the caller may not see?**

**Short answer:** It depends on whether the existence of the resource is sensitive.

**Explanation:** For admin features 403 is honest and helps support. For per-object data in multi-tenant systems, 404 avoids revealing which ids exist (module 14).

**Real world:** GitHub answers 404 for private repositories you cannot see.

## Part 6 · Practice

Change the project, break it, fix it, extend it. Then look back and ahead.

## 17. Hands-On Exercises

Each exercise starts from the finished project. Run `./mvnw test` before and after.

#### Exercise 1 · Make Alice a manager (Modify)

**Goal.** Change authorization data without touching authentication.

**Hints.** One property. Which matrix rows depend on roles?

**Expected result.** Alice gets 200 on the report. Every test that expects her to be refused there, or stored with `ROLE_USER` only, fails: four tests.

#### Exercise 2 · Break the rule order (Break)

**Goal.** See a dead rule.

**Hints.** Add `.requestMatchers("/api/**").authenticated()` right after the `/api/public/**` rule. Predict Alice's status on the report before running anything.

**Expected result.** Alice gets 200 on the report; `aliceWithoutRoleAdminOnAdminEndpointGets403` fails.

#### Exercise 3 · hasRole versus hasAuthority (Modify)

**Goal.** Understand the prefix.

**Hints.** Replace `hasRole("USER")` with `hasAuthority("ROLE_USER")`, then with `hasAuthority("USER")`.

**Expected result.** The first behaves identically; the second refuses Alice with 403.

#### Exercise 4 · Require the password factor (Extend)

**Goal.** Use a factor authority in a rule.

**Hints.** `.requestMatchers("/api/user/**").hasAllAuthorities("ROLE_USER", "FACTOR_PASSWORD")`.

**Expected result.** Alice still gets 200, because she logged in with a password. Think about what a login with a one-time token (module 24) would lack.

#### Exercise 5 · Log granted decisions (Extend)

**Goal.** See why "allowed" is not published by default.

**Hints.** Listen for `AuthorizationGrantedEvent` in `SecurityEventLogger`. Nothing appears. Look at `SpringAuthorizationEventPublisher.setShouldPublishResult(...)`.

**Expected result.** A granted line for every allowed request, including Swagger's many calls. You will understand why it is off by default.

#### Exercise 6 · Remove /error from the rules (Break)

**Goal.** See an error status disappear behind a 401.

**Hints.** Delete the `/error` rule. Call the admin report as Alice, then send `curl -i -u alice:alice-password -X POST http://localhost:8080/api/hello`.

**Expected result.** The report stays 403; the `POST` becomes 401 instead of 403.

#### Exercise 7 · Fix a broken configuration (Fix)

**Goal.** Find three mistakes.

```text
.authorizeHttpRequests(auth -> auth
    .requestMatchers("/api/**").authenticated()
    .requestMatchers("/api/admin/**").hasRole("ROLE_ADMIN")
    .requestMatchers("/api/public/**").permitAll()
    .anyRequest().authenticated())
```

**Hints.** Rule order, prefix, and what happens to the public page.

**Expected result.** After the fix, all 20 tests pass.

### Solutions

1. `spring.security.user.roles=USER,ADMIN`. Row 10 changes from 403 to 200. The failing tests are `aliceWithoutRoleAdminOnAdminEndpointGets403`, `aliceOnAdminEndpointGets403WithJsonErrorBody`, `aliceOnAdminEndpointIsFirstAuthenticatedThenDenied` and `aliceIsStoredWithRoleUserOnly`. No authentication test fails.
2. The first matching rule for `/api/admin/report` is now `/api/**`, which accepts any login. The admin rule is never reached.
3. `hasAuthority` does not add a prefix; Alice holds `ROLE_USER`, not `USER`.
4. Alice holds both authorities. A login without a password would lack `FACTOR_PASSWORD` and get 403, which is exactly how "require a second factor" works.
5. `new SpringAuthorizationEventPublisher(publisher)` plus `setShouldPublishResult(result -> true)`. Off by default because nearly every request is granted, which floods the log.
6. `CsrfFilter` rejects the `POST` before `BasicAuthenticationFilter` runs, so no login is stored yet. The error dispatch to `/error` is anonymous, hits `anyRequest().authenticated()`, and the 403 becomes a 401. For the report, Alice was already authenticated, and HTTP Basic keeps that for the error dispatch.
7. Move `/api/public/**` and `/api/admin/**` above `/api/**` (or remove `/api/**`), use `hasRole("ADMIN")`, and add `/error` and `/api/user/**` as in step 4. With the original order the public page needs a login and the admin rule is dead.

## 18. Summary

### What was learned

In Chapter 1, Alice read the sales report because the application only asked "who are you?". Now it asks both questions, in order. Authentication filters prove the caller's identity and leave an `Authentication` behind: Alice with `ROLE_USER` and `FACTOR_PASSWORD`, or `anonymousUser`. The `AuthorizationFilter` compares that identity with ordered rules. `ExceptionTranslationFilter` turns a refusal into 401 for an anonymous caller and 403 for a known one, and a failed login ends in 401 before any rule is read. Events made both questions visible, and tests pin down every cell of the matrix. Alice can still do her job; the report is closed to her.

### Key takeaways

- 401 is a "who" problem, 403 is a "what" problem.
- An anonymous caller refused by a rule gets 401, because logging in might help.
- Wrong credentials fail everywhere, even on `permitAll()` pages.
- Roles are authorities with the `ROLE_` prefix; Spring Security 7 adds factor authorities on login.
- Rules are ordered and the first match wins. Deny by default.
- Permit `/error` so status codes stay honest.
- Test the refusals, not only the happy path.

### Important classes

`Authentication`, `AnonymousAuthenticationToken`, `UsernamePasswordAuthenticationToken`, `GrantedAuthority`, `FactorGrantedAuthority`, `SecurityFilterChain`, `HttpSecurity`, `AuthorizationFilter`, `AuthorizationManager`, `ExceptionTranslationFilter`, `AuthenticationEntryPoint`, `AccessDeniedHandler`, `AuthenticationTrustResolver`, `SpringAuthorizationEventPublisher`.

### Important annotations

`@Configuration`, `@Bean`, `@Component`, `@EventListener`, `@RestController`, `@GetMapping`, `@SpringBootTest`, `@AutoConfigureMockMvc`, `@RecordApplicationEvents`, `@LocalServerPort`.

### Important design patterns

- **Separation of concerns.** The two questions communicate only through the `Authentication` object.
- **Chain of Responsibility.** The filters, and the ordered list of rules.
- **Strategy.** `AuthorizationManager`, `AuthenticationEntryPoint` and `AccessDeniedHandler` are exchangeable.
- **Null Object.** `AnonymousAuthenticationToken` instead of `null`.
- **Observer.** Security events and `@EventListener`.

## 19. Further Reading

### Spring Security and Spring Boot documentation

- Authentication architecture: [docs.spring.io/spring-security/reference/servlet/authentication/architecture.html](https://docs.spring.io/spring-security/reference/servlet/authentication/architecture.html)
- Authorization architecture: [docs.spring.io/spring-security/reference/servlet/authorization/architecture.html](https://docs.spring.io/spring-security/reference/servlet/authorization/architecture.html)
- Authorize HttpServletRequests: [docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html](https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html)
- Handling security exceptions: [docs.spring.io/spring-security/reference/servlet/architecture.html#servlet-exceptiontranslationfilter](https://docs.spring.io/spring-security/reference/servlet/architecture.html#servlet-exceptiontranslationfilter)
- Anonymous authentication: [docs.spring.io/spring-security/reference/servlet/authentication/anonymous.html](https://docs.spring.io/spring-security/reference/servlet/authentication/anonymous.html)
- Authorization events: [docs.spring.io/spring-security/reference/servlet/authorization/events.html](https://docs.spring.io/spring-security/reference/servlet/authorization/events.html)
- Authentication events: [docs.spring.io/spring-security/reference/servlet/authentication/events.html](https://docs.spring.io/spring-security/reference/servlet/authentication/events.html)
- Multi-factor authentication: [docs.spring.io/spring-security/reference/servlet/authentication/mfa.html](https://docs.spring.io/spring-security/reference/servlet/authentication/mfa.html)
- Spring Boot security properties: [docs.spring.io/spring-boot/reference/web/spring-security.html](https://docs.spring.io/spring-boot/reference/web/spring-security.html)

### OWASP

- Top 10, A01 Broken Access Control: [owasp.org/Top10/A01_2021-Broken_Access_Control](https://owasp.org/Top10/A01_2021-Broken_Access_Control/)
- Authorization Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html)
- Authentication Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html)
- ASVS, V8 Authorization: [owasp.org/www-project-application-security-verification-standard](https://owasp.org/www-project-application-security-verification-standard/)

### RFCs

- RFC 9110 HTTP Semantics, 401 and 403: [rfc-editor.org/rfc/rfc9110#name-401-unauthorized](https://www.rfc-editor.org/rfc/rfc9110#name-401-unauthorized)
- RFC 7617 The 'Basic' HTTP Authentication Scheme: [rfc-editor.org/rfc/rfc7617](https://www.rfc-editor.org/rfc/rfc7617)

### In this series

01.01 Default Security · 01.03 InMemoryUserDetailsManager · 01.06 SecurityFilterChain · 01.09 SecurityContext · 01.11 Roles · 01.12 AuthenticationEntryPoint · 01.13 AccessDeniedHandler · 05 Role Based Authorization · 07 Method Level Security · 13 Multi-Factor Authentication · 29 Security Auditing

## 20. Next Tutorial

### 01.03 InMemoryUserDetailsManager

**The open problem.** The sales report is now safe, but nobody can read it. Bob, the manager from Chapter 1, does not exist: `spring.security.user.*` describes exactly one user.

**What 01.03 does.** It defines users in code with an `InMemoryUserDetailsManager` bean: Alice the support agent and Bob the manager, each with their own roles. Spring Boot's single-user configuration backs off completely, and the empty cell of our matrix fills with a 200 for Bob.

**How it builds on this tutorial.** The access rules stay exactly as they are. Only the authentication data changes, which is the separation you just learned, now used in practice. You will also meet `UserDetails` and the `User` builder, which every later user store (database, LDAP) produces.

```mermaid
flowchart TB
    A["01.01 Default Security"] --> B["01.02 Authentication vs Authorization"] --> C["01.03 InMemoryUserDetailsManager"] --> D["01.04 PasswordEncoder"] --> E["01.05 HTTP Basic"] --> F["01.06 SecurityFilterChain"]
    style B fill:#5fa035,color:#fff
```

*Figure 20.1 - The road ahead in module 01.*

> **Teaser**
>
> Bob joins the team on Monday. How do you give him a login and the manager role without touching a single access rule, and without two people sharing one password in a properties file?

## Appendix A: Annotation Reference

Every annotation used in this project. Security itself is configured with a `@Bean`; method security annotations such as `@PreAuthorize` arrive in module 07.

#### @SpringBootApplication

- **Purpose:** Component scanning plus auto-configuration.
- **Lifecycle:** Processed at startup; auto-configuration runs after our beans, so the default chain backs off when `SecurityConfig` defines one.
- **Example:** `AuthenticationVsAuthorizationApplication`
- **Common mistake:** Placing it in a sub-package, so `config` is not scanned and the default chain stays active.
- **Related:** `@EnableAutoConfiguration`, `@ComponentScan`

#### @Configuration

- **Purpose:** Declares a class that contributes beans.
- **Lifecycle:** Parsed at startup; `@Bean` methods are proxied to return singletons.
- **Example:** `SecurityConfig`, `SecurityEventsConfig`, `OpenApiConfig`
- **Common mistake:** Adding `@EnableWebSecurity` out of habit: Spring Boot already enables it.
- **Related:** `@Bean`, `@EnableWebSecurity`

#### @Bean

- **Purpose:** Registers the method's return value as a bean.
- **Lifecycle:** Called once at startup (singleton).
- **Example:** `securityFilterChain(HttpSecurity)`, `authorizationEventPublisher(...)`
- **Common mistake:** Two `SecurityFilterChain` beans without `securityMatcher` and `@Order` (module 20).
- **Related:** `@Configuration`, `@Order`

#### @Component

- **Purpose:** Marks a class for component scanning.
- **Lifecycle:** Singleton created at startup.
- **Example:** `SecurityEventLogger`
- **Common mistake:** Forgetting it on a listener class: its `@EventListener` methods are never registered.
- **Related:** `@Service`, `@Repository`

#### @EventListener

- **Purpose:** Registers a method as a listener for the event type of its parameter.
- **Lifecycle:** Called synchronously on the publishing thread.
- **Example:** `onAuthorizationDenied(AuthorizationDeniedEvent<?> event)`
- **Common mistake:** Expecting access events without an `AuthorizationEventPublisher` bean.
- **Related:** `@TransactionalEventListener`, `@Async`

#### @RestController, @RequestMapping, @GetMapping

- **Purpose:** JSON controller, common path prefix, `GET` mappings.
- **Lifecycle:** Registered at startup; invoked only after the security filters allowed the request.
- **Example:** `AccessController`
- **Common mistake:** A new path that no rule anticipated silently falls into `anyRequest()`.
- **Related:** `@PostMapping`, `@PathVariable`

#### @OpenAPIDefinition, @SecurityScheme, @Tag, @Operation, @ApiResponse

- **Purpose:** Swagger metadata, the HTTP Basic scheme, and per-endpoint documentation.
- **Lifecycle:** Read by springdoc when the OpenAPI document is built.
- **Example:** `@ApiResponse(responseCode = "403", description = "Authenticated, but without ROLE_ADMIN")`
- **Common mistake:** Believing they secure anything; documenting 401 and 403 with the same text.
- **Related:** `@SecurityRequirement`, `@Parameter`

#### @SpringBootTest

- **Purpose:** Starts the full context; with `webEnvironment = RANDOM_PORT` also a real server.
- **Lifecycle:** Contexts are cached across test classes with the same configuration.
- **Example:** All four test classes.
- **Common mistake:** Hard-coding port 8080.
- **Related:** `@LocalServerPort`, `@WebMvcTest`

#### @AutoConfigureMockMvc

- **Purpose:** Injects a `MockMvc` wired with the security filters.
- **Lifecycle:** Created with the test context.
- **Example:** `AccessMatrixTests`
- **Common mistake:** Expecting the forward to `/error`; MockMvc does not perform it. In Boot 4 the package is `org.springframework.boot.webmvc.test.autoconfigure`.
- **Related:** `@WebMvcTest`

#### @RecordApplicationEvents

- **Purpose:** Records application events published during each test into an injectable `ApplicationEvents`.
- **Lifecycle:** Cleared before every test method.
- **Example:** `SecurityEventsTests`
- **Common mistake:** Asserting on events published on another thread.
- **Related:** `ApplicationEvents`

#### @ExtendWith(OutputCaptureExtension.class)

- **Purpose:** Captures console and log output as a `CapturedOutput` parameter.
- **Lifecycle:** Per test method.
- **Example:** Checking the `AUTHORIZATION denied` line.
- **Common mistake:** Asserting on output whose log level is switched off.
- **Related:** `CapturedOutput`

#### @LocalServerPort, @Autowired, @Test

- **Purpose:** Inject the random server port; inject beans; mark JUnit 5 tests.
- **Lifecycle:** Resolved when the test instance is prepared.
- **Example:** `RealServerStatusCodeTests`
- **Common mistake:** Importing `org.junit.Test` (JUnit 4).
- **Related:** `@BeforeEach`

## Appendix B: Class Reference

#### Authentication

- **Purpose:** The answer to "who are you?" and the input to "what may you do?".
- **Methods:** `getName()`, `getPrincipal()`, `getAuthorities()`, `isAuthenticated()`, `getCredentials()`
- **Relationships:** Produced by `AuthenticationManager`, stored in the `SecurityContext`, read by `AuthorizationManager`.
- **Usage:** `SecurityContextHolder.getContext().getAuthentication().getName()` in `whoAmI()`.

#### AnonymousAuthenticationToken

- **Purpose:** The identity of a caller without credentials.
- **Methods:** As `Authentication`; `getName()` returns `anonymousUser`.
- **Relationships:** Created by `AnonymousAuthenticationFilter`; recognised by `AuthenticationTrustResolver.isAnonymous()`.
- **Usage:** `authentication instanceof AnonymousAuthenticationToken`

#### UsernamePasswordAuthenticationToken

- **Purpose:** Request and result of a user name and password login.
- **Methods:** `unauthenticated(principal, credentials)`, `authenticated(principal, credentials, authorities)`
- **Relationships:** Built by `BasicAuthenticationConverter`, returned by `DaoAuthenticationProvider`.
- **Usage:** The `type` Alice sees in `whoami`.

#### GrantedAuthority, SimpleGrantedAuthority, FactorGrantedAuthority

- **Purpose:** A permission string; the factor variant also records when the factor was proven.
- **Methods:** `getAuthority()`; `FactorGrantedAuthority.getIssuedAt()`
- **Relationships:** Held by `UserDetails` and `Authentication`; compared by `AuthorityAuthorizationManager`.
- **Usage:** `new SimpleGrantedAuthority("ROLE_USER")`

#### SecurityFilterChain, HttpSecurity

- **Purpose:** The ordered list of security filters, and its builder.
- **Methods:** `authorizeHttpRequests(...)`, `httpBasic(...)`, `formLogin(...)`, `exceptionHandling(...)`, `build()`
- **Relationships:** Our bean replaces Spring Boot's default; used by `FilterChainProxy`.
- **Usage:** `SecurityConfig`; in depth in 01.06.

#### AuthorizationFilter

- **Purpose:** Answers "what may you do?" for every request.
- **Methods:** `doFilter(...)`, `setAuthorizationEventPublisher(...)`
- **Relationships:** Uses an `AuthorizationManager<HttpServletRequest>`; throws `AuthorizationDeniedException`.
- **Usage:** Configured by `authorizeHttpRequests(...)`.

#### AuthorizationManager and its implementations

- **Purpose:** Decides access.
- **Methods:** `authorize(Supplier<Authentication>, T)` returning an `AuthorizationResult`
- **Relationships:** `RequestMatcherDelegatingAuthorizationManager` (ordered rules), `AuthorityAuthorizationManager` (`hasRole`), `AuthenticatedAuthorizationManager` (`authenticated()`).
- **Usage:** `AuthorityAuthorizationManager.hasRole("ADMIN")`; custom managers in module 05.

#### ExceptionTranslationFilter

- **Purpose:** Turns security exceptions into HTTP responses.
- **Methods:** `doFilter(...)`, `sendStartAuthentication(...)`
- **Relationships:** Uses `AuthenticationTrustResolver`, `AuthenticationEntryPoint`, `AccessDeniedHandler`, `RequestCache`.
- **Usage:** Configured through `http.exceptionHandling(...)`.

#### AuthenticationEntryPoint, AccessDeniedHandler

- **Purpose:** Produce the "please log in" response and the "forbidden" response.
- **Methods:** `commence(request, response, AuthenticationException)`; `handle(request, response, AccessDeniedException)`
- **Relationships:** `BasicAuthenticationEntryPoint` (401 + `WWW-Authenticate`), `LoginUrlAuthenticationEntryPoint` (302), `AccessDeniedHandlerImpl` (403).
- **Usage:** Custom implementations in 01.12 and 01.13.

#### AuthenticationTrustResolver

- **Purpose:** Classifies an `Authentication`.
- **Methods:** `isAnonymous(...)`, `isRememberMe(...)`, `isFullyAuthenticated(...)`, `isAuthenticated(...)`
- **Relationships:** Used by `ExceptionTranslationFilter` and `AuthenticatedAuthorizationManager`.
- **Usage:** `new AuthenticationTrustResolverImpl().isAnonymous(authentication)`

#### SpringAuthorizationEventPublisher, AuthorizationDeniedEvent

- **Purpose:** Publish and represent access refusals.
- **Methods:** `publishAuthorizationEvent(...)`, `setShouldPublishResult(...)`; `getAuthentication()` (a `Supplier`), `getSource()`, `getAuthorizationResult()`
- **Relationships:** Called by `AuthorizationFilter`; forwards to `ApplicationEventPublisher`.
- **Usage:** `SecurityEventsConfig` and `SecurityEventLogger`.

#### AuthenticationSuccessEvent, AbstractAuthenticationFailureEvent

- **Purpose:** Login outcomes.
- **Methods:** `getAuthentication()`; failure events also `getException()`
- **Relationships:** Published by `ProviderManager` through `DefaultAuthenticationEventPublisher`, which Spring Boot registers.
- **Usage:** `@EventListener void on(AuthenticationSuccessEvent e)`; brute-force protection in module 12.
