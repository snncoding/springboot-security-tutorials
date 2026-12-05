# 01.06 - SecurityFilterChain

**Spring Security From Beginner To Architect** · Module 01 Basic Authentication · Step 6 of 15

One application, two kinds of clients. How FilterChainProxy picks one of several security filter chains, how securityMatcher and @Order decide which chain serves a request, and why a stateless API and a web site with a login page can live side by side.

| Material | Where |
|---|---|
| Full guide (PDF, English) | [pdf/tutorial-01-06-guide.pdf](pdf/tutorial-01-06-guide.pdf) |
| Full guide (PDF, Turkish) | [pdf/tutorial-01-06-guide-tr.pdf](pdf/tutorial-01-06-guide-tr.pdf) |
| Postman | [postman/collection.json](postman/collection.json), [postman/environment.json](postman/environment.json) |
| Extra docs | [docs/](docs/) |

Quick start (users `alice` / `alice-password`, `bob` / `bob-password`, `carol` / `carol-password` (disabled), `erin` / `bücher:2026`, `partner` / `partner-password` (PARTNER); API with HTTP Basic under `/api/**`, login page at `/login` for everything else):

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

### Two clients, one application

The bookshop's API is stateless now. The partner's script sends its Basic header every night, gets a clear 401 when something is wrong, and never receives a cookie. Then the front-end team comes back with a new request: customers should see their own account page in the browser. "We want a real login form, with our own page, and a session, like every web shop. We do not want the grey browser dialog."

The first idea is to switch form login back on. But that is exactly what 01.05 removed. With form login and HTTP Basic in one configuration, Spring Security chooses per request how to answer a missing login, and the partner's script might get a redirect to an HTML page again. And a session for people means the API is no longer stateless.

The operations team adds one more wish: Swagger UI should no longer open the browser's Basic dialog. Testers should log in through the same login page as customers.

The bookshop now needs two different security setups in one application: **stateless HTTP Basic for programs** under `/api/**`, and **form login with a session for people** everywhere else.

### Why the problem exists

Since tutorial 01.01 every project has declared exactly one `SecurityFilterChain` bean. That one chain receives every request, so every request gets the same login mechanisms, the same session policy and the same answer to a missing login. Whatever we choose is right for one kind of client and wrong for the other.

Spring Security was built for this case. The servlet filter it registers, `FilterChainProxy`, does not hold one chain but a **list** of them. For each request it asks the chains in order: "is this request yours?" The first chain that says yes handles the request alone. Each chain has its own filters, its own rules, its own login mechanism and its own session policy.

> **An everyday analogy**
>
> A large office building has two entrances. Delivery drivers use the loading dock, show their delivery papers at every visit and never get a visitor badge. Visitors use the main entrance, sign in once at the reception desk and wear a badge for the rest of the day. Each entrance has its own guard and its own rules. The sign at the gate decides which entrance you go to; once you are inside one, the other guard never sees you.

### What happens if we ignore it

- **Mixed answers.** One chain with both form login and HTTP Basic answers a missing login with a redirect or with a 401, depending on the client's headers (01.05, Chapter 14).
- **Sessions everywhere or nowhere.** A stateless chain breaks the login page; a stateful chain gives API clients sessions they never use.
- **Rules that grow into one long list.** Every path of every kind of client ends up in the same `authorizeHttpRequests` block, and a rule for the web pages can accidentally open an API path.
- **Startup failures that look mysterious.** Two chains without clear matchers or in the wrong order stop the application at startup, with an exception that names both chains.

### Real-world examples

- **Web shop with a mobile app.** The shop's pages use form login and sessions; the app's API uses tokens. One application, two chains.
- **Admin console next to a public API.** `/admin/**` needs a login page and multi-factor login; `/api/**` uses API keys.
- **Spring Boot Actuator.** Management endpoints often get a chain of their own with HTTP Basic for the monitoring system, separate from the application's login.
- **Migration.** A team moves partners from Basic to tokens path by path: `/api/v1/**` keeps Basic, `/api/v2/**` gets a token chain (01.05, Chapter 15).

### Common use cases

- Separating machine clients (stateless) from people (sessions).
- Giving a path its own login mechanism, its own entry point or its own CSRF setting.
- Keeping each chain's rules short and focused on one kind of client.
- Running two login mechanisms during a migration without mixing them.

### When NOT to use what we build here

> **One chain is still the normal case**
>
> If all clients of an application are of the same kind, for example only a browser front-end or only API clients, one chain with good rules is simpler and easier to review. Add a second chain only when two groups of paths need different *mechanisms*: a different login, a different session policy, a different CSRF or entry-point setup. Different *permissions* alone are a job for `authorizeHttpRequests`, not for a new chain.

Every extra chain is also extra configuration to keep consistent. A rule you add to one chain does not exist in the other, and a path that matches no chain at all is not protected (Chapter 14).

> **Teaser**
>
> alice logs in through the login page and opens her account page. With the same browser, and the same session cookie, she calls `/api/hello` and gets 401. The server knows who she is. Why does it say it does not?

## 2. What We Are Building

### Learning objectives

After this tutorial you will be able to:

1. Explain what `FilterChainProxy` does with a list of `SecurityFilterChain` beans, and why only one chain handles a request.
2. Limit a chain to some paths with `securityMatcher(...)`, and explain the difference between `securityMatcher` and `requestMatchers`.
3. Order chains with `@Order`, and explain why the chain that matches any request must come last.
4. Read and explain the `UnreachableFilterChainException` at startup.
5. Combine a stateless HTTP Basic chain and a stateful form-login chain in one application, and predict which one answers a given request.
6. List the filters of a chain, at runtime and in the log, and explain why the two chains have different filters.
7. Name the classes behind it: `FilterChainProxy`, `DefaultSecurityFilterChain`, `HttpSecurity`, `WebSecurity`, `RequestMatcher`.

### Actors

| User | Password | Roles | Purpose |
| --- | --- | --- | --- |
| `alice` | `alice-password` | USER | a customer: uses the web pages and the API |
| `bob` | `bob-password` | USER, ADMIN | the administrator; may look inside `FilterChainProxy` |
| `carol` | `carol-password` | USER, disabled | a switched-off account, as before |
| `erin` | `bücher:2026` | USER | colon and umlaut in the password, as in 01.05 |
| `partner` | `partner-password` | PARTNER | **new:** the technical account of the partner's nightly script |

| Other caller | Credentials | In the story |
| --- | --- | --- |
| Anonymous visitor | none | Somebody who opens the shop's home page. |
| Browser with a session | cookie `JSESSIONID` after a form login | alice in her browser. |
| Script | `Authorization: Basic ...` | The partner's nightly report. |

All passwords are stored as BCrypt hashes, as in 01.04. The same five users can log in through both chains: the chains differ in *how* the credentials arrive, not in *who* may log in.

### Endpoints

| Method | Path | Chain | Who may call it | Returns |
| --- | --- | --- | --- | --- |
| GET | `/` | web | Everybody | The shop's home page (text) |
| GET | `/account` | web | Anybody logged in through the login page | "Your account, alice." |
| GET, POST | `/login`, `/logout` | web | Everybody | The generated login and logout pages |
| GET | `/swagger-ui.html` | web | Anybody logged in | Swagger UI |
| GET | `/api/public/whoami` | API | Everybody | Who the API thinks you are |
| GET | `/api/hello` | API | Anybody with a Basic login | A greeting |
| GET | `/api/user/profile` | API | Role `USER` | A profile message |
| GET | `/api/partner/report` | API | Role `PARTNER` | **New:** the partner's report |
| GET | `/api/admin/report` | API | Role `ADMIN` | The sales report |
| GET | `/api/admin/users/{username}` | API | Role `ADMIN` | A user's roles, flags and password format |
| GET | `/api/admin/filter-chains` | API | Role `ADMIN` | **New:** the chains and their filters |

### Expected behaviour, in plain words

- Everything under `/api/**` behaves exactly as in 01.05: HTTP Basic, 401 with the challenge, no session, no cookie.
- Every other path belongs to the web chain: a missing login is answered with a redirect to `/login`, and a successful form login is kept in a session.
- Each chain ignores the other chain's login: a Basic header on `/account` does nothing, and a session cookie on `/api/hello` does nothing.
- The partner's account can read the partner report and nothing that needs USER or ADMIN.
- bob can list both chains with their filters, in the order in which `FilterChainProxy` asks them.
- If the chains are declared in the wrong order, the application refuses to start.

### Where this tutorial sits

|  | Tutorial | What it adds |
| --- | --- | --- |
| Previous | 01.05 HTTP Basic | The header, the challenge and realm, script callers, a stateless API. |
| **This** | **01.06 SecurityFilterChain** | **Several chains, securityMatcher, @Order, FilterChainProxy.** |
| Next | 01.07 AuthenticationManager | What the login filters of both chains call: `AuthenticationManager`, `ProviderManager` and the providers behind it. |

### The reader's view

```mermaid
flowchart TB
    R["Request"] --> M{"Path starts<br/>with /api/ ?"}
    M -- "yes" --> API["API chain<br/>HTTP Basic, stateless"]
    M -- "no" --> WEB["Web chain<br/>form login, session"]
    API --> A1["missing login:<br/>401 + challenge"]
    API --> A2["Basic header:<br/>checked on every request"]
    WEB --> W1["missing login:<br/>302 to /login"]
    WEB --> W2["login form:<br/>remembered in the session"]
```

*Figure 2.1 - Reader perspective. The path decides the chain; the chain decides everything else.*

The decision at the top is made once per request, before any login is looked at. That is why the web chain never sees a Basic header and the API chain never sees the session.

### High-level architecture

```mermaid
flowchart TB
    Client["Browser, curl, script, Postman"] --> FCP["FilterChainProxy<br/>asks the chains in order"]
    FCP -->|"1: /api/**"| C1["apiSecurityFilterChain<br/>13 filters"]
    FCP -->|"2: any request"| C2["webSecurityFilterChain<br/>15 filters"]
    C1 --> BAF["BasicAuthenticationFilter"]
    C2 --> UPF["UsernamePasswordAuthenticationFilter<br/>login and logout pages"]
    BAF -.-> AM["AuthenticationManager<br/>same users, BCrypt"]
    UPF -.-> AM
    C1 --> API["REST controllers"]
    C2 --> WEB["WebController, Swagger UI"]
```

*Figure 2.2 - Architecture. One FilterChainProxy, two chains, one user store.*

The user store and the password encoder are those of 01.04 and 01.05. Both login filters use them, so alice has the same password in the browser and in curl.

## 3. See the Final Result First

This is what the finished application does. You will run the same commands in Chapter 5; for now, read the answers.

### The web chain

```bash
# The home page: public
curl http://localhost:8080/
Welcome to the bookshop. Log in at /login to see your account.

# The account page without a login: a redirect, and a session cookie
curl -i http://localhost:8080/account
HTTP/1.1 302
Set-Cookie: JSESSIONID=8E1A...; Path=/; HttpOnly
Location: /login

# A Basic header does not help here
curl -i -u alice:alice-password http://localhost:8080/account
HTTP/1.1 302
Location: /login
```

### The API chain

```bash
# No credentials: the challenge of 01.05, no cookie
curl -i http://localhost:8080/api/hello
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"

# The partner reads its report
curl -u partner:partner-password http://localhost:8080/api/partner/report
{"message":"Partner report: 42 orders shipped yesterday."}

# bob looks inside FilterChainProxy
curl -u bob:bob-password http://localhost:8080/api/admin/filter-chains
[{"position":1,"matcher":"Or [PathPattern [/api/**]]","filterCount":13,
  "filters":["DisableEncodeUrlFilter", ..., "BasicAuthenticationFilter", ..., "AuthorizationFilter"]},
 {"position":2,"matcher":"any request","filterCount":15,
  "filters":["DisableEncodeUrlFilter", ..., "UsernamePasswordAuthenticationFilter", ..., "AuthorizationFilter"]}]
```

### What the log says

```text
Will secure Or [PathPattern [/api/**]] with filters: DisableEncodeUrlFilter, ..., BasicAuthenticationFilter, ...
Will secure any request with filters: DisableEncodeUrlFilter, ..., UsernamePasswordAuthenticationFilter, ...
AUTHORIZATION denied: user=anonymousUser target=GET /account
AUTHENTICATION success: user=alice authorities=[ROLE_USER, FactorGrantedAuthority [...]]
AUTHENTICATION success: user=partner authorities=[ROLE_PARTNER, FactorGrantedAuthority [...]]
```

The two `Will secure` lines are written at startup at `DEBUG` level for the logger `org.springframework.security.web.DefaultSecurityFilterChain`. They are the quickest way to see which chains an application has, and in which order.

### The whole picture

| Endpoint | Chain | Anonymous | alice, Basic | alice, session | partner, Basic | bob, Basic |
| --- | --- | --- | --- | --- | --- | --- |
| `GET /` | web | 200 | 200 | 200 | 200 | 200 |
| `GET /account` | web | 302 | 302 | 200 | 302 | 302 |
| `GET /api/public/whoami` | API | 200 | 200 | 200 * | 200 | 200 |
| `GET /api/hello` | API | 401 | 200 | 401 | 200 | 200 |
| `GET /api/user/profile` | API | 401 | 200 | 401 | 403 | 200 |
| `GET /api/partner/report` | API | 401 | 403 | 401 | 200 | 403 |
| `GET /api/admin/report` | API | 401 | 403 | 401 | 403 | 200 |
| `GET /api/admin/filter-chains` | API | 401 | 403 | 401 | 403 | 200 |

* As `anonymousUser`: the API chain does not read the session. Every 302 goes to `/login`; every 401 carries the challenge. Read the table by column: "alice, Basic" works only in the API rows, "alice, session" only in the web rows.

> **Checkpoint #1**
>
> **Question.** bob sends a correct Basic header to `/account` and gets a redirect to the login page. Is his password wrong?
>
> **Answer.** No. `/account` is not under `/api/**`, so the web chain handles the request, and the web chain has no `BasicAuthenticationFilter`. Nobody reads the header; the request is anonymous, and the rule `authenticated()` sends it to the login page. The log shows `AUTHORIZATION denied: user=anonymousUser` and no authentication event at all.

## Part 2 · Build

Build the application in ten small steps, see progress after each one, and check every row of the behaviour matrix.

## 4. Project Setup

The project starts from the end state of 01.05 and adds no dependency. Several chains, `securityMatcher` and form login are all part of `spring-security-config` and `spring-security-web`, which the security starter already brings.

### Technology stack

| Technology | Version | Role in this tutorial |
| --- | --- | --- |
| Java | 21 | Language. |
| Spring Boot | 4.2 | Application, auto-configuration, error page. |
| Spring Security | 7.2 (managed by Boot) | `FilterChainProxy`, `HttpSecurity`, `securityMatcher`, form login and HTTP Basic. |
| springdoc-openapi | 3.2.1 | Swagger UI, now behind the login page. |
| Maven wrapper | 3.9 | Build. |

### Dependencies

| Dependency | What it adds | Why we need it |
| --- | --- | --- |
| `spring-boot-starter-webmvc` | Spring MVC, Tomcat, Jackson | The REST endpoints and the two web pages. |
| `spring-boot-starter-security` | Spring Security web, config and crypto | Both chains, both login mechanisms, the BCrypt hashes. |
| `springdoc-openapi-starter-webmvc-ui` | Swagger UI | Trying the API in the browser (Chapter 10). |
| `spring-boot-starter-webmvc-test` | JUnit 5, AssertJ, MockMvc | Integration and security tests (Chapter 13). |

### Configuration

```properties
spring.application.name=tutorial-01-06-security-filter-chain
# USERS: defined in code, in config/UserConfig.java, with BCrypt hashes.
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.api-docs.path=/v3/api-docs
logging.level.com.snncoding.security.filterchain.events=INFO
#logging.level.org.springframework.security=TRACE
```

The commented line is the most useful line of this tutorial. With `TRACE`, `FilterChainProxy` logs which chain it tries for each request, which one matches, and every filter of that chain the request passes.

### Folder structure

```text
tutorial-01-06-SecurityFilterChain/
├── README.md                       this guide in Markdown (same chapters)
├── pom.xml                         same dependencies as 01.05
├── mvnw, mvnw.cmd, .mvn/           Maven wrapper
├── Dockerfile                      runtime image for the packaged jar
├── docker-compose.yml              runs the image on port 8080
├── postman/
│   ├── collection.json             10 requests, both chains
│   └── environment.json            baseUrl and the five users
├── docs/
│   ├── architecture.md             FilterChainProxy and the two chains
│   ├── request-flow.md             sequence diagrams per chain
│   ├── annotations.md              @Order, @Hidden and the HttpSecurity methods
│   └── interview-questions.md      questions with answers
├── database/schema/README.md       no database in this step
├── pdf/
│   ├── tutorial-01-06-guide.pdf    this guide
│   └── tutorial-01-06-guide-tr.pdf this guide in Turkish
└── src/
    ├── main/java/com/snncoding/security/filterchain/
    │   ├── FilterChainApplication.java
    │   ├── config/
    │   │   ├── SecurityConfig.java          CHANGED: two chains, securityMatcher, @Order
    │   │   ├── UserConfig.java              CHANGED: + partner (PARTNER)
    │   │   ├── PasswordConfig.java          the PasswordEncoder bean of 01.04
    │   │   └── OpenApiConfig.java           describes both chains
    │   ├── events/                          SecurityEventsConfig, SecurityEventLogger
    │   └── web/
    │       ├── AccessController.java        the API endpoints of 01.05
    │       ├── AdminUserController.java     roles, flags and password format
    │       ├── PartnerController.java       NEW: GET /api/partner/report
    │       ├── FilterChainController.java   NEW: GET /api/admin/filter-chains
    │       ├── WebController.java           NEW: / and /account for the web chain
    │       └── dto/                         + FilterChainResponse
    └── test/java/com/snncoding/security/filterchain/
        ├── BasicAuth.java                   + partner()
        ├── StoredUsersTests.java            + the partner
        ├── SpringBootBacksOffTests.java
        ├── chains/
        │   └── FilterChainTests.java        NEW: which chain answers, sessions per chain
        └── web/
            ├── HttpBasicHeaderTests.java    unchanged: the API chain still speaks 01.05
            ├── AccessMatrixTests.java       + the partner rows
            ├── SecurityEventsTests.java
            └── RealServerStatusCodeTests.java  + redirect to /login on the real server
```

## 5. Step-by-Step Implementation

We build the project in ten small steps. Steps 1 and 2 start from 01.05 and look at the one chain it has. Steps 3 to 6 split it into two chains and put them in order. Steps 7 and 8 look at sessions and give the partner its own account, and steps 9 and 10 bring Swagger UI behind the login page and add tests.

### Step 1 · Create the project

- **Goal:** A Spring Boot 4.2 project with web, security and Swagger: the end state of 01.05 under a new name.
- **Why it matters:** The users, the hashes and the API rules stay the same, so every difference you see comes from the second chain.
- **Files created:** `pom.xml`, Maven wrapper, `FilterChainApplication.java`, and copies of the `config`, `events` and `web` packages of 01.05.
- **Files changed:** none yet

#### Code

Generate the project at [start.spring.io](https://start.spring.io): Maven, Java 21, Spring Boot 4.2.0, group `com.snncoding.security`, artifact `tutorial-01-06-security-filter-chain`, package `com.snncoding.security.filterchain`, dependencies *Spring Web* and *Spring Security*, then add springdoc. Copy the classes of 01.05 into the new package.

```xml
<artifactId>tutorial-01-06-security-filter-chain</artifactId>
<description>Tutorial 01.06 - Several SecurityFilterChains: securityMatcher, @Order and FilterChainProxy</description>
```

#### Explanation

At this point the application has one `SecurityFilterChain` bean: HTTP Basic only, stateless, for every path. That is the starting point we split in Steps 3 and 4.

#### Expected result

The application starts and behaves exactly like 01.05.

#### Verification

```bash
./mvnw spring-boot:run
curl -i http://localhost:8080/api/hello      # 401 + challenge, as in 01.05
```

#### Common mistakes

- Keeping the old package name `httpbasic` in some classes; component scanning then misses them.
- Keeping the old `logging.level...httpbasic.events` line; the security events then disappear from the log.

### Step 2 · Look at the one chain

- **Goal:** See the chain we have been using since 01.01: its matcher and its filters.
- **Why it matters:** Before we add a second chain, we need a way to see the chains. The same endpoint shows the result after every step.
- **Files created:** `web/FilterChainController.java`, `web/dto/FilterChainResponse.java`
- **Files changed:** none

#### Code

```java
public record FilterChainResponse(int position, String matcher, int filterCount, List<String> filters) { }
```

```java
@RestController
@RequestMapping("/api/admin/filter-chains")
public class FilterChainController {

    private final List<SecurityFilterChain> chains;     // every chain bean, sorted by @Order

    public FilterChainController(List<SecurityFilterChain> chains) {
        this.chains = chains;
    }

    @GetMapping
    public List<FilterChainResponse> chains() {
        List<FilterChainResponse> result = new ArrayList<>();
        for (int i = 0; i < chains.size(); i++) {
            SecurityFilterChain chain = chains.get(i);
            List<String> filters = chain.getFilters().stream()
                    .map(Filter::getClass).map(Class::getSimpleName).toList();
            result.add(new FilterChainResponse(i + 1, matcher(chain), filters.size(), filters));
        }
        return result;
    }

    private static String matcher(SecurityFilterChain chain) {
        if (chain instanceof DefaultSecurityFilterChain defaultChain) {
            return defaultChain.getRequestMatcher().toString();
        }
        return chain.getClass().getSimpleName();
    }
}
```

#### Explanation

1. A `SecurityFilterChain` is an object with two jobs: `matches(request)` says whether the chain is responsible for a request, and `getFilters()` returns its filters.
2. When Spring injects a `List` of beans, it sorts the list by `@Order`. That is the order in which `FilterChainProxy` asks the chains.
3. `HttpSecurity.build()` returns a `DefaultSecurityFilterChain`. Its `getRequestMatcher()` is what `matches` uses. A chain built without `securityMatcher` gets a matcher that accepts every request; its `toString()` is `any request`.
4. The path `/api/admin/filter-chains` falls under the existing rule `/api/admin/**`: only bob may look.

#### Expected result

```bash
curl -u bob:bob-password http://localhost:8080/api/admin/filter-chains
[{"position":1,"matcher":"any request","filterCount":13,
  "filters":["DisableEncodeUrlFilter","WebAsyncManagerIntegrationFilter","SecurityContextHolderFilter",
             "HeaderWriterFilter","CsrfFilter","LogoutFilter","BasicAuthenticationFilter",
             "RequestCacheAwareFilter","SecurityContextHolderAwareRequestFilter",
             "AnonymousAuthenticationFilter","SessionManagementFilter",
             "ExceptionTranslationFilter","AuthorizationFilter"]}]
```

#### Verification

Uncomment the `TRACE` line, restart and send one request. The log shows the same chain from the inside:

```text
Trying to match request against DefaultSecurityFilterChain defined as 'securityFilterChain'
    in [class path resource [.../SecurityConfig.class]] matching [any request] and having filters [...] (1/1)
Securing GET /api/hello
Invoking DisableEncodeUrlFilter (1/13)
...
```

#### Common mistakes

- Injecting `FilterChainProxy` and looking for it in the bean list. Spring Boot registers it under the name `springSecurityFilterChain`, as a `Filter`; the `SecurityFilterChain` beans are the parts it was built from.
- Exposing such an endpoint to everybody. The list of filters tells an attacker exactly which protections are active.

> **Checkpoint #2**
>
> **Question.** The chain of 01.05 has 13 filters, but we never added a single filter by hand. Where do they come from?
>
> **Answer.** From `HttpSecurity`. Spring injects it already prepared with defaults: CSRF protection, security headers, logout, the request cache, anonymous users, exception handling and more. Each call such as `httpBasic(...)` or `authorizeHttpRequests(...)` adds or changes a *configurer*, and `build()` asks every configurer for its filters and sorts them into a fixed order.

### Step 3 · Limit the API chain to /api/**

- **Goal:** Make the existing chain responsible for `/api/**` and nothing else.
- **Why it matters:** A chain without a matcher takes every request. Only a chain that leaves some paths alone makes room for a second chain.
- **Files created:** none
- **Files changed:** `config/SecurityConfig.java`

#### Code

```java
@Bean
SecurityFilterChain apiSecurityFilterChain(HttpSecurity http) throws Exception {
    http
        .securityMatcher("/api/**")                                // NEW: which requests this chain takes
        .authorizeHttpRequests(auth -> auth                         // what it allows, among those
            .requestMatchers("/api/public/**").permitAll()
            .requestMatchers("/api/admin/**").hasRole("ADMIN")
            .requestMatchers("/api/user/**").hasRole("USER")
            .anyRequest().authenticated())
        .httpBasic(basic -> basic.realmName(REALM))
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    return http.build();
}
```

#### Explanation

1. The bean is renamed to `apiSecurityFilterChain`. The name appears in the log and in startup errors, so it should say what the chain is for.
2. `securityMatcher("/api/**")` sets the matcher of the chain. It answers one question for `FilterChainProxy`: "is this request mine?"
3. `requestMatchers(...)` inside `authorizeHttpRequests` answers a different question, *after* the chain was chosen: "which rule applies to this request?"
4. The `/error` rule is gone from this chain: `/error` is not under `/api/**`, so this chain never sees it.

> **A gap: paths that no chain takes**
>
> Run the application now, with this one chain. `/api/**` works exactly as before, but every other path matches *no* chain. `FilterChainProxy` then lets the request pass without any security filter: `curl http://localhost:8080/v3/api-docs` answers 200 without a login, and Swagger UI opens without the Basic dialog. Step 4 closes the gap.

#### Expected result

```bash
curl -u bob:bob-password http://localhost:8080/api/admin/filter-chains
[{"position":1,"matcher":"Or [PathPattern [/api/**]]","filterCount":13, ...}]
```

#### Verification

`curl -i http://localhost:8080/api/hello` still gets 401 and the challenge. `curl -i http://localhost:8080/v3/api-docs` gets 200: unprotected.

#### Common mistakes

- Writing `securityMatcher("/api")`. It matches only the path `/api` itself, not `/api/hello`.
- Mixing up `securityMatcher` and `requestMatchers`. A path in `requestMatchers` that the `securityMatcher` does not include is dead code: the chain never sees such a request.

### Step 4 · Add the web chain

- **Goal:** A second chain for every other request: form login, logout, a session, and two pages.
- **Why it matters:** People get a login page and stay logged in. The API chain is not touched.
- **Files created:** `web/WebController.java`
- **Files changed:** `config/SecurityConfig.java`

#### Code

```java
@Bean
SecurityFilterChain webSecurityFilterChain(HttpSecurity http) throws Exception {
    http                                                        // no securityMatcher: any request
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/error").permitAll()
            .requestMatchers("/").permitAll()
            .anyRequest().authenticated())
        .formLogin(Customizer.withDefaults())                   // login page at /login
        .logout(Customizer.withDefaults());                     // logout page at /logout
    return http.build();
}
```

```java
@RestController
@Hidden                                                         // not part of the API documentation
public class WebController {

    @GetMapping(value = "/", produces = MediaType.TEXT_PLAIN_VALUE)
    public String home() {
        return "Welcome to the bookshop. Log in at /login to see your account.";
    }

    @GetMapping(value = "/account", produces = MediaType.TEXT_PLAIN_VALUE)
    public String account(Principal principal) {
        return "Your account, " + principal.getName() + ".";
    }
}
```

#### Explanation

1. The web chain has no `securityMatcher`. It takes any request that reaches it, which closes the gap of Step 3.
2. `formLogin` adds `UsernamePasswordAuthenticationFilter` (it checks `POST /login`) and the filters that generate the login and logout pages of 01.01. It also registers its own entry point: a redirect to `/login`.
3. There is no `sessionManagement` line, so the default policy `IF_REQUIRED` applies: after a form login, the security context is saved in the session.
4. The rules of each chain are now short and about one kind of client only.

#### Expected result

```bash
curl -i http://localhost:8080/account
HTTP/1.1 302
Set-Cookie: JSESSIONID=AF9E...; Path=/; HttpOnly
Location: /login
```

#### Verification

`curl http://localhost:8080/` shows the welcome text. `curl -i http://localhost:8080/v3/api-docs` is now a 302 to `/login`. Open <http://localhost:8080/account> in a browser: the login page of 01.01 appears.

#### Common mistakes

- Forgetting `/error` in the web chain. Every error of every request ends up as a forward to `/error`, and that forward is handled by the web chain (Chapter 9).
- Adding `httpBasic()` to the web chain "for tools". The web chain then answers some requests with a challenge and others with a redirect, the mix that 01.05 removed.

### Step 5 · Order the chains

- **Goal:** Make sure `FilterChainProxy` asks the API chain first.
- **Why it matters:** The first chain that matches wins. The web chain matches everything, so if it were asked first, the API chain would never get a request.
- **Files created:** none
- **Files changed:** `config/SecurityConfig.java`

#### Code

```java
@Bean
@Order(1)
SecurityFilterChain apiSecurityFilterChain(HttpSecurity http) throws Exception { ... }

@Bean
@Order(2)
SecurityFilterChain webSecurityFilterChain(HttpSecurity http) throws Exception { ... }
```

#### Explanation

`@Order` on a `@Bean` method gives the bean a position when Spring collects all beans of one type into a list. A lower number comes first. Spring Security collects every `SecurityFilterChain` bean this way and hands the sorted list to `FilterChainProxy`.

The rule is simple: **the most specific chain first, the chain that matches any request last**. Gaps between the numbers are allowed and useful: with 10, 20 and 100 you can later insert a chain without renumbering.

#### Expected result

```bash
curl -u bob:bob-password http://localhost:8080/api/admin/filter-chains
[{"position":1,"matcher":"Or [PathPattern [/api/**]]","filterCount":13, ...},
 {"position":2,"matcher":"any request","filterCount":15, ...}]
```

#### Verification

At startup the log shows two `Will secure` lines, the API chain first. For `/account` the `TRACE` log shows both tries:

```text
Trying to match request against ... 'apiSecurityFilterChain' ... matching [Or [PathPattern [/api/**]]] ... (1/2)
Trying to match request against ... 'webSecurityFilterChain' ... matching [any request] ... (2/2)
Securing GET /account
Invoking DisableEncodeUrlFilter (1/15)
```

#### Common mistakes

- Leaving out `@Order` and relying on the order of the methods in the class. That order is not something Spring promises; make it explicit.
- Putting `@Order` on the configuration class instead of on the bean methods. Both chains then share the same position.

> **Checkpoint #3**
>
> **Question.** A request for `/api/hello` matches the API chain. Does `FilterChainProxy` also run the filters of the web chain afterwards?
>
> **Answer.** No. `FilterChainProxy` stops at the first chain that matches and runs only its filters. The web chain, its login page and its session are never involved in an API request. The TRACE log shows one `Trying to match` line for `/api/hello`, and two for `/account`.

### Step 6 · Watch the wrong order fail

- **Goal:** See what Spring Security does when a chain can never be reached.
- **Why it matters:** The wrong order is the most common mistake with several chains. Spring Security catches it at startup, and the message tells you exactly what to do.
- **Files created:** none
- **Files changed:** `config/SecurityConfig.java`, temporarily

#### Code

```java
@Bean
@Order(3)                                                       // was 1: now asked after the web chain
SecurityFilterChain apiSecurityFilterChain(HttpSecurity http) throws Exception { ... }
```

#### Explanation

At startup, `WebSecurity` checks the list of chains before it builds `FilterChainProxy`. If a chain that matches any request is followed by another chain, the later chain can never be reached, and the check throws `UnreachableFilterChainException`:

```text
UnreachableFilterChainException: A filter chain that matches any request [DefaultSecurityFilterChain
defined as 'webSecurityFilterChain' ...] has already been configured, which means that this filter chain
[DefaultSecurityFilterChain defined as 'apiSecurityFilterChain' ... matching [Or [PathPattern [/api/**]]] ...]
will never get invoked. Please use `HttpSecurity#securityMatcher` to ensure that there is only one filter
chain configured for 'any request' and that the 'any request' filter chain is published last.
```

#### Expected result

The application does not start. The message names both beans, so you know which one to move.

#### Verification

Put `@Order(1)` back. The application starts again, and `thereAreTwoChainsAndTheApiChainComesFirst` is green.

#### Common mistakes

- "Fixing" the error by giving the web chain a `securityMatcher` that lists some paths. The application starts, but every path not in the list matches no chain and is unprotected (Step 3).
- Thinking the check catches every overlap. It only catches a chain behind an "any request" chain. Two chains with `/api/**` and `/api/admin/**` in the wrong order start without error, and the second never gets a request (Exercise 2).

### Step 7 · One session, two chains

- **Goal:** Log in through the form, open the account page, and see what the API makes of the same session.
- **Why it matters:** Each chain has its own way to find the logged-in user. That is the answer to the teaser.
- **Files created:** none
- **Files changed:** none

#### Code

```bash
# 1. Get the login page; keep its session and its CSRF token
TOKEN=$(curl -s -c jar.txt http://localhost:8080/login \
        | grep -o 'name="_csrf"[^>]*value="[^"]*"' | sed 's/.*value="//; s/"//')

# 2. Log in through the form
curl -i -b jar.txt -c jar.txt -d "username=alice&password=alice-password&_csrf=$TOKEN" \
     http://localhost:8080/login
HTTP/1.1 302
Set-Cookie: JSESSIONID=DFC9...; Path=/; HttpOnly
Location: /

# 3. The web chain knows alice
curl -b jar.txt http://localhost:8080/account
Your account, alice.

# 4. The API chain does not
curl -i -b jar.txt http://localhost:8080/api/hello
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"

curl -b jar.txt http://localhost:8080/api/public/whoami
{"name":"anonymousUser","authenticated":false,"authorities":["ROLE_ANONYMOUS"],"type":"AnonymousAuthenticationToken"}
```

#### Explanation

1. The login page is generated by the web chain and contains a hidden field `_csrf`. The web chain's `CsrfFilter` requires it on the `POST`.
2. After the login, the web chain saves the security context in the session and changes the session ID (session fixation protection, module 11). That is why a new `JSESSIONID` arrives.
3. On `/account`, the web chain's `SecurityContextHolderFilter` loads the context from the session: alice.
4. On `/api/hello`, the API chain runs. Because it is `STATELESS`, its `SecurityContextHolderFilter` never looks into the session. The cookie arrives, and nothing reads it.

#### Expected result

Same cookie, two answers: 200 for `/account`, 401 for `/api/hello`.

#### Verification

`FilterChainTests.aFormLoginOpensTheAccountPage` and `theApiIgnoresTheWebSession`.

#### Common mistakes

- Expecting the API to "see" the browser login. Each chain decides on its own how it finds the user; nothing is shared between chains except the user store.
- Making the API chain read the session to fix this. The API would then accept the browser's cookie, and with it cross-site requests from other web sites (CSRF, module 15).

> **Checkpoint #4**
>
> **Question.** The teaser asked why alice, logged in through the form, gets 401 on `/api/hello`. What is the answer?
>
> **Answer.** `/api/hello` belongs to the API chain, and the API chain is stateless: it takes the user only from the `Authorization` header of the request. alice's login lives in the session, which only the web chain reads. To the API chain she is anonymous, so the rule `authenticated()` sends the challenge.

### Step 8 · A technical account for the partner

- **Goal:** Give the partner's script its own account and its own area of the API.
- **Why it matters:** Until now the script used bob's password. A technical account with one role can be revoked on its own and can read only what it needs.
- **Files created:** `web/PartnerController.java`
- **Files changed:** `config/UserConfig.java`, `config/SecurityConfig.java`

#### Code

```java
// partner-password
static final String PARTNER_HASH = "{bcrypt}$2a$10$xhFoYRpb7sGyyXj0Fc4lU.IAW5zHy7ZgIJLtoBoMrlJyn0laGPflq";
...
UserDetails partner = User.withUsername("partner").password(PARTNER_HASH).roles("PARTNER").build();
return new InMemoryUserDetailsManager(alice, bob, carol, erin, partner);
```

```text
.authorizeHttpRequests(auth -> auth
    .requestMatchers("/api/public/**").permitAll()
    .requestMatchers("/api/partner/**").hasRole("PARTNER")     // NEW
    .requestMatchers("/api/admin/**").hasRole("ADMIN")
    .requestMatchers("/api/user/**").hasRole("USER")
    .anyRequest().authenticated())
```

```java
@GetMapping("/report")
public MessageResponse report() {
    return new MessageResponse("Partner report: 42 orders shipped yesterday.");
}
```

#### Explanation

The new rule goes into the API chain, because `/api/partner/**` is under `/api/**`. Putting it into the web chain would have no effect at all: the web chain never sees such a request.

The partner has only the role `PARTNER`. `/api/hello` needs only a login, so the partner may call it; `/api/user/profile` needs `USER`, so the partner gets 403.

#### Expected result

```bash
curl -u partner:partner-password http://localhost:8080/api/partner/report     # 200
curl -i -u partner:partner-password http://localhost:8080/api/user/profile    # 403, no challenge
curl -i -u bob:bob-password http://localhost:8080/api/partner/report          # 403
```

#### Verification

`AccessMatrixTests`: `partnerReadsThePartnerReport`, `partnerMayNotReadUserPages`, `bobIsNoPartner`, `anonymousCallerOnPartnerEndpointGets401`. `StoredUsersTests.thePartnerHasOnlyThePartnerRole`.

#### Common mistakes

- Giving the technical account `USER` or `ADMIN` "so that it works". A leaked script password then opens much more than the report.
- Expecting bob to read the partner report because he is an admin. Roles are not a hierarchy unless you declare one (module 05).

### Step 9 · Swagger behind the login page

- **Goal:** Testers log in to Swagger UI through the login page, and still call the API with Basic.
- **Why it matters:** Swagger UI is a web page, so it belongs to the web chain. The API it calls belongs to the API chain. Both chains meet in one browser tab.
- **Files created:** none
- **Files changed:** `config/OpenApiConfig.java`: title and description

#### Code

```java
@OpenAPIDefinition(
    info = @Info(title = "Tutorial 01.06 - SecurityFilterChain", version = "1.0",
        description = "Two security filter chains. /api/** is served by the API chain: HTTP Basic, realm "
            + "\"Bookshop API\", no session. Everything else, including this Swagger UI, is served by the web "
            + "chain: form login at /login and a session. Users: alice / alice-password (USER), ..."),
    security = @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH))
@SecurityScheme(name = OpenApiConfig.BASIC_AUTH, type = SecuritySchemeType.HTTP, scheme = "basic")
```

#### Explanation

`/swagger-ui.html`, `/swagger-ui/**` and `/v3/api-docs` are not under `/api/**`, so the web chain serves them, and `anyRequest().authenticated()` sends an anonymous visitor to the login page. After the login, the session opens Swagger UI. The requests Swagger UI sends to `/api/**` go to the API chain, which ignores the session: they need the *Authorize* button and its Basic header.

#### Expected result

```bash
curl -i http://localhost:8080/swagger-ui.html
HTTP/1.1 302
Location: /login
```

#### Verification

In a private browser window, open Swagger UI: the login page appears, not the browser's dialog. Log in as bob; Swagger UI loads. Execute `GET /api/hello` before using *Authorize*: 401. After *Authorize* as bob: 200.

#### Common mistakes

- Adding `/swagger-ui/**` to the API chain's matcher. Swagger UI would then need Basic again, which is what operations wanted to get rid of.
- Forgetting `/v3/api-docs`. Swagger UI loads its page from one path and the API description from another; both must be reachable after the login.

### Step 10 · Prove it with tests

- **Goal:** Every statement of this chapter as an automated test.
- **Why it matters:** One wrong `@Order` or one missing matcher changes which chain answers, without a single compiler error.
- **Files created:** `chains/FilterChainTests.java`
- **Files changed:** `BasicAuth.java`, `AccessMatrixTests.java`, `StoredUsersTests.java`, `RealServerStatusCodeTests.java`

#### Code

```java
@Autowired
private List<SecurityFilterChain> chains;      // sorted by @Order

@Test
void thereAreTwoChainsAndTheApiChainComesFirst() {
    assertThat(chains).hasSize(2);
    assertThat(matcherOf(chains.get(0))).contains("/api/**");
    assertThat(matcherOf(chains.get(1))).isEqualTo("any request");
}

@Test
void theApiIgnoresTheWebSession() throws Exception {
    MockHttpSession session = formLogin("alice", "alice-password");

    mockMvc.perform(get("/api/hello").session(session))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, CHALLENGE));
}
```

#### Explanation

The helper `formLogin` does what a browser does: it gets `/login`, reads the `_csrf` value from the page with a regular expression, and posts the form with the same `MockHttpSession`. The session it returns is the browser's cookie jar. Using the real login page, instead of a test shortcut, proves that the web chain's form login, CSRF protection and session work together.

#### Expected result

```bash
./mvnw test
Tests run: 63, Failures: 0, Errors: 0, Skipped: 0
```

#### Verification

Remove `.securityMatcher("/api/**")` from the API chain and run the tests: the context fails to start with `UnreachableFilterChainException`, because now *both* chains match any request. Put it back.

#### Common mistakes

- Testing only with `@WithMockUser`. It puts a user into the context directly and skips the login filters, so it cannot show that a chain ignores a header or a session (01.14).
- Asserting only status codes. A 401 from the wrong chain looks like a 401 from the right one; check the `WWW-Authenticate` or `Location` header too.

## 6. Verify the Behaviour

01.06 is an *architecture* topic: the matrix has a row for each kind of request that tests which chain answers, and how. Each row is an automated test or a command you run by hand (Chapter 13).

### Behaviour matrix

| # | Scenario | Request | Chain | Expected | Evidence |
| --- | --- | --- | --- | --- | --- |
| 1 | Home page, anonymous | `GET /` | web | 200 | Welcome text |
| 2 | Account page, anonymous | `GET /account` | web | 302 | `Location: /login`, `Set-Cookie: JSESSIONID` |
| 3 | API, no credentials | `GET /api/hello` | API | 401 | Challenge, no cookie |
| 4 | API from a browser | `Accept: text/html` | API | 401 | Challenge, no `Location` |
| 5 | Basic header on a web page | `-u alice:alice-password` `/account` | web | 302 | `Location: /login`, no authentication event |
| 6 | Form login | `POST /login` with `_csrf` | web | 302 | `Location: /`, new `JSESSIONID` |
| 7 | Account page with the session | `GET /account` | web | 200 | "Your account, alice." |
| 8 | API with the session | `GET /api/hello` | API | 401 | Challenge |
| 9 | Public API with the session | `GET /api/public/whoami` | API | 200 | `anonymousUser` |
| 10 | Partner, own report | `-u partner:...` `/api/partner/report` | API | 200 | "Partner report: ..." |
| 11 | Partner, user page | `-u partner:...` `/api/user/profile` | API | 403 | No challenge |
| 12 | bob, partner report | `-u bob:...` `/api/partner/report` | API | 403 | No role hierarchy |
| 13 | bob lists the chains | `/api/admin/filter-chains` | API | 200 | Two chains, API first, 13 and 15 filters |
| 14 | alice lists the chains | `-u alice:...` `/api/admin/filter-chains` | API | 403 | Admin only |
| 15 | Swagger UI, anonymous | `GET /swagger-ui.html` | web | 302 | `Location: /login` |
| 16 | Unknown paths | `/nothing`; bob on `/api/nothing` | web; API | 302; 404 | Every path has a chain |
| 17 | Chains in the wrong order | API chain `@Order(3)` | - | no start | `UnreachableFilterChainException` |

### Why did this happen?

#### Rows 1 to 5: the path chooses the chain

`FilterChainProxy` looks only at the path to choose a chain. Everything else follows from the chain's own setup: the web chain answers a missing login with its form-login entry point (a redirect, and a session for the request cache), the API chain with its Basic entry point (the challenge, no session). The Basic header in row 5 lands in a chain that has no filter to read it.

#### Rows 6 to 9: two ways to find the user

The web chain keeps the user in the session; the API chain reads the header of each request. The same browser, with the same cookie, is logged in for one chain and anonymous for the other.

#### Rows 10 to 14: rules live in their chain

The new partner rule is part of the API chain, like all `/api/**` rules. 401 and 403 work exactly as in 01.05, because the API chain is the chain of 01.05 with a matcher.

#### Rows 15 to 17: no gaps, no unreachable chains

Because the last chain matches any request, every path has a chain: unknown web paths go to the login page, unknown API paths get the 404 of Spring MVC after the API chain allowed bob in. Row 17 is the check that protects this design at startup.

Chapter 9 shows the internal path behind rows 2, 3 and 8.

### Request flow

```mermaid
flowchart TB
    R["Request"] --> Q{"FilterChainProxy:<br/>path under /api/** ?"}
    Q -- "yes, chain 1" --> A["API chain, 13 filters<br/>user from the Basic header"]
    Q -- "no, chain 2" --> W["web chain, 15 filters<br/>user from the session"]
    A --> AR{"rule"}
    W --> WR{"rule"}
    AR -- "denied, anonymous" --> A401["401 + challenge<br/>no session"]
    AR -- "denied, logged in" --> A403["403"]
    AR -- "allowed" --> A200["200"]
    WR -- "denied, anonymous" --> W302["302 /login<br/>request saved in a session"]
    WR -- "allowed" --> W200["200"]
```

*Figure 6.1 - Request flow. One question decides the chain; after that the two chains never meet.*

Rows 3, 4 and 8 end in the 401 of the API branch, rows 11, 12 and 14 in its 403. Rows 2, 5 and 15 end in the 302 of the web branch, row 7 in its 200.

> **Checkpoint #5**
>
> **Question.** A request to `/api/hello` is rejected by the API chain with 401, and Spring Boot forwards it to `/error` to write the JSON body. Which chain handles the forward?
>
> **Answer.** The web chain. `FilterChainProxy` chooses the chain again for the forward, and `/error` is not under `/api/**`. That is why the web chain needs `.requestMatchers("/error").permitAll()`: without it, the anonymous caller is denied again on `/error`, and the web chain turns the API's 401 into a redirect to the login page (Exercise 4).

## Part 3 · Understand

What happened in Part 2, and why: the concepts behind several chains, the code line by line, and the classes inside Spring Security that choose and run a chain.

## 7. Core Concepts

Every concept below points back to a row of the behaviour matrix in Chapter 6.

**Reused from 01.01 to 01.05:** form login and the generated login page (01.01), 401 versus 403 (01.02), `UserDetailsService` (01.03), BCrypt (01.04), HTTP Basic, the challenge and `STATELESS` (01.05).

**Met here, taught later:** `AuthenticationManager` (01.07), custom filters (01.08 and module 07), custom entry points (01.12), sessions and session fixation (module 11), CSRF (module 15), the HTTP firewall (module 23), role hierarchies (module 05).

#### SecurityFilterChain

- **You see:** Two `@Bean` methods in `SecurityConfig`; two entries in `/api/admin/filter-chains` (row 13).
- **Spring stores:** A `DefaultSecurityFilterChain` per bean: one `RequestMatcher` and an ordered list of filters.
- **Why it matters:** It is the unit of configuration. Everything a chain does, its login, its session policy, its rules, applies only to the requests it matches.
- **Mistakes:** Thinking a request passes through all chains. It passes through exactly one (Checkpoint #3), or none.

#### FilterChainProxy

- **You see:** The `Trying to match request against ... (1/2)` lines in the TRACE log.
- **Spring stores:** One `FilterChainProxy` bean, named `springSecurityFilterChain`, holding the sorted list of chains.
- **Why it matters:** It is the only Spring Security filter the servlet container knows. It picks a chain per request and runs that chain's filters as a small chain of its own.
- **Mistakes:** Registering a security filter as a plain servlet filter as well. It then runs for every request, outside any chain (01.08).

#### securityMatcher

- **You see:** `.securityMatcher("/api/**")`; the matcher `Or [PathPattern [/api/**]]` in row 13.
- **Spring stores:** The `RequestMatcher` of the chain. Several patterns are combined with *or*; that is why even one pattern is shown inside `Or [...]`.
- **Why it matters:** It decides which requests the chain is responsible for. Without it, the chain matches any request.
- **Mistakes:** Using it to express permissions. It does not deny anything: a request it does not match simply goes to the next chain.

|  | `securityMatcher(...)` | `requestMatchers(...)` in `authorizeHttpRequests` |
| --- | --- | --- |
| Question it answers | Is this request for this chain? | Which rule applies to this request? |
| Asked by | `FilterChainProxy`, before any filter runs | `AuthorizationFilter`, the last filter of the chain |
| If nothing matches | The next chain is asked; after the last one, no security at all | The request falls through to `anyRequest()`, or is denied |
| In this tutorial | `/api/**` for the API chain, nothing for the web chain | `/api/partner/**`, `/error`, `/`, ... |

#### @Order

- **You see:** `@Order(1)` on the API chain, `@Order(2)` on the web chain; `"position":1` and `2` in row 13.
- **Spring stores:** An order value on the bean definition; Spring sorts the list of `SecurityFilterChain` beans by it.
- **Why it matters:** The first chain that matches wins, so the order is part of the security design.
- **Mistakes:** Giving two chains the same order value. Their relative order is then not defined.

#### The "any request" chain

- **You see:** `"matcher":"any request"` for the web chain; `UnreachableFilterChainException` in row 17.
- **Spring stores:** An `AnyRequestMatcher` as the chain's matcher.
- **Why it matters:** A last chain that takes everything guarantees that no path is left without security. It must be the last one, and there may be only one.
- **Mistakes:** Removing it and listing paths instead. Every path you forget is then unprotected (Step 3).

#### Session per chain

- **You see:** alice's session opens `/account` and is ignored by `/api/hello` (rows 7 and 8).
- **Spring stores:** Each chain has its own `SecurityContextRepository`. The web chain's stores the context in the `HttpSession`; the API chain's, with `STATELESS`, only in the request.
- **Why it matters:** The session belongs to the servlet container and is shared; whether it means "logged in" is a decision of each chain.
- **Mistakes:** Expecting a login in one chain to be valid in another.

#### Entry point per chain

- **You see:** 401 with a challenge on `/api/hello`, 302 to `/login` on `/account` (rows 2 to 4).
- **Spring stores:** One `ExceptionTranslationFilter` per chain, each with the entry point of its chain's login mechanism.
- **Why it matters:** Each kind of client gets the answer it understands, without any guessing from `Accept` headers.
- **Mistakes:** Adding a second login mechanism to a chain "just in case" and mixing the answers again.

#### HttpSecurity and WebSecurity

- **You see:** The `HttpSecurity http` parameter of each bean method.
- **Spring stores:** A new `HttpSecurity` for every bean method (it is a prototype bean). `WebSecurity` collects the built chains and builds `FilterChainProxy` from them.
- **Why it matters:** One `HttpSecurity` builds one chain. That is why the two chains do not share settings: each starts from the defaults.
- **Mistakes:** Expecting a setting of one chain, such as `STATELESS`, to apply to the other.

> **The two sides of the servlet filter**
>
> The servlet container knows only one Spring Security filter: `DelegatingFilterProxy`, registered by Spring Boot under the name `springSecurityFilterChain`. It forwards every request to the `FilterChainProxy` bean. So the container sees one filter, and Spring Security sees a list of chains behind it. Adding a chain changes nothing in the servlet configuration.

> **Checkpoint #6**
>
> **Question.** A team wants `/api/admin/**` to require ADMIN and `/api/user/**` to require USER. A developer proposes a third chain for `/api/admin/**`. Is that a good idea?
>
> **Answer.** No. Both paths use the same mechanism: HTTP Basic, stateless, the same entry point. Only the permission differs, and permissions are the job of `requestMatchers` inside one chain. A third chain would duplicate the Basic setup and the session policy, and would have to be ordered before the API chain. A new chain is worth it only when the *mechanism* differs.

## 8. Source Code Deep Dive

### Component diagram

```mermaid
flowchart TB
    SC["SecurityConfig"]:::ours --> C1["apiSecurityFilterChain<br/>Order 1, /api/**"]:::ours
    SC --> C2["webSecurityFilterChain<br/>Order 2, any request"]:::ours
    C1 --> H1["HttpSecurity 1<br/>httpBasic, STATELESS"]:::sec
    C2 --> H2["HttpSecurity 2<br/>formLogin, logout"]:::sec
    H1 --> D1["DefaultSecurityFilterChain<br/>13 filters"]:::sec
    H2 --> D2["DefaultSecurityFilterChain<br/>15 filters"]:::sec
    D1 --> WS["WebSecurity<br/>sorts and validates"]:::sec
    D2 --> WS
    WS --> FCP["FilterChainProxy"]:::sec
    FCC["FilterChainController"]:::ours -. "List of SecurityFilterChain" .-> D1
    FCC -.-> D2
    UC["UserConfig<br/>5 users"]:::ours -. "shared by both" .-> AM["AuthenticationManager"]:::sec
    classDef sec fill:#eef3ef,stroke:#5fa035
    classDef ours fill:#fbeee3,stroke:#d9822b
```

*Figure 8.1 - Components. Green: Spring Security. Orange: our code. Two bean methods produce two chains; WebSecurity turns them into one FilterChainProxy.*

### SecurityConfig.java

- **Purpose:** Defines both chains and their order.
- **Responsibilities:** API chain: `securityMatcher("/api/**")`, the API rules with the partner rule, HTTP Basic with the realm, `STATELESS`. Web chain: `/error` and `/` public, everything else authenticated, form login, logout.
- **Lifecycle:** Each bean method runs once at startup with its own `HttpSecurity`.
- **Relationships:** Both chains use the `UserDetailsService` and `PasswordEncoder` beans through Spring Security's auto-detection.
- **Fields:** `REALM = "Bookshop API"`, used by the API chain and the tests.

```java
@Bean
@Order(1)
SecurityFilterChain apiSecurityFilterChain(HttpSecurity http) throws Exception {
    http
        .securityMatcher("/api/**")
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/api/public/**").permitAll()
            .requestMatchers("/api/partner/**").hasRole("PARTNER")
            .requestMatchers("/api/admin/**").hasRole("ADMIN")
            .requestMatchers("/api/user/**").hasRole("USER")
            .anyRequest().authenticated())
        .httpBasic(basic -> basic.realmName(REALM))
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    return http.build();
}
```

Read the method from top to bottom as one sentence: "for `/api/**`, with these rules, log in with Basic and keep no session". The web chain reads: "for everything else, with these rules, log in with a form and keep the login in the session".

### FilterChainController.java

- **Purpose:** Shows the chains at runtime: position, matcher, number of filters, filter names.
- **Responsibilities:** Reads the injected `List<SecurityFilterChain>`; maps each chain to a `FilterChainResponse`.
- **Lifecycle:** The list is injected once; the chains do not change after startup.
- **Relationships:** Protected by the API chain's rule `/api/admin/**`.

The list Spring injects is sorted the same way as the list inside `FilterChainProxy`, because both are built from the same beans with the same `@Order` values. That makes the endpoint a reliable view of the real order.

### WebController.java and PartnerController.java

- **Purpose:** `WebController`: the two pages of the web chain. `PartnerController`: the partner's report in the API chain.
- **Responsibilities:** `/` returns the welcome text; `/account` greets the `Principal`; `/api/partner/report` returns a `MessageResponse`.
- **Lifecycle:** Called only after the chain of their path let the request through.
- **Relationships:** `@Hidden` keeps the web pages out of the API documentation.

Neither controller knows which chain protects it. The path decides that, in `SecurityConfig`. Moving `/account` to `/api/account` would put it into the API chain without changing a line of the controller.

### UserConfig.java

- **Purpose:** The five users, with BCrypt hashes.
- **Responsibilities:** alice, bob, carol and erin as in 01.05; `partner` with only `ROLE_PARTNER`.
- **Lifecycle:** Built once at startup.
- **Relationships:** One `UserDetailsService` for both chains.
- **Fields:** `ALICE_HASH` to `ERIN_HASH` and `PARTNER_HASH`.

### OpenApiConfig.java and application.properties

`OpenApiConfig` keeps the Basic security scheme of 01.05 and explains in its description which chain serves what. `application.properties` has no security setting; the chains are code. The `TRACE` line is the one to switch on when a request lands in an unexpected chain.

### Important design decisions

- **Split by mechanism, not by permission.** Two chains, because Basic and form login need different entry points and session policies.
- **Specific chain first, catch-all chain last.** No path is left without a chain.
- **Descriptive bean names.** They appear in the log and in startup errors.
- **One user store.** Both chains log in the same people; only the transport differs.
- **A view into the running configuration.** `/api/admin/filter-chains` and its tests make the order visible and keep it from changing unnoticed.

## 9. Spring Security Internals

### From the servlet container to one chain

```mermaid
flowchart TB
    T["Tomcat"] --> DFP["DelegatingFilterProxy<br/>springSecurityFilterChain"]
    DFP --> FCP["FilterChainProxy"]
    FCP --> FW["HttpFirewall<br/>rejects malformed paths"]
    FW --> SEL{"first chain<br/>that matches"}
    SEL -->|"/api/**"| VC1["VirtualFilterChain<br/>13 API filters"]
    SEL -->|"any request"| VC2["VirtualFilterChain<br/>15 web filters"]
    VC1 --> MVC["DispatcherServlet"]
    VC2 --> MVC
```

*Figure 9.1 - The road of one request. The firewall runs before any chain is chosen; the chosen chain's filters then run one after another.*

### Inside FilterChainProxy

```java
// simplified from the Spring Security source
private void doFilterInternal(ServletRequest request, ServletResponse response, FilterChain chain) {
    HttpServletRequest firewalled = firewall.getFirewalledRequest((HttpServletRequest) request);
    List<Filter> filters = getFilters(firewalled);
    if (filters == null || filters.isEmpty()) {
        chain.doFilter(firewalled, response);          // no chain matched: no security at all
        return;
    }
    new VirtualFilterChain(chain, filters).doFilter(firewalled, response);
}

private List<Filter> getFilters(HttpServletRequest request) {
    for (SecurityFilterChain securityChain : filterChains) {
        if (securityChain.matches(request)) {        // "Trying to match request against ..."
            return securityChain.getFilters();         // the first match wins
        }
    }
    return null;
}
```

Two lines explain the whole tutorial. The loop returns at the *first* match, so the order of `filterChains` is the order of `@Order`. And when no chain matches, the request continues into the application without a single security filter: that is the gap of Step 3.

### The two chains, filter by filter

| # | Filter |
|---|---|
| 1 | `DisableEncodeUrlFilter` |
| 2 | `WebAsyncManagerIntegrationFilter` |
| 3 | `SecurityContextHolderFilter` |
| 4 | `HeaderWriterFilter` |
| 5 | `CsrfFilter` |
| 6 | `LogoutFilter` |
| 7 | **`BasicAuthenticationFilter`** |
| 8 | `RequestCacheAwareFilter` |
| 9 | `SecurityContextHolderAwareRequestFilter` |
| 10 | `AnonymousAuthenticationFilter` |
| 11 | **`SessionManagementFilter`** |
| 12 | `ExceptionTranslationFilter` |
| 13 | `AuthorizationFilter` |

*API chain, Order 1, matcher Or [PathPattern [/api/**]]. Green: the filters only this chain has. Bold: the filters used in this tutorial.*

*Figure 9.2 - The API chain: the 13 filters of 01.05, unchanged.*

| # | Filter |
|---|---|
| 1 | `DisableEncodeUrlFilter` |
| 2 | `WebAsyncManagerIntegrationFilter` |
| 3 | `SecurityContextHolderFilter` |
| 4 | `HeaderWriterFilter` |
| 5 | `CsrfFilter` |
| 6 | `LogoutFilter` |
| 7 | **`UsernamePasswordAuthenticationFilter`** |
| 8 | **`DefaultResourcesFilter`** |
| 9 | **`DefaultLoginPageGeneratingFilter`** |
| 10 | **`DefaultLogoutPageGeneratingFilter`** |
| 11 | `RequestCacheAwareFilter` |
| 12 | `SecurityContextHolderAwareRequestFilter` |
| 13 | `AnonymousAuthenticationFilter` |
| 14 | `ExceptionTranslationFilter` |
| 15 | `AuthorizationFilter` |

*Web chain, Order 2, matcher any request. Green: the filters only this chain has. Bold: the filters used in this tutorial.*

*Figure 9.3 - The web chain: form login with its generated pages, and no SessionManagementFilter.*

Ten filters appear in both chains, but they are different *objects*, configured differently. The `SecurityContextHolderFilter` of the web chain loads the context from the session; the one of the API chain never does. The `ExceptionTranslationFilter` of the web chain redirects to `/login`; the one of the API chain sends the challenge.

> **Why only the API chain has a SessionManagementFilter**
>
> Spring Security 7 adds `SessionManagementFilter` only when a session setting needs it. With the defaults, session fixation protection runs inside the login filter at login time, and no separate filter is needed. Setting a session creation policy explicitly, as the API chain does with `STATELESS`, is one of the settings that brings the filter back. The exact list depends on the version; the endpoint of Step 2 always shows the truth for yours.

### Where the order is checked

When the application starts, `WebSecurity` builds `FilterChainProxy` from the sorted list of chains and hands the list to `WebSecurityFilterChainValidator`. Among other checks, it walks the list, and when it finds a chain whose matcher is `AnyRequestMatcher` that is not the last one, it throws `UnreachableFilterChainException` (row 17). It also rejects two chains with the same matcher. It does not compare path patterns: `/api/**` before `/api/admin/**` starts without error, and the second chain never gets a request.

### Sequence: an anonymous visitor on /account

```mermaid
sequenceDiagram
    participant B as Browser
    participant P as FilterChainProxy
    participant SC as ContextFilter
    participant ET as ExceptionTranslation
    participant AZ as AuthorizationFilter
    participant EP as LoginEntryPoint
    B->>P: GET /account
    P->>P: API chain? no. Web chain? yes
    P->>SC: web chain, filter 3
    SC->>SC: no session, empty context
    SC->>ET: anonymousUser
    ET->>AZ: check the rule
    AZ-->>ET: AuthorizationDeniedException
    ET->>ET: save request in a new session
    ET->>EP: commence
    EP-->>B: 302 /login + JSESSIONID
```

*Figure 9.4 - Row 2. The session is created by the request cache, so that the login page can send alice back to /account.*

### Sequence: alice's session on /api/hello

```mermaid
sequenceDiagram
    participant B as Browser
    participant P as FilterChainProxy
    participant SC as ContextFilter
    participant BA as BasicAuthFilter
    participant ET as ExceptionTranslation
    participant EP as BasicEntryPoint
    B->>P: GET /api/hello, cookie JSESSIONID
    P->>P: API chain? yes
    P->>SC: API chain, filter 3
    SC->>SC: STATELESS, session not read
    SC->>BA: empty context
    BA->>ET: no Basic header, anonymousUser
    ET->>ET: rule denies, caller anonymous
    ET->>EP: commence
    EP-->>B: 401 + WWW-Authenticate
```

*Figure 9.5 - Row 8. The cookie arrives with the request, but no filter of the API chain reads the session.*

### Internal classes, in execution order

| Class | What it does in this tutorial |
| --- | --- |
| `HttpSecurity` | At startup, once per bean method: collects configurers and builds one `DefaultSecurityFilterChain`. |
| `WebSecurity` | At startup: collects the chains, sorted by `@Order`, and builds `FilterChainProxy`. |
| `WebSecurityFilterChainValidator` | At startup: throws `UnreachableFilterChainException` for a chain behind an "any request" chain. |
| `DelegatingFilterProxy` | The servlet filter; forwards each request to the `FilterChainProxy` bean. |
| `FilterChainProxy` | Applies the firewall, finds the first matching chain, runs its filters. |
| `StrictHttpFirewall` | Rejects requests with dangerous paths before any chain is chosen. |
| `DefaultSecurityFilterChain` | `matches(request)` through its `RequestMatcher`; `getFilters()`. |
| `PathPatternRequestMatcher`, `OrRequestMatcher`, `AnyRequestMatcher` | The matchers behind `/api/**` and "any request". |
| `VirtualFilterChain` | Runs the filters of the chosen chain, then continues with the servlet's own chain. |

### A forward is a new request for FilterChainProxy

When an entry point calls `response.sendError(401)`, Tomcat forwards to `/error`, and `FilterChainProxy` chooses a chain again for that forward. `/error` is not under `/api/**`, so the *web* chain handles the error page of every API error. Its rule `.requestMatchers("/error").permitAll()` lets it through, and Spring Boot writes the JSON body. Without that rule, an anonymous API caller would be denied a second time on `/error`, and the web chain would answer with a redirect to `/login` (Exercise 4).

### ignoring() is not permitAll()

A `WebSecurityCustomizer` can tell `WebSecurity` to ignore paths: `web -> web.ignoring().requestMatchers("/images/**")`. That creates an extra chain with *no filters at all*, in front of all others. No security headers, no firewall-backed context, no CSRF. Spring Security warns about it at startup:

```text
You are asking Spring Security to ignore ... This is not recommended --
please use permitAll via HttpSecurity#authorizeHttpRequests instead.
```

Use `permitAll()` inside a chain, as this project does for `/`, `/error` and `/api/public/**`. The request then still gets the headers and the anonymous user, and only the access decision is "yes".

> **CSRF is still on in the API chain**
>
> Both chains have a `CsrfFilter`, because `HttpSecurity` adds it by default. All endpoints of this API are GET, so it never gets in the way. Try `curl -i -X POST -u bob:bob-password http://localhost:8080/api/hello`: 403, before the login is even checked, because filter 5 rejects a POST without a token. A stateless API that only accepts credentials in a header often switches CSRF off in its own chain; module 15 explains when that is safe.

> **Checkpoint #7**
>
> **Question.** A developer adds `.securityMatcher("/", "/account", "/login", "/logout", "/error")` to the web chain "to be precise". The application starts. What has changed for `/v3/api-docs`?
>
> **Answer.** It is now unprotected. The path matches neither chain, `FilterChainProxy` finds no filters and lets the request pass: `curl http://localhost:8080/v3/api-docs` answers 200 to anybody. A catch-all last chain is what makes "forgot a path" safe. If you narrow the last chain, add another catch-all chain behind it that denies everything.

## Part 4 · Run and Test

Run the application in Swagger UI, in Docker and in the test suite, and check every row of the behaviour matrix by hand.

## 10. Swagger/OpenAPI Guide

### How to start Swagger

1. Start the application: `./mvnw spring-boot:run`.
2. Open <http://localhost:8080/swagger-ui.html> in a private browser window.
3. Swagger UI is served by the web chain, so the generated **login page** appears, not the browser's Basic dialog of 01.05. Log in as `bob` / `bob-password`.
4. The web chain sends you back to the page you asked for (the request cache), and `/swagger-ui.html` forwards to `/swagger-ui/index.html`.

> *Screenshot placeholder: the generated login page in front of Swagger UI*

### How to authenticate

You are now logged in twice over, or rather, once for each chain you will need:

- **For the web chain:** the session from the login page. It lets the browser load Swagger UI and `/v3/api-docs`.
- **For the API chain:** nothing yet. The API chain ignores the session. Click **Authorize**, enter a user in the *basicAuth* dialog and confirm. Swagger UI then adds the `Authorization` header to every API call.

> *Screenshot placeholder: the Swagger UI header with the description of both chains and the five users*

### How to test endpoints

1. Before using *Authorize*, execute `GET /api/hello`: 401. The browser may open its own Basic dialog, because the answer carries the challenge. Cancel it. This is row 8 of the matrix, seen in the browser.
2. Authorize as `partner` / `partner-password`. Execute `GET /api/partner/report`: 200. Execute `GET /api/user/profile`: 403.
3. Authorize as `bob`. Execute `GET /api/admin/filter-chains`: the two chains, the API chain first, with 13 and 15 filters.
4. Look for `/` and `/account` in the list of operations: they are not there. `@Hidden` keeps the web pages out of the API description.

> *Screenshot placeholder: GET /api/admin/filter-chains as bob, with both chains in the response*

> **Logging out**
>
> Swagger UI's **Logout** button in the *Authorize* dialog removes only the Basic header. To end the web session, open <http://localhost:8080/logout> and confirm: the web chain's logout page invalidates the session and sends you to `/login?logout`.

### Endpoint reference

| Endpoint | Chain and security | Request | Response | Errors |
| --- | --- | --- | --- | --- |
| `GET /` | web, `permitAll()` | none | text | none |
| `GET /account` | web, `authenticated()` | session cookie | text | 302 to `/login` |
| `GET /api/public/whoami` | API, `permitAll()` | optional Basic header | `CallerResponse` | 401 if the header is present and wrong |
| `GET /api/hello` | API, `authenticated()` | Basic header | `MessageResponse` | 401 with challenge |
| `GET /api/user/profile` | API, `hasRole("USER")` | Basic header | `MessageResponse` | 401, 403 |
| `GET /api/partner/report` | API, `hasRole("PARTNER")` | Basic header | `MessageResponse` | 401, 403 |
| `GET /api/admin/report` | API, `hasRole("ADMIN")` | Basic header | `MessageResponse` | 401, 403 |
| `GET /api/admin/users/{username}` | API, `hasRole("ADMIN")` | Basic header | `UserSummaryResponse` | 401, 403, 404 |
| `GET /api/admin/filter-chains` | API, `hasRole("ADMIN")` | Basic header | list of `FilterChainResponse` | 401, 403 |

## 11. Database and H2 Guide

### Database design

This tutorial has **no database**. The users are the five entries of `InMemoryUserDetailsManager`, and the only state on the server is the web chain's session, which lives in the memory of Tomcat.

When users move into a database (02.07), neither chain changes. Both login filters ask the same `UserDetailsService`; only its implementation is replaced.

```mermaid
erDiagram
    USERS ||--o{ AUTHORITIES : has
    USERS {
        varchar username PK "partner"
        varchar password "{bcrypt}$2a$10$xhFo..."
        boolean enabled "true"
    }
    AUTHORITIES {
        varchar username FK
        varchar authority "ROLE_PARTNER"
    }
```

*Figure 11.1 - Preview (02.07): the same users in tables, read by both chains.*

> **Security considerations for the future tables**
>
> Technical accounts such as `partner` should be easy to tell apart from people: a naming rule or a flag, so that a report can list every account that may only use the API chain. Module 11 adds a session table (Spring Session); only the web chain would ever write to it.

### H2 file database

The series uses an H2 file database (`jdbc:h2:file:./database/securitydb`) from the first tutorial that stores data. Tutorial 01.06 stores nothing on disk.

### Configuration (preview)

```properties
spring.datasource.url=jdbc:h2:file:./database/securitydb
spring.datasource.username=sa
spring.datasource.password=
spring.h2.console.enabled=true
spring.h2.console.path=/h2-console
```

### H2 Console

From 02.07 on, the console is a web page served at `/h2-console`. That path is not under `/api/**`, so it belongs to the web chain: the login page protects it. The console uses frames and its own forms, so the web chain will need two small exceptions, shown in 02.07:

```java
.requestMatchers("/h2-console/**").hasRole("ADMIN")
.csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**"))
.headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
```

Some projects give the console a chain of its own, so that these exceptions do not weaken the rest of the web chain. That is the same pattern as this tutorial: a separate mechanism, a separate chain.

> *Screenshot placeholder: H2 console with the USERS table (from tutorial 02.07 on)*

### Useful queries (from 02.07 on)

```text
-- Accounts that only have the partner role
SELECT username FROM authorities GROUP BY username
HAVING COUNT(*) = 1 AND MAX(authority) = 'ROLE_PARTNER';
```

### Inspecting data

In this tutorial, inspect the store through `GET /api/admin/users/{username}` as bob, and the chains through `GET /api/admin/filter-chains`.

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
    image: tutorial-01-06-security-filter-chain
    container_name: tutorial-01-06-security-filter-chain
    ports:
      - "8080:8080"
    # No environment variables for the users: they are defined in code (UserConfig), as BCrypt hashes.
    # Both chains send passwords over the wire (Basic header, login form): in production, put TLS in front.
```

### Environment variables

None. `SPRING_SECURITY_USER_NAME` and `SPRING_SECURITY_USER_PASSWORD` would be ignored, because the application declares its own `UserDetailsService` (`SpringBootBacksOffTests`).

### Running locally

```bash
./mvnw package               # Windows: mvnw.cmd package
docker compose up --build
curl -i http://localhost:8080/account                                   # 302 /login
curl -u partner:partner-password http://localhost:8080/api/partner/report  # 200
docker compose down
```

### Sessions and several containers

The API chain is stateless, so any number of containers can answer API requests. The web chain keeps sessions in the memory of one container. With two containers behind a load balancer, a browser whose second request reaches the other container is logged out. Either the load balancer keeps each browser on one container (sticky sessions), or the sessions move to a shared store (Spring Session, module 11). Only the web chain is affected.

### Verify the container

```bash
curl -si http://localhost:8080/api/hello | grep -iE "www-authenticate|set-cookie"
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
curl -si http://localhost:8080/account | grep -iE "location|set-cookie"
Set-Cookie: JSESSIONID=...; Path=/; HttpOnly
Location: /login
```

One answer per chain: the challenge without a cookie, and the redirect with one.

## 13. Testing Guide

63 tests in seven classes. Run them with `./mvnw test`.

### Security tests: FilterChainTests

The new class, 12 tests about the chains themselves.

| Test | What it proves |
| --- | --- |
| `thereAreTwoChainsAndTheApiChainComesFirst` | Two chains; the first matches `/api/**`, the second any request. |
| `theApiChainHasHttpBasicButNoFormLogin` | The filter list of chain 1. |
| `theWebChainHasFormLoginButNoHttpBasic` | The filter list of chain 2. |
| `bobCanListTheChains`, `aliceMayNotListTheChains` | The endpoint of Step 2 and its rule. |
| `apiRequestsGetTheChallengeEvenFromABrowser` | `Accept: text/html` on `/api/hello`: 401 with the challenge. |
| `webPagesRedirectToTheLoginPage` | `/account`: 302 to `/login`, no challenge. |
| `theHomePageIsPublic` | `/`: 200 with the welcome text. |
| `theWebChainIgnoresHttpBasic` | alice's Basic header on `/account`: still 302. |
| `aFormLoginOpensTheAccountPage` | The real login page, the CSRF token, the session: "Your account, alice." |
| `theApiIgnoresTheWebSession` | The same session on `/api/hello`: 401. |
| `onlyTheWebChainCreatesSessions` | Anonymous `/account` creates a session; anonymous `/api/hello` does not. |

```java
@Test
void onlyTheWebChainCreatesSessions() throws Exception {
    MvcResult web = mockMvc.perform(get("/account")).andExpect(status().isFound()).andReturn();
    MvcResult api = mockMvc.perform(get("/api/hello")).andExpect(status().isUnauthorized()).andReturn();

    assertThat(web.getRequest().getSession(false)).isNotNull();
    assertThat(api.getRequest().getSession(false)).isNull();
}
```

### Security tests: HttpBasicHeaderTests, SecurityEventsTests, RealServerStatusCodeTests

The 13 header tests and 6 event tests of 01.05 run unchanged. They now prove something new: putting the API into a chain of its own changed nothing about how it speaks HTTP Basic. `RealServerStatusCodeTests` gains `webPagesRedirectToTheLoginPageOnTheRealServer`: on a real Tomcat, `/account` answers 302 with a `Location` ending in `/login` and a `JSESSIONID` cookie.

### Integration tests: AccessMatrixTests, StoredUsersTests, SpringBootBacksOffTests

`AccessMatrixTests` grows to 20 tests with the four partner rows. `StoredUsersTests` (5) checks that all five users are stored as BCrypt hashes and that the partner has only `ROLE_PARTNER`. `SpringBootBacksOffTests` (2) is unchanged.

### Behaviour matrix coverage

| Row | Test |
| --- | --- |
| 1 | `theHomePageIsPublic` |
| 2 | `webPagesRedirectToTheLoginPage`, `onlyTheWebChainCreatesSessions`, `webPagesRedirectToTheLoginPageOnTheRealServer` |
| 3 | `anonymousCallerGetsTheChallengeWithOurRealm`, `anonymousCallerGetsTheChallengeAndNoCookie` |
| 4 | `apiRequestsGetTheChallengeEvenFromABrowser` |
| 5 | `theWebChainIgnoresHttpBasic` |
| 6, 7 | `aFormLoginOpensTheAccountPage` |
| 8 | `theApiIgnoresTheWebSession` |
| 9 | Manual: `curl -b jar.txt .../api/public/whoami` (Step 7) |
| 10 | `partnerReadsThePartnerReport` |
| 11 | `partnerMayNotReadUserPages` |
| 12 | `bobIsNoPartner` |
| 13 | `bobCanListTheChains`, `thereAreTwoChainsAndTheApiChainComesFirst` |
| 14 | `aliceMayNotListTheChains` |
| 15 | Manual: `curl -i .../swagger-ui.html` (Exercise 5 turns it into a test) |
| 16 | Manual: `curl -i .../nothing` and `curl -i -u bob:bob-password .../api/nothing` |
| 17 | Manual: Step 6 (and the removed matcher of Step 10) |

### Manual tests with curl and Swagger

Step 7 shows the complete form login with curl and a cookie jar. Add `-v` to any command to see which cookie and which header were sent.

### Manual tests with Postman

Import `postman/collection.json` and `postman/environment.json` and select *Tutorial 01.06 - Local*. The environment holds the five users. The requests that expect a redirect have *Automatically follow redirects* switched off, so that the test sees the 302 itself.

| # | Request | Expected |
| --- | --- | --- |
| 1 | `GET /` | 200, web chain |
| 2 | `GET /account` without login | 302 to `/login` |
| 3 | `GET /api/hello` without credentials | 401, challenge, no cookie |
| 4 | `GET /api/hello` with `Accept: text/html` | 401, no `Location` |
| 5 | `GET /account` with alice's Basic header | 302: the web chain ignores Basic |
| 6 | `GET /api/hello` as alice | 200, no cookie |
| 7 | `GET /api/partner/report` as partner | 200 |
| 8 | `GET /api/user/profile` as partner | 403, no challenge |
| 9 | `GET /api/partner/report` as bob | 403 |
| 10 | `GET /api/admin/filter-chains` as bob | 200, two chains, API first |

> **Postman and cookies, again**
>
> After request 2, Postman's cookie jar holds a `JSESSIONID` for `localhost`, created by the web chain's request cache. Postman sends it with every later request, including the API requests. They still pass their tests: the API chain never reads it. That is row 8 of the matrix, for free.

## Part 5 · Produce

From a working tutorial to a production service: the mistakes teams make with several chains, what to watch in production, and how to explain it in an interview.

## 14. Common Mistakes

### 1 · The catch-all chain first

> **❌ Wrong approach**
>
> ```java
@Bean @Order(1) SecurityFilterChain webSecurityFilterChain(HttpSecurity http) { ... }   // any request
@Bean @Order(2) SecurityFilterChain apiSecurityFilterChain(HttpSecurity http) { ... }   // /api/**
```

**Why it happens.** The web chain was there first and kept its number. **Risk.** The API chain can never be reached. Spring Security refuses to start with `UnreachableFilterChainException`, which is the good case; without that check, the API would silently get form login.

> **✅ Correct approach**
>
> Specific chains first, the chain without `securityMatcher` last. Number with gaps (10, 20, 100) so that later chains fit in between.

**Verification.** `thereAreTwoChainsAndTheApiChainComesFirst`; the two `Will secure` lines at startup, in the right order.

### 2 · No catch-all chain

> **❌ Wrong approach**
>
> ```java
http.securityMatcher("/", "/account", "/login", "/logout", "/error")   // on the last chain
```

**Why it happens.** It looks more precise. **Risk.** Every path missing from the list matches no chain and gets no security at all: `/v3/api-docs`, Swagger UI, every new controller. The application starts without a warning (Checkpoint #7).

> **✅ Correct approach**
>
> Keep the last chain without a matcher. If it must be narrow, add one more chain at the end that matches any request and denies it: `.authorizeHttpRequests(auth -> auth.anyRequest().denyAll())`.

**Verification.** Row 16: an unknown path is redirected to the login page, not answered with 200 or 404.

### 3 · Overlapping chains in the wrong order

> **❌ Wrong approach**
>
> ```java
@Bean @Order(1) ... securityMatcher("/api/**")         // Basic
@Bean @Order(2) ... securityMatcher("/api/admin/**")   // meant: stricter rules for admins
```

**Why it happens.** A new chain is added with the next free number. **Risk.** `/api/admin/**` also matches `/api/**`, so the first chain takes those requests and the second chain never runs. Unlike mistake 1, there is no startup error: the validator only checks the "any request" chain and identical matchers.

> **✅ Correct approach**
>
> Order from the narrowest matcher to the widest. Better still, ask whether the admin paths need a different *mechanism* at all; if not, a rule in the existing chain is enough (Checkpoint #6).

**Verification.** Exercise 2; the TRACE log shows which chain matched.

### 4 · A rule in the wrong chain

> **❌ Wrong approach**
>
> ```java
// in the web chain
.requestMatchers("/api/partner/**").hasRole("PARTNER")
```

**Why it happens.** The web chain has no matcher, so it "looks like" the place for everything. **Risk.** The rule is dead code: `/api/partner/**` never reaches the web chain. In the API chain the path then falls through to `anyRequest().authenticated()`, and every logged-in user can read the partner's report.

> **✅ Correct approach**
>
> Put each rule into the chain whose `securityMatcher` covers its path. Every `requestMatchers` pattern should be inside the chain's `securityMatcher`.

**Verification.** `bobIsNoPartner`: bob gets 403 on the partner report.

### 5 · Forgetting /error in the web chain

> **❌ Wrong approach**
>
> The `/error` rule moves to the API chain, or is dropped when the chains are split.

**Why it happens.** In 01.05 the rule sat next to the API rules. **Risk.** Error forwards go to the web chain (Chapter 9). An anonymous API caller is denied again on `/error`, and the web chain turns the 401 into a redirect to `/login`: exactly the answer the API was built to avoid.

> **✅ Correct approach**
>
> ```java
.requestMatchers("/error").permitAll()     // in the chain that matches /error
```

**Verification.** Exercise 4; `anonymousCallerGetsTheChallengeAndNoCookie` on the real server.

### 6 · Expecting a login to cross chains

> **❌ Wrong approach**
>
> A JavaScript page, served by the web chain after a form login, calls `/api/hello` with `fetch` and expects the session to work.

**Why it happens.** It is the same browser and the same server. **Risk.** Every call gets 401 with a challenge, and the browser opens its Basic dialog. The team then "fixes" it by removing `STATELESS` from the API chain, which makes the API accept the cookie, and with it cross-site requests.

> **✅ Correct approach**
>
> Decide per path who the client is. Calls from the web pages to the shop's own backend can go to paths served by the web chain, with CSRF protection. The API for programs stays stateless (module 15, module 03).

**Verification.** `theApiIgnoresTheWebSession`.

### 7 · Using web.ignoring() for public pages

> **❌ Wrong approach**
>
> ```java
@Bean
WebSecurityCustomizer ignoreHome() {
    return web -> web.ignoring().requestMatchers("/", "/account");
}
```

**Why it happens.** It looks like a short way to say "public". **Risk.** The paths get a chain with no filters: no security headers, no CSRF, no security context. `/account` then has no `Principal` and fails with an error. Spring Security warns at startup.

> **✅ Correct approach**
>
> ```java
.requestMatchers("/").permitAll()
```

**Verification.** No "You are asking Spring Security to ignore" warning in the startup log; `theHomePageIsPublic`.

## 15. Production Considerations

### Scalability

The two chains scale differently. The API chain is stateless: add containers and every one can answer. The web chain keeps sessions in memory: it needs sticky sessions or a shared session store (module 11). Splitting the chains makes this visible; it is often a reason to run the web front-end and the API as separate deployments later.

### Performance

Choosing a chain costs one matcher check per chain, which is negligible. The real cost is inside the chain: the API chain pays a BCrypt check per request (01.05), the web chain one per login. Put frequently called, cheap paths early and keep the number of chains small, mainly for readability.

### Monitoring

Count 401 answers from the API chain and 302-to-`/login` answers from the web chain separately. A rise in redirects on API paths means a request landed in the wrong chain, which usually points to a configuration change.

### Logging

Log the two `Will secure` lines at startup in every environment. They are short, they list each chain's matcher and filters, and they answer "what was the security configuration of this release?" months later. Keep `TRACE` for debugging only: it logs every filter of every request.

### Observability

Spring Security's observations name the chain and each filter (module 29). With two chains you can see in a trace which chain handled a slow request and how much time its filters took.

### Security risks

- **Gaps.** Paths that match no chain are not protected. Keep a catch-all last chain.
- **Shadowed chains.** A wide chain in front of a narrow one silently disables the narrow one.
- **Different defaults per chain.** CSRF, headers and session policy are set per chain. A setting you add to one chain, for example a stricter Content Security Policy, does not exist in the other.
- **Shared cookies.** The web chain's session cookie is sent to API paths too. That is harmless only as long as the API chain never reads the session.

### Best practices

- One chain per login mechanism, not per permission.
- Narrow chains first, one catch-all chain last.
- Descriptive bean names; they appear in logs and startup errors.
- Rules only for paths inside the chain's matcher.
- A test that checks the number, order and matchers of the chains.
- `permitAll()` instead of `web.ignoring()`.

### Containerization and cloud deployment

A load balancer or ingress often routes by path as well. Keep its routes and the chains' matchers aligned: if the ingress sends `/api/**` to one service and everything else to another, each service may later need only one chain. Health checks should use a path in the API chain or a dedicated public path, never a web page that redirects to `/login`.

### Configuration and secrets

The partner's password belongs in the partner's secret store, and its hash in the user store. Nothing about the chains is secret, but the filter list is useful to an attacker: protect endpoints such as `/api/admin/filter-chains` or leave them out of production builds.

### Maintenance and upgrades

Default filters change between Spring Security versions; 01.05 and 01.06 already show `SessionManagementFilter` appearing only in some chains. Compare the `Will secure` lines before and after every upgrade. A chain test that checks for the important filters (`BasicAuthenticationFilter` in the API chain, `UsernamePasswordAuthenticationFilter` in the web chain) turns a surprise into a failing build.

## 16. Interview Preparation

### Beginner questions

**1. What is a SecurityFilterChain?**

**Short answer:** A request matcher plus an ordered list of security filters.

**Detailed explanation:** You build one with `HttpSecurity` in a `@Bean` method. The matcher decides whether the chain is responsible for a request; the filters do the work: login, session, CSRF, authorization.

**Real-world context:** Every Spring Security application has at least one; Spring Boot creates a default one if you declare none.

**2. Can an application have more than one SecurityFilterChain?**

**Short answer:** Yes, and `FilterChainProxy` uses the first one that matches each request.

**Detailed explanation:** Each chain gets a `securityMatcher` and an `@Order`. Only the chosen chain's filters run for a request; the others are not consulted.

**Real-world context:** A web site with form login and an API with Basic or tokens in the same application.

**3. What is the difference between securityMatcher and requestMatchers?**

**Short answer:** `securityMatcher` selects the chain; `requestMatchers` selects a rule inside the chain.

**Detailed explanation:** `FilterChainProxy` asks `securityMatcher` before any filter runs. `AuthorizationFilter` asks the `requestMatchers` of `authorizeHttpRequests` at the end of the chosen chain.

**Real-world context:** A rule whose path is outside the chain's matcher is a common, silent bug.

### Intermediate questions

**4. Why must the chain without a securityMatcher be ordered last?**

**Short answer:** It matches every request, so every chain after it would be unreachable.

**Detailed explanation:** `WebSecurityFilterChainValidator` checks this at startup and throws `UnreachableFilterChainException`, naming both chains.

**Real-world context:** The most common startup error after adding a second chain.

**5. What happens to a request that matches no chain?**

**Short answer:** It passes through `FilterChainProxy` without any security filter.

**Detailed explanation:** No authentication, no authorization, no security headers. The application answers as if Spring Security were not there. A catch-all last chain prevents this.

**Real-world context:** API documentation and new controllers are typical victims of such gaps.

**6. A user logs in through a form. Why is the user anonymous on the API?**

**Short answer:** The API chain is stateless and never reads the session.

**Detailed explanation:** Each chain has its own `SecurityContextRepository`. The web chain's uses the session; the API chain's keeps the context only for the request. The cookie arrives, but no filter of the API chain looks at it.

**Real-world context:** This separation is what protects the API from cross-site requests that ride on the browser's cookie.

### Senior questions

**7. When is a second chain the right tool, and when is it not?**

**Short answer:** When a group of paths needs a different mechanism, not just different permissions.

**Detailed explanation:** Different login, entry point, session policy, CSRF or header setup: a new chain. Different roles for different paths with the same mechanism: rules in one chain. Every chain adds configuration that must be kept consistent.

**Real-world context:** Many applications end up with three chains: API, web pages, and management endpoints.

**8. Which chain handles the error page of an API request, and why does it matter?**

**Short answer:** The chain that matches `/error`, usually the web chain.

**Detailed explanation:** `sendError` forwards to `/error`, and `FilterChainProxy` chooses a chain again. If that chain denies the anonymous forward, it answers with its own entry point, for example a redirect to the login page instead of the API's 401.

**Real-world context:** "Our API sometimes returns the login page" is often this bug.

**9. What is the difference between web.ignoring() and permitAll()?**

**Short answer:** `ignoring()` removes all security filters; `permitAll()` keeps them and only allows access.

**Detailed explanation:** `ignoring()` creates a chain with no filters at the front. The response gets no security headers, and the request has no security context. Spring Security logs a warning and recommends `permitAll()`.

**Real-world context:** Older guides used `ignoring()` for static resources; today `permitAll()` is the recommendation.

### Architect questions

**10. Would you keep the web pages and the API in one application with two chains, or split them?**

**Short answer:** Two chains are a good start; split when the scaling or release needs differ.

**Detailed explanation:** Two chains keep one deployment and one user store, and make the boundary explicit in code. When the stateless API needs many more instances than the stateful web front-end, or the teams release independently, the boundary is already drawn: each part becomes a service with one chain.

**Real-world context:** Many monoliths are split along exactly the paths their security chains already separate.

**11. How do you keep several chains reviewable as an application grows?**

**Short answer:** Few chains, clear names, tests for order and filters, and the startup log in every release.

**Detailed explanation:** Document each chain's purpose next to its bean method. Test the number, order and matchers of the chains and the presence of each chain's login filter. Keep the `Will secure` lines in the logs, and review changes to `SecurityConfig` like changes to a firewall.

**Real-world context:** Security reviews start with "show me your filter chains"; a team that can answer with one endpoint and one test class is in good shape.

## Part 6 · Practice

Change, break and extend the application, then look back at what was learned and ahead to the next tutorial.

## 17. Hands-On Exercises

Each exercise starts from the finished project. Run `./mvnw test` before and after; undo the changes of an exercise before starting the next one.

#### Exercise 1 · Both chains match everything (Break)

**Goal.** See the startup check from a second angle.

**Hints.** Comment out `.securityMatcher("/api/**")` in the API chain and start the application. Read the first lines of the exception.

**Expected result.** `UnreachableFilterChainException: A filter chain that matches any request [... 'apiSecurityFilterChain' ...] has already been configured`. This time the API chain is the "any request" chain, and the web chain is the unreachable one.

#### Exercise 2 · A shadowed chain (Explore)

**Goal.** Find out what the startup check does *not* catch.

**Hints.** Add a third chain with `@Order(2)`, `securityMatcher("/api/admin/**")`, `httpBasic(Customizer.withDefaults())` and `anyRequest().denyAll()`. Change the web chain to `@Order(3)`. Start the application and call `/api/admin/report` as bob, then `/api/admin/filter-chains`.

**Expected result.** The application starts. bob gets 200, not 403: the API chain matches first, and the deny-all chain never runs. The endpoint lists three chains, the new one in position 2. Swap the numbers of the two API chains and bob gets 403.

#### Exercise 3 · Leave a gap (Break)

**Goal.** See an unprotected path with your own eyes.

**Hints.** Give the web chain `.securityMatcher("/", "/account", "/login", "/logout", "/error")`. Start the application and call `/v3/api-docs`, `/nothing` and `/account` without credentials.

**Expected result.** `/v3/api-docs`: 200, the whole API description, for anybody. `/nothing`: 404 instead of a redirect. `/account`: still 302. Then add a fourth chain without matcher that denies everything, and the gap is closed again.

#### Exercise 4 · Lose the error page (Break)

**Goal.** See which chain handles the forward to `/error`.

**Hints.** Remove `.requestMatchers("/error").permitAll()` from the web chain. Call `curl -i http://localhost:8080/api/hello` and `curl -i -u alice:alice-password http://localhost:8080/api/admin/report`. Run the tests.

**Expected result.** The anonymous call now gets `302` with `Location: /login;jsessionid=...`, an empty body, and still the `WWW-Authenticate` header the API chain had written. alice's 403 keeps its JSON body, because on the forward she is still logged in for that request. Several tests fail, among them `anonymousCallerGetsTheChallengeAndNoCookie`.

#### Exercise 5 · Pin row 15 with a test (Extend)

**Goal.** Make sure Swagger UI never leaves the web chain.

**Hints.** In `FilterChainTests`, send `GET /swagger-ui.html` and `GET /v3/api-docs` without a login and expect a redirect to `/login`. Then log in with the `formLogin` helper and expect `/v3/api-docs` to answer 200.

**Expected result.** Three green assertions. Exercise 3's gap makes the first two fail.

#### Exercise 6 · CSRF in the API chain (Modify)

**Goal.** Understand what each chain's defaults include.

**Hints.** Call `curl -i -X POST -u bob:bob-password http://localhost:8080/api/hello`. Then add `.csrf(csrf -> csrf.disable())` to the API chain only, and call it again. Compare the filter counts in `/api/admin/filter-chains`.

**Expected result.** Before: 403, from `CsrfFilter`, before the login is even checked. After: 405 with `Allow: GET`, from Spring MVC, because the endpoint has no POST mapping. The API chain has 12 filters, the web chain still 15 and still requires the token on `POST /login`.

#### Exercise 7 · Follow a request in the log (Explore)

**Goal.** Read `FilterChainProxy`'s decisions.

**Hints.** Uncomment the `TRACE` line. Send `/api/hello`, `/account` and `/error`. For each, count the `Trying to match` lines and find the `(n/13)` or `(n/15)` numbers.

**Expected result.** `/api/hello`: one try, 13 filters. `/account` and `/error`: two tries, 15 filters. For `/api/hello` without credentials a second block follows: two tries again and `Securing GET /error` with the 15 filters of the web chain. That is the forward of Chapter 9.

### Solutions

#### Exercise 2

```java
@Bean
@Order(2)
SecurityFilterChain adminSecurityFilterChain(HttpSecurity http) throws Exception {
    http.securityMatcher("/api/admin/**")
        .authorizeHttpRequests(auth -> auth.anyRequest().denyAll())
        .httpBasic(Customizer.withDefaults());
    return http.build();
}
```

With `@Order(2)` this chain sits behind `/api/**`, which already matches every admin path. The validator only compares chains with the "any request" matcher and identical matchers, so nothing warns you. Give it `@Order(1)` and the API chain `@Order(2)`: now bob gets 403 on every admin path, because the narrower chain is asked first.

#### Exercise 3

```java
@Bean
@Order(100)
SecurityFilterChain denyEverythingElse(HttpSecurity http) throws Exception {
    http.authorizeHttpRequests(auth -> auth.anyRequest().denyAll());
    return http.build();
}
```

With a narrow web chain, this last chain catches every path the others do not list. An anonymous request then gets 403 instead of an unprotected answer.

#### Exercise 5

```java
@Test
void swaggerUiIsServedByTheWebChain() throws Exception {
    mockMvc.perform(get("/swagger-ui.html"))
            .andExpect(status().isFound())
            .andExpect(redirectedUrl("/login"));
    mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isFound())
            .andExpect(redirectedUrl("/login"));

    MockHttpSession session = formLogin("bob", "bob-password");
    mockMvc.perform(get("/v3/api-docs").session(session))
            .andExpect(status().isOk());
}
```

#### Exercise 6

```text
.httpBasic(basic -> basic.realmName(REALM))
.csrf(csrf -> csrf.disable())                  // API chain only
.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
```

Switching CSRF off is reasonable for a chain that takes credentials only from a header and never from a cookie: a foreign web site cannot make the browser add a Basic header the user did not type for this realm. Browsers do resend cached Basic credentials, though, so module 15 looks at this case in detail before recommending it.

## 18. Summary

### Back to the bookshop

The partner's script runs every night with its own account, reads only the partner report and still never receives a cookie. Customers log in through a real login page, stay logged in, and see their account page. Swagger UI sits behind the same login page, and testers authorize API calls in Swagger as before. Two security setups share one application, and neither can disturb the other: the path decides the chain, and the chain decides everything else.

### What was learned

`FilterChainProxy` holds a list of `SecurityFilterChain`s, sorted by `@Order`, and uses the first one whose `securityMatcher` matches the request. Only that chain's filters run. `securityMatcher` selects the chain; `requestMatchers` select a rule inside it. A chain without a matcher takes any request, must be the last one, and closes the gaps; Spring Security refuses to start if such a chain is followed by another. Each chain has its own login mechanism, entry point, session policy and CSRF setup, so a session from the web chain means nothing to the stateless API chain. Forwards to `/error` choose a chain again.

### Key takeaways

- One request, one chain: the first that matches.
- A new chain for a new mechanism; a new rule for a new permission.
- Narrow chains first, one catch-all chain last.
- A path that matches no chain is not protected.
- Rules belong in the chain whose matcher covers their path.
- Logins do not cross chains; the session is read only by chains that use it.
- `/error` needs `permitAll()` in the chain that matches it.
- Look at the chains: `Will secure` at startup, `TRACE` per request, or an admin endpoint.

### Important classes

`SecurityFilterChain`, `DefaultSecurityFilterChain`, `FilterChainProxy`, `DelegatingFilterProxy`, `HttpSecurity`, `WebSecurity`, `WebSecurityFilterChainValidator`, `UnreachableFilterChainException`, `RequestMatcher`, `PathPatternRequestMatcher`, `AnyRequestMatcher`, `VirtualFilterChain`.

### Important annotations

`@Configuration`, `@Bean`, `@Order`, `@Hidden`, `@SecurityScheme`, `@SecurityRequirement`, `@SpringBootTest`, `@AutoConfigureMockMvc`, `@LocalServerPort`.

### Important design patterns

- **Chain of responsibility, twice:** the list of chains, of which one takes the request, and the filters inside it, each acting or passing on.
- **Proxy:** `DelegatingFilterProxy` and `FilterChainProxy` stand between the servlet container and the real filters.
- **Builder:** one `HttpSecurity` per chain, one `WebSecurity` for the proxy.
- **Specification:** `RequestMatcher` objects describe which requests a chain or a rule applies to.

## 19. Further Reading

### Official Spring documentation

- Servlet architecture (DelegatingFilterProxy, FilterChainProxy, SecurityFilterChain): [docs.spring.io/spring-security/reference/servlet/architecture.html](https://docs.spring.io/spring-security/reference/servlet/architecture.html)
- Java configuration, multiple HttpSecurity instances: [docs.spring.io/spring-security/reference/servlet/configuration/java.html](https://docs.spring.io/spring-security/reference/servlet/configuration/java.html)
- Authorize HTTP requests (requestMatchers, dispatcher types): [docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html](https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html)
- Form login: [docs.spring.io/spring-security/reference/servlet/authentication/passwords/form.html](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/form.html)

### OWASP references

- OWASP Authentication Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html)
- OWASP Session Management Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html)
- OWASP Cross-Site Request Forgery Prevention Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html)

### Standards

- Jakarta Servlet specification: filters, filter chains and dispatcher types (REQUEST, FORWARD, ERROR)
- RFC 9110 - HTTP Semantics, sections 15.4.3 (302), 15.5.2 (401), 15.5.4 (403)
- RFC 6265 - HTTP State Management Mechanism (cookies)
- RFC 7617 - The 'Basic' HTTP Authentication Scheme

### In this series

01.01 Default Security · 01.05 HTTP Basic · 01.07 AuthenticationManager · 01.08 Custom Filters · 01.12 AuthenticationEntryPoint · 01.14 Testing · Module 03 JWT · Module 07 Filters · Module 11 Sessions · Module 15 CSRF · Module 23 Security Headers · Module 29 Observability

## 20. Next Tutorial

### 01.07 AuthenticationManager

This tutorial has two login filters, `BasicAuthenticationFilter` in one chain and `UsernamePasswordAuthenticationFilter` in the other. They read the credentials in different ways, but both hand them to the same object, and both accept the same five users.

Tutorial 01.07 opens that object: `AuthenticationManager`, its standard implementation `ProviderManager`, the `AuthenticationProvider`s behind it, and how Spring Boot wires one of them from our `UserDetailsService` and `PasswordEncoder`. It also shows how a chain can get an `AuthenticationManager` of its own.

```mermaid
flowchart TB
    A["01.01 Default Security"] --> B["01.02 Authentication vs Authorization"] --> C["01.03 InMemoryUserDetailsManager"] --> D["01.04 PasswordEncoder"] --> E["01.05 HTTP Basic"] --> F["01.06 SecurityFilterChain"] --> G["01.07 AuthenticationManager"]
    style F fill:#5fa035,color:#fff
    style G fill:#eef3ef,stroke:#5fa035,stroke-width:3px
```

*Figure 20.1 - The road ahead in module 01.*

> **A problem this project cannot handle yet**
>
> The partner should log in to the API only, never through the login page, and customers should never log in to the API with Basic. Today both chains accept all five users, because they share one `AuthenticationManager`. 01.07 shows how each chain can get its own.

## Appendix A: Annotation Reference

Every annotation used in this tutorial. The chains themselves are code; two annotations decide their order and their visibility.

#### @Order

- **Purpose:** Gives a bean a position when Spring collects beans of one type into a sorted list.
- **Lifecycle:** Read at startup when `WebSecurity` collects the `SecurityFilterChain` beans; lower values come first.
- **Example:** `@Order(1)` on `apiSecurityFilterChain`, `@Order(2)` on `webSecurityFilterChain`.
- **Common mistake:** Putting it on the configuration class instead of the bean method, or giving two chains the same value.
- **Related:** `Ordered`, `@Priority`.

#### @SpringBootApplication

- **Purpose:** Component scanning plus auto-configuration.
- **Lifecycle:** Processed at startup; our `SecurityFilterChain` beans make Spring Boot's default chain step back.
- **Example:** `FilterChainApplication`.
- **Common mistake:** Placing it in a sub-package so that `config` is not scanned and no chain is found.
- **Related:** `@EnableAutoConfiguration`.

#### @Configuration, @Bean

- **Purpose:** A class that contributes beans; a method whose return value becomes a bean.
- **Lifecycle:** Each chain method is called once at startup with a new `HttpSecurity`.
- **Example:** `SecurityConfig` with two `SecurityFilterChain` methods.
- **Common mistake:** Two chain methods with the same name in different classes; one bean then replaces the other, or startup fails.
- **Related:** `@Order`.

#### @Hidden

- **Purpose:** Keeps a controller or operation out of the OpenAPI document.
- **Lifecycle:** Read by springdoc when `/v3/api-docs` is generated.
- **Example:** `WebController`: the web pages are not part of the API.
- **Common mistake:** Thinking it hides the endpoint from callers. It only hides it from the documentation.
- **Related:** `@Operation(hidden = true)`.

#### @RestController, @RequestMapping, @GetMapping

- **Purpose:** Endpoints returning JSON or, with `produces = TEXT_PLAIN_VALUE`, plain text.
- **Lifecycle:** Called only after the chain of their path let the request through.
- **Example:** `FilterChainController`, `PartnerController`, `WebController`.
- **Common mistake:** Moving a controller to another path without checking which chain the new path belongs to.
- **Related:** `@PathVariable`.

#### @OpenAPIDefinition, @Info, @SecurityScheme, @SecurityRequirement, @Tag, @Operation, @ApiResponse

- **Purpose:** Describe the API for Swagger UI.
- **Lifecycle:** Read by springdoc when the OpenAPI document is generated.
- **Example:** The description explains which chain serves which paths.
- **Common mistake:** Believing these annotations protect anything. Only the chains do.
- **Related:** springdoc-openapi.

#### @SpringBootTest, @AutoConfigureMockMvc, @Autowired, @LocalServerPort, @Test

- **Purpose:** Start the whole application with both chains; inject `MockMvc`, the list of chains or the real port.
- **Lifecycle:** The context is cached and shared between test classes with the same configuration.
- **Example:** `FilterChainTests` injects `List<SecurityFilterChain>` and checks its order.
- **Common mistake:** Using `@WebMvcTest` without importing `SecurityConfig`: the tests then run against Spring Boot's default chain.
- **Related:** `@WebMvcTest`, `@Import`.

## Appendix B: Class Reference

#### SecurityFilterChain

- **Purpose:** The interface of a chain.
- **Methods:** `matches(HttpServletRequest)`, `getFilters()`.
- **Relationships:** Implemented by `DefaultSecurityFilterChain`; held by `FilterChainProxy`.
- **Usage:** The return type of both bean methods.

#### DefaultSecurityFilterChain

- **Purpose:** A `RequestMatcher` and a list of filters.
- **Methods:** `getRequestMatcher()`, `getFilters()`, `matches`.
- **Relationships:** Built by `HttpSecurity.build()`.
- **Usage:** `FilterChainController` reads its matcher.

#### FilterChainProxy

- **Purpose:** Chooses the first matching chain and runs its filters.
- **Methods:** `doFilter`, `getFilters(String url)`, `getFilterChains()`, `setFirewall`.
- **Relationships:** Called by `DelegatingFilterProxy`; built by `WebSecurity`.
- **Usage:** Chapter 9.

#### DelegatingFilterProxy

- **Purpose:** A servlet filter that forwards to a Spring bean.
- **Methods:** `doFilter`, `initDelegate`.
- **Relationships:** Registered by Spring Boot under the name `springSecurityFilterChain`.
- **Usage:** Figure 9.1.

#### HttpSecurity

- **Purpose:** Builder for one chain.
- **Methods:** `securityMatcher`, `authorizeHttpRequests`, `httpBasic`, `formLogin`, `logout`, `sessionManagement`, `csrf`, `build`.
- **Relationships:** A prototype bean: a new instance per chain method.
- **Usage:** `SecurityConfig`.

#### WebSecurity and WebSecurityFilterChainValidator

- **Purpose:** Build `FilterChainProxy` from all chains and check the list.
- **Methods:** `WebSecurity.ignoring()`, `WebSecurity.httpFirewall`; the validator's `validate`.
- **Relationships:** Customized through `WebSecurityCustomizer` beans.
- **Usage:** Row 17; Chapter 9.

#### UnreachableFilterChainException

- **Purpose:** Reports a chain that can never be reached.
- **Methods:** `getFilterChain()`, `getUnreachableFilterChain()`.
- **Relationships:** Thrown by `WebSecurityFilterChainValidator` at startup.
- **Usage:** Step 6; Exercise 1.

#### RequestMatcher, PathPatternRequestMatcher, AnyRequestMatcher

- **Purpose:** Decide whether a request matches a pattern.
- **Methods:** `matches(HttpServletRequest)`, `matcher(HttpServletRequest)`.
- **Relationships:** Used by chains (`securityMatcher`) and by rules (`requestMatchers`).
- **Usage:** `Or [PathPattern [/api/**]]` and `any request` in row 13.
