# 01.09 - Complete App

**Spring Security From Beginner To Architect** · Module 01 Basic Authentication · Step 9 of 9

The last step of module 01, in one tutorial: the SecurityContext and the current user, roles and authorities, the AuthenticationEntryPoint, the AccessDeniedHandler, and testing secured endpoints with spring-security-test. Everything joins into the complete bookshop application.

| Material | Where |
|---|---|
| Full guide (PDF, English) | [docs/tutorial-01-09-guide.pdf](docs/tutorial-01-09-guide.pdf) |
| Full guide (PDF, Turkish) | [docs/tutorial-01-09-guide-tr.pdf](docs/tutorial-01-09-guide-tr.pdf) |
| Postman | [postman/collection.json](postman/collection.json), [postman/environment.json](postman/environment.json) |
| Extra docs | [docs/](docs/) |

Quick start (users `alice` / `alice-password` (USER), `bob` / `bob-password` (USER, ADMIN, REPORT_EXPORT), `dave` / `dave-password` (SUPPORT), `carol` / `carol-password` (disabled), `erin` / `bücher:2026`, `partner` / `partner-password` (PARTNER, API only), `frank` / `frank-password` (locked); API keys `bks_reports_5f1c9a7e2d4b8036` (partner-reports, PARTNER) and `bks_reports_2025a1b2c3d4e5f6` (revoked) in the `X-API-Key` header; the current caller at `GET /api/me`; every 401 and 403 of the API is `application/problem+json`; login page at `/login` for the website):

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

Before any code: the problems, the people involved, and what the finished application does.

## 1. The Story

### Four messages on a Monday morning

The bookshop API has come a long way. Since 01.01 it has learned to tell people apart, to store hashed passwords, to accept HTTP Basic, to run two filter chains, and, in 01.08, to let the partner's script log in with an API key. Logins work. On Monday morning, four messages arrive about everything that happens *after* a login.

**From the partner.** "Your nightly report says 'Partner report: 42 orders shipped yesterday'. We now run two scripts with two keys. Could the report say which client asked for it?" The controller that writes the report has no idea who the caller is.

**From the mobile app team.** "Your API answers 401 in three different ways. Sometimes a JSON object with a `timestamp` and a `path`, sometimes an empty body, and the login endpoint returns `application/problem+json`. A 403 looks like Spring Boot's error page again. We need one shape we can parse."

**From the support team lead.** "Dave starts today. He must read the support tickets, but he is neither a customer nor an administrator. And Bob is the only person allowed to download the order export. Being an administrator is not the reason; it is a permission he was given."

**From quality assurance.** "Your tests build `Authorization` headers by hand and know every password. We want to write 'a caller with the role SUPPORT gets 200' without creating that user first. And we need to test the login form, which needs a CSRF token."

These are the last four topics of module 01: the **current user**, **roles**, **error answers** for 401 and 403, and **testing**. Together they turn the bookshop into a complete application.

### Why the problems exist

Every tutorial so far was about the moment of login: who checks the password, which filter reads which header, which provider understands which credential. The result of a login, an `Authentication` object, was always "put somewhere" and then used by the authorization rules. We never asked where that somewhere is, or how our own code can read it.

The same is true for failures. When a request is refused, a component of Spring Security writes the response. We never chose that component, so each failure path used its own default. And we never had more than two roles, so the difference between a role and an authority never mattered.

> **An everyday analogy**
>
> Think of a conference. At the entrance, the registration desk checks your ID (the login) and hands you a badge (the `Authentication`). From then on nobody asks for your ID again: every room looks at your badge. The badge shows your name and coloured stickers: speaker, staff, press (roles and authorities). Two kinds of people at the doors turn visitors away: the one who says "please go to registration first" because you have no badge (401), and the one who says "this room is for speakers only" because your badge has the wrong sticker (403). Both should say it politely and in the same way at every door. And before the conference opens, the organisers rehearse with fake badges, without sending anybody through registration (tests).

### What happens if we ignore it

- **Static calls everywhere.** Every method that needs the caller copies `SecurityContextHolder.getContext().getAuthentication()`, casts the principal, and breaks the day the principal is an API client instead of a person.
- **Roles that mean permissions.** Without authorities, every new permission becomes a new role, and soon there is a role per endpoint.
- **Error answers that leak.** A 401 that says "account locked" tells an attacker that the account exists and that the password was right. A 403 that says "you need ROLE_ADMIN" describes the security configuration.
- **Clients that cannot parse errors.** Three shapes for one status code means three code paths in every client.
- **Tests that test the wrong thing.** Tests that know real passwords test the password store over and over, and are hard to write for every role.

### Real-world examples

- **"My orders", "my profile", "my tickets".** Almost every endpoint of a real application reads the current user to filter data.
- **Audit fields.** "Created by" and "changed by" columns are filled from the current user (module 29).
- **Support and back-office roles.** Shops, banks and SaaS products all have staff who see some data but not all.
- **Public APIs with problem details.** Many public APIs answer every error as `application/problem+json` (RFC 9457), so client libraries can handle errors in one place.
- **Security regression tests.** A table of "who may call what" that runs on every build and fails when a rule is lost.

### Common use cases

- Reading the caller in a controller with an `Authentication` or `Principal` parameter, or with `@AuthenticationPrincipal`.
- Reading the caller in a service through the `SecurityContextHolder`.
- Combining roles (`hasRole`, `hasAnyRole`) with fine-grained authorities (`hasAuthority`).
- Writing a JSON 401 with an `AuthenticationEntryPoint` and a JSON 403 with an `AccessDeniedHandler`.
- Testing every rule with `@WithMockUser`, and every login method with `httpBasic()` and `formLogin()`.

### When NOT to use what we build here

> **Know the limits**
>
> The `SecurityContextHolder` keeps the context per *thread*. Code that runs on another thread, such as `@Async` methods, a thread pool or a reactive pipeline, does not see it unless you hand it over (module 20 and module 27). Do not read the current user in a scheduled job: there is no user.
>
> Roles and authorities in this tutorial live in the user store and are checked by URL. When permissions depend on the data ("only the owner of this order"), URL rules are not enough: that is method security (module 07) and permission-based authorization (module 06).
>
> The JSON error answers are for an API. A website for people should keep the redirect to the login page and show an error page, as our web chain does.

> **Teaser**
>
> The partner's script and alice both call `GET /api/me`. Spring hands the controller the same kind of object for both. Yet when the controller asks "give me the logged-in `UserDetails`", alice gets her account and the script gets `null`. Why?

## 2. What We Are Building

### Learning objectives

After this tutorial you will be able to:

1. Explain what the `SecurityContext` and the `SecurityContextHolder` are, and why one request's login is visible in every class that request touches.
2. Read the current user in a controller (`Authentication`, `Principal`, `@AuthenticationPrincipal`) and in a service.
3. Explain why the API forgets a login after each request while the browser's login survives in the session.
4. Tell roles from authorities, and choose between `hasRole`, `hasAnyRole` and `hasAuthority`.
5. Write an `AuthenticationEntryPoint` and an `AccessDeniedHandler`, and know which component calls each one.
6. Test secured endpoints with spring-security-test: `@WithMockUser`, `@WithUserDetails`, `httpBasic()`, `formLogin()` and `csrf()`.
7. Describe the complete application of module 01 as one access matrix.

### Actors

| User | Password | Authorities | Purpose |
| --- | --- | --- | --- |
| `alice` | `alice-password` | ROLE_USER | a customer |
| `bob` | `bob-password` | ROLE_USER, ROLE_ADMIN, **REPORT_EXPORT** | the administrator; **new:** the only one allowed to export orders |
| `dave` | `dave-password` | **ROLE_SUPPORT** | **new:** the support team |
| `erin` | `bücher:2026` | ROLE_USER | colon and umlaut in the password (01.05) |
| `partner` | `partner-password` | ROLE_PARTNER | the script's old password account (01.06) |
| `carol` | `carol-password` | ROLE_USER, disabled | a switched-off account (01.03) |
| `frank` | `frank-password` | ROLE_USER, locked | a locked account (01.07) |

| API client | Key | Authorities | State |
| --- | --- | --- | --- |
| `partner-reports` | `bks_reports_5f1c9a7e2d4b8036` | ROLE_PARTNER | active (01.08) |
| `partner-reports-2025` | `bks_reports_2025a1b2c3d4e5f6` | ROLE_PARTNER | revoked (01.08) |

| Other actor | In the story |
| --- | --- |
| The mobile app | Calls the API and must handle 401 and 403 in one place. |
| A browser user | Uses the login form, the account page and the new admin page of the web chain. |
| The QA engineer | Writes the tests of Steps 8 to 10. |

### Endpoints

| Method | Path | Chain | Rule | What is new |
| --- | --- | --- | --- | --- |
| GET | `/api/me` | API | `authenticated()` | **New:** the caller from the SecurityContext |
| GET | `/api/me/account` | API | `authenticated()` | **New:** the stored `UserDetails`, read with `@CurrentUser` |
| GET | `/api/support/tickets` | API | `hasAnyRole("SUPPORT", "ADMIN")` | **New** |
| GET | `/api/reports/export` | API | `hasAuthority("REPORT_EXPORT")` | **New** |
| GET | `/api/partner/report` | API | `hasRole("PARTNER")` | **Changed:** names the caller |
| GET | `/api/public/whoami`, `/api/hello`, `/api/user/profile`, `/api/admin/**` | API | as before | 401 and 403 are now problem+json |
| POST | `/api/auth/login` | API | `permitAll()` | unchanged (01.07) |
| GET | `/admin` | web | `hasRole("ADMIN")` | **New:** shows the web chain's 403 page |
| POST | `/account/newsletter` | web | `authenticated()` | **New:** a form action that needs a CSRF token |
| any | `/access-denied` | web | `permitAll()` | **New:** the page for a 403 |
| GET | `/`, `/account`, `/login`, `/logout` | web | as before | `/account` lists the user's authorities |

### Expected behaviour, in plain words

- `GET /api/me` shows who is calling, with which kind of login, and with which roles. alice is a `User`, the script is a plain `String`.
- The partner report says "Partner report for partner-reports". The service that writes it reads the caller itself.
- dave reads tickets and nothing else. bob exports orders because he holds `REPORT_EXPORT`; another administrator without that authority would get 403.
- Every 401 of the API looks the same: `application/problem+json`, the Basic challenge, and a `detail` that says whether credentials were *missing* or *refused*, never *why* they were refused.
- Every 403 of the API looks the same: `application/problem+json`, without naming the missing role.
- The web chain keeps its browser behaviour: a redirect to `/login`, and an access-denied page for a 403.
- The tests describe every rule without knowing a password, and every login method with real credentials.

### Where this tutorial sits

|  | Tutorial | What it adds |
| --- | --- | --- |
| Previous | 01.08 AuthenticationProvider | A provider of our own for API keys, next to the password provider. |
| **This** | **01.09 Complete App** | **What happens after the login: the current user, roles and authorities, 401 and 403 answers, tests. The end of module 01.** |
| Next | 02.01 Default Login | Module 02, Form Login: the login page for people, in depth. |

> **Six planned steps in one tutorial**
>
> The module plan listed SecurityContext and Current User, Roles, AuthenticationEntryPoint, AccessDeniedHandler, Testing Secured Endpoints and Complete App as separate steps. They all describe the same moment, what happens after a login, so this tutorial teaches them together. Each one has its own step in Chapter 5 and its own section in Chapter 7.

### The reader's view

```mermaid
flowchart TB
    REQ["A request with credentials"] --> LOGIN{"Login accepted?"}
    LOGIN -- "no credentials" --> E1["401 problem+json<br/>Authentication is required"]
    LOGIN -- "wrong credentials" --> E2["401 problem+json<br/>The credentials were refused"]
    LOGIN -- "yes" --> BADGE["The caller is known:<br/>name, roles, authorities"]
    BADGE --> RULE{"Does the rule<br/>allow this caller?"}
    RULE -- "no" --> E3["403 problem+json<br/>You are not allowed"]
    RULE -- "yes" --> CODE["Controller and services<br/>read the caller: GET /api/me"]
```

*Figure 2.1 - Reader perspective. After the login, the caller is known everywhere; every refusal has one shape.*

The reader sees three possible refusals and one success. The success path is new: our code reads the caller. The refusal paths are not new, but their answers now look the same.

### High-level architecture

```mermaid
flowchart TB
    CLIENTS["Apps, scripts, curl"] --> API["API chain /api/**<br/>API key or HTTP Basic, stateless"]
    BROWSER["Browser"] --> WEB["Web chain<br/>form login, session"]
    TESTS["Tests<br/>spring-security-test"] -.-> API
    TESTS -.-> WEB
    API --> CTX["SecurityContext of the request<br/>name, principal, authorities"]
    WEB --> CTX
    CTX --> RULES{"URL rules<br/>hasRole, hasAnyRole, hasAuthority"}
    RULES -- "allowed" --> CTRL["Controllers and services<br/>read the current user"]
    RULES -- "not authenticated" --> E401["401<br/>API: problem+json<br/>web: redirect to /login"]
    RULES -- "not allowed" --> E403["403<br/>API: problem+json<br/>web: access-denied page"]
```

*Figure 2.2 - Architecture. Two chains, one SecurityContext per request, and an answer for every refusal.*

Everything from 01.01 to 01.08 is inside the two chain boxes. This tutorial adds what is below them: the context, the rules, the code that reads the caller, and the two error answers, which differ per chain. The tests on the dotted lines drive both chains.

## 3. See the Final Result First

This is what the finished application does. You will run the same commands in Chapter 5; for now, read the answers.

### Who am I?

```bash
curl -u alice:alice-password http://localhost:8080/api/me
{"name":"alice","authenticationType":"UsernamePasswordAuthenticationToken",
 "principalType":"User","roles":["USER"],"authorities":["FACTOR_PASSWORD","ROLE_USER"]}

curl -H "X-API-Key: bks_reports_5f1c9a7e2d4b8036" http://localhost:8080/api/me
{"name":"partner-reports","authenticationType":"ApiKeyAuthenticationToken",
 "principalType":"String","roles":["PARTNER"],"authorities":["ROLE_PARTNER"]}

# The stored account: only people have one
curl -u bob:bob-password http://localhost:8080/api/me/account
{"username":"bob","authorities":["REPORT_EXPORT","ROLE_ADMIN","ROLE_USER"],
 "enabled":true,"accountNonLocked":true}

curl -H "X-API-Key: bks_reports_5f1c9a7e2d4b8036" http://localhost:8080/api/me/account
{"detail":"The caller is an API client and has no user account.","status":404,"title":"Not Found"}
```

The same endpoint shows two different principals, a `User` and a `String`. That is the answer to the teaser: `/api/me/account` asks for a `UserDetails`, and a `String` is not one.

### The report knows the caller

```bash
curl -H "X-API-Key: bks_reports_5f1c9a7e2d4b8036" http://localhost:8080/api/partner/report
{"message":"Partner report for partner-reports: 42 orders shipped yesterday."}
```

### Roles and an authority

```bash
curl -u dave:dave-password http://localhost:8080/api/support/tickets
{"message":"3 open tickets, listed for dave."}

curl -u bob:bob-password http://localhost:8080/api/reports/export
{"message":"Order export for bob: 42 orders, CSV ready."}

curl -i -u dave:dave-password http://localhost:8080/api/admin/report
HTTP/1.1 403
Content-Type: application/problem+json;charset=UTF-8

{"type":"about:blank","title":"Forbidden","status":403,
 "detail":"You are not allowed to access this resource.","instance":"/api/admin/report"}
```

### Every 401 looks the same

```bash
# Nobody logged in
curl -i http://localhost:8080/api/hello
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
Content-Type: application/problem+json;charset=UTF-8

{"type":"about:blank","title":"Unauthorized","status":401,
 "detail":"Authentication is required. Send an HTTP Basic header or an X-API-Key header.",
 "instance":"/api/hello"}

# Wrong password, locked account, revoked key: the same answer
curl -i -u frank:frank-password http://localhost:8080/api/hello
curl -i -H "X-API-Key: bks_reports_2025a1b2c3d4e5f6" http://localhost:8080/api/hello
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
Content-Type: application/problem+json;charset=UTF-8

{"type":"about:blank","title":"Unauthorized","status":401,
 "detail":"The credentials were refused.","instance":"/api/hello"}
```

Only the log knows the reason:

```text
AUTHENTICATION failure: user=frank reason=LockedException
AUTHENTICATION failure: user=bks_...e5f6 reason=DisabledException
```

Compare this with 01.08, where the same three requests produced Spring Boot's error JSON, an empty body, and an empty body again.

### The browser keeps its pages

```bash
# Not logged in: the web chain redirects
curl -i http://localhost:8080/admin
HTTP/1.1 302
Location: /login

# Logged in as alice (session cookie), but not an admin
curl -i -b cookies.txt http://localhost:8080/admin
HTTP/1.1 403
Content-Type: text/plain;charset=UTF-8

Access denied. You are signed in, but this page is not for your account.
```

### The tests read like the rules

```java
@Test
@WithMockUser(roles = "ADMIN")
void beingAdminIsNotEnoughForAnAuthorityRule() throws Exception {
    mockMvc.perform(get("/api/reports/export")).andExpect(status().isForbidden());
}

@Test
void httpBasicSendsARealHeader() throws Exception {
    mockMvc.perform(get("/api/hello").with(httpBasic("alice", "alice-password")))
            .andExpect(status().isOk())
            .andExpect(authenticated().withUsername("alice").withRoles("USER"));
}
```

### The whole picture

The access matrix of the complete application. Every cell is checked by one parameterized test (Step 10).

| Caller | whoami | hello | me | profile | tickets | export | admin | partner |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| anonymous | 200 | 401 | 401 | 401 | 401 | 401 | 401 | 401 |
| alice | 200 | 200 | 200 | 200 | 403 | 403 | 403 | 403 |
| bob | 200 | 200 | 200 | 200 | 200 | 200 | 200 | 403 |
| dave | 200 | 200 | 200 | 403 | 200 | 403 | 403 | 403 |
| erin | 200 | 200 | 200 | 200 | 403 | 403 | 403 | 403 |
| partner (Basic) | 200 | 200 | 200 | 403 | 403 | 403 | 403 | 200 |
| API key | 200 | 200 | 200 | 403 | 403 | 403 | 403 | 200 |
| revoked key, carol, frank, wrong password | 401 | 401 | 401 | 401 | 401 | 401 | 401 | 401 |

The columns are `/api/public/whoami`, `/api/hello`, `/api/me`, `/api/user/profile`, `/api/support/tickets`, `/api/reports/export`, `/api/admin/report` and `/api/partner/report`. Every 401 is the entry point's answer, every 403 the access denied handler's.

> **Checkpoint #1**
>
> **Question.** In the last row, a wrong password gets 401 even on `/api/public/whoami`, which is `permitAll()`. Anonymous callers get 200 there. Why is "no credentials" better than "wrong credentials" on a public endpoint?
>
> **Answer.** Authentication runs before authorization (01.05). A caller without credentials becomes anonymous and the public rule lets it through. A caller with wrong credentials is stopped by the login filter before any rule is asked: the request claimed an identity it could not prove. The entry point answers both 401s of this tutorial, but this one says "refused", not "required".

## Part 2 · Build

Build the application in ten small steps, see progress after each one, and check every row of the behaviour matrix.

## 4. Project Setup

The project starts from the end state of 01.08. The application code needs no new dependency: the `SecurityContextHolder`, `@AuthenticationPrincipal`, the `AuthenticationEntryPoint` and the `AccessDeniedHandler` are all part of the security starter. The tests get one new dependency, `spring-security-test`.

### Technology stack

| Technology | Version | Role in this tutorial |
| --- | --- | --- |
| Java | 21 | Language; records, switch expressions and text blocks in the tests. |
| Spring Boot | 4.2 | Application, auto-configuration, the Jackson `JsonMapper` that writes the error bodies. |
| Spring Security | 7.2 (managed by Boot) | `SecurityContextHolder`, the URL rules, `ExceptionTranslationFilter`, entry point and access denied handler. |
| spring-security-test | 7.2 (managed by Boot) | **New:** `@WithMockUser`, `@WithUserDetails`, `httpBasic()`, `csrf()`, `formLogin()`. |
| springdoc-openapi | 3.2.1 | Swagger UI, unchanged. |
| Maven wrapper | 3.9 | Build. |

### Dependencies

| Dependency | What it adds | Why we need it |
| --- | --- | --- |
| `spring-boot-starter-webmvc` | Spring MVC, Tomcat, Jackson | The endpoints and the argument resolvers for `Authentication`, `Principal` and `@AuthenticationPrincipal`. |
| `spring-boot-starter-security` | Spring Security web, config, core and crypto | Everything of this tutorial. |
| `springdoc-openapi-starter-webmvc-ui` | Swagger UI | Trying the endpoints in the browser. |
| `spring-boot-starter-webmvc-test` | JUnit 5, AssertJ, MockMvc | The tests. |
| `spring-boot-starter-security-test` | **New:** `spring-security-test` | The test annotations and MockMvc helpers of Steps 8 to 10. |

```xml
<!-- New in 01.09: spring-security-test. @WithMockUser, @WithUserDetails, httpBasic(), csrf(), formLogin() -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security-test</artifactId>
    <scope>test</scope>
</dependency>
```

Spring Boot 4 splits its test support by technology, so the security test support has its own starter. It brings `spring-security-test` in the version that matches Spring Security, and, together with `@AutoConfigureMockMvc`, makes every MockMvc request run through the real security filters.

### Configuration

```properties
spring.application.name=tutorial-01-09-complete-app
# USERS: defined in code, in config/UserConfig.java, with BCrypt hashes.
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.api-docs.path=/v3/api-docs
logging.level.com.snncoding.security.completeapp.events=INFO
#logging.level.org.springframework.security=TRACE
```

Nothing new: roles, rules and error handlers are configured in Java. Uncomment the last line to watch the `ExceptionTranslationFilter` choose between the entry point and the access denied handler (Chapter 9).

### Folder structure

```text
tutorial-01-09-CompleteApp/
├── README.md                       this guide in Markdown (same chapters)
├── pom.xml                         + spring-boot-starter-security-test
├── mvnw, mvnw.cmd, .mvn/           Maven wrapper
├── Dockerfile, docker-compose.yml  runtime image for the packaged jar
├── postman/
│   ├── collection.json             17 requests: current user, roles, 401 and 403
│   └── environment.json            baseUrl, the seven users and four keys
├── docs/                           architecture, request flow, annotations, interview questions
├── database/schema/README.md       no database in this step
└── src/
    ├── main/java/com/snncoding/security/completeapp/
    │   ├── CompleteAppApplication.java
    │   ├── security/                              NEW package
    │   │   ├── CurrentUser.java                   meta-annotation for @AuthenticationPrincipal
    │   │   ├── CurrentCaller.java                 the caller, for services
    │   │   └── Roles.java                         role and authority names
    │   ├── errors/                                NEW package
    │   │   ├── ProblemResponses.java              writes problem+json
    │   │   ├── ProblemDetailsAuthenticationEntryPoint.java   every 401 of the API
    │   │   └── ProblemDetailsAccessDeniedHandler.java        every 403 of the API
    │   ├── report/ReportService.java              NEW: reports for the current caller
    │   ├── config/
    │   │   ├── SecurityConfig.java                CHANGED: rules, entry point, handler
    │   │   ├── UserConfig.java                    CHANGED: dave, bob's REPORT_EXPORT
    │   │   ├── OpenApiConfig.java                 CHANGED: description
    │   │   └── ... AuthenticationConfig, ApiKeyConfig, PasswordConfig as in 01.08
    │   ├── web/
    │   │   ├── MeController.java                  NEW: GET /api/me, /api/me/account
    │   │   ├── SupportController.java             NEW: hasAnyRole
    │   │   ├── ReportExportController.java        NEW: hasAuthority
    │   │   ├── PartnerController.java             CHANGED: uses ReportService
    │   │   ├── WebController.java                 CHANGED: @CurrentUser, /admin, /access-denied
    │   │   └── ... the other controllers and DTOs of 01.08
    │   └── apikey/, events/, inspect/             as in 01.08
    └── test/java/com/snncoding/security/completeapp/
        ├── current/                               NEW: CurrentUserTests, CurrentCallerTests,
        │                                               SecurityContextStorageTests
        ├── roles/RolesTests.java                  NEW
        ├── errors/                                NEW: AuthenticationEntryPointTests,
        │                                               AccessDeniedHandlerTests
        ├── testing/SpringSecurityTestTests.java   NEW: a tour of spring-security-test
        ├── web/ModuleMatrixTests.java             NEW: the module matrix, parameterized
        └── ... the tests of 01.08, adapted to the new 401 and 403
```

## 5. Step-by-Step Implementation

Step 1 starts from 01.08 and reproduces the four complaints. Steps 2 to 4 are about the current user and the SecurityContext. Step 5 is about roles. Steps 6 and 7 shape the 401 and the 403. Steps 8 to 10 are the tests, ending with the matrix of the whole module.

### Step 1 · Start from 01.08 and listen to the complaints

- **Goal:** The end state of 01.08 under a new name, and a look at each problem of Chapter 1.
- **Why it matters:** Every later step fixes one thing you see here. Seeing the problem first makes the fix obvious.
- **Files created:** `pom.xml`, Maven wrapper, `CompleteAppApplication.java`, and copies of the packages of 01.08 under `com.snncoding.security.completeapp`.
- **Files changed:** none

#### Code

Generate the project at [start.spring.io](https://start.spring.io): Maven, Java 21, Spring Boot 4.2.0, group `com.snncoding.security`, artifact `tutorial-01-09-complete-app`, package `com.snncoding.security.completeapp`, dependencies *Spring Web* and *Spring Security*, then add springdoc as before. Copy the packages of 01.08 and change the package name.

#### Expected result

The application behaves exactly like 01.08. Now look at its error answers:

```bash
# 1. Nobody logged in: Spring Boot's error JSON
curl -i http://localhost:8080/api/hello
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
Content-Type: application/json

{"timestamp":"2026-12-13T12:49:08.066Z","status":401,"error":"Unauthorized","path":"/api/hello"}

# 2. A wrong API key: an empty body, no challenge
curl -i -H "X-API-Key: bks_x_000000000000" http://localhost:8080/api/hello
HTTP/1.1 401
Content-Length: 0

# 3. A wrong password on the JSON login: problem+json
curl -i -H "Content-Type: application/json" -d '{"username":"alice","password":"wrong"}' \
     http://localhost:8080/api/auth/login
HTTP/1.1 401
Content-Type: application/problem+json

{"detail":"Invalid username or password.","status":401,"title":"Unauthorized"}

# 4. Logged in, wrong role: Spring Boot's error JSON again
curl -i -u alice:alice-password http://localhost:8080/api/admin/report
HTTP/1.1 403
Content-Type: application/json

{"timestamp":"2026-12-13T12:49:08.256Z","status":403,"error":"Forbidden","path":"/api/admin/report"}
```

#### Explanation

Three different components wrote these answers. Spring Boot's `/error` page wrote 1 and 4, because Spring Security only called `response.sendError(...)` and the servlet container forwarded to `/error`. The API key filter's default failure handler wrote 2: it only sets the status. Our own `@ExceptionHandler` in `LoginController` wrote 3. The mobile app team is right: there is no single place that decides.

The partner report still says "Partner report: 42 orders shipped yesterday." without a name, and there is no user dave.

#### Verification

```bash
./mvnw test        # all 147 tests of 01.08 pass under the new package
```

#### Common mistakes

- Forgetting to rename the logger package in `application.properties`: the `AUTHENTICATION` and `AUTHORIZATION` lines disappear.

### Step 2 · Read the SecurityContext: GET /api/me

- **Goal:** An endpoint that shows the current caller exactly as Spring Security holds it.
- **Why it matters:** You cannot use the current user well before you have seen what it is: which object, which class, which authorities.
- **Files created:** `web/MeController.java`, `web/dto/CurrentUserResponse.java`, `security/Roles.java`
- **Files changed:** `config/SecurityConfig.java` (rule for `/api/me/**`)

#### Code

Since 01.02, `/api/public/whoami` has read the caller with a static call: `SecurityContextHolder.getContext().getAuthentication()`. A controller can have it handed over instead. Declare a parameter of type `Authentication`, and Spring MVC fills it from the same place.

```java
@RestController
@RequestMapping("/api/me")
public class MeController {

    @GetMapping
    public CurrentUserResponse me(Authentication authentication) {
        var authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).sorted().toList();
        var roles = authorities.stream()
                .filter(authority -> authority.startsWith(Roles.ROLE_PREFIX))
                .map(authority -> authority.substring(Roles.ROLE_PREFIX.length()))
                .toList();
        return new CurrentUserResponse(
                authentication.getName(),
                authentication.getClass().getSimpleName(),
                authentication.getPrincipal().getClass().getSimpleName(),
                roles,
                authorities);
    }
}
```

Open the endpoint to every logged-in caller in the API chain, before the more specific rules:

```java
.requestMatchers("/api/me/**").authenticated()
```

#### Explanation

The `Authentication` object is the result of the login: the "answer" token of 01.07 and 01.08. After a successful login, the login filter stores it in a `SecurityContext`, and the `SecurityContextHolder` keeps that context for the thread that handles the request. The authorization rules read it from there, and so does Spring MVC when it fills the parameter.

`Roles.ROLE_PREFIX` is `"ROLE_"`. The `Roles` class collects every role name of the application as a constant, so a typo becomes a compiler error instead of a 403 (Step 5).

#### Expected result

```bash
curl -u alice:alice-password http://localhost:8080/api/me
{"name":"alice","authenticationType":"UsernamePasswordAuthenticationToken",
 "principalType":"User","roles":["USER"],"authorities":["FACTOR_PASSWORD","ROLE_USER"]}

curl -H "X-API-Key: bks_reports_5f1c9a7e2d4b8036" http://localhost:8080/api/me
{"name":"partner-reports","authenticationType":"ApiKeyAuthenticationToken",
 "principalType":"String","roles":["PARTNER"],"authorities":["ROLE_PARTNER"]}
```

Three observations:

- The **type** of the `Authentication` says which provider created it: the password provider or our API key provider.
- The **principal** is different: a `User` (Spring's `UserDetails` class) for alice, a plain `String` for the script, because that is what our provider put there in 01.08.
- alice has an authority that is not a role: `FACTOR_PASSWORD`. Spring Security 7 adds it to every password login. It records *how* she logged in, and it is not in the user store.

#### Verification

```bash
./mvnw test -Dtest=CurrentUserTests
```

#### Common mistakes

- Declaring the parameter as `Authentication` on a `permitAll()` endpoint and expecting `null` for anonymous callers. Spring MVC resolves an anonymous caller to `null` here, but the static call returns an `AnonymousAuthenticationToken`. Protect the endpoint, or handle both.
- Casting `getPrincipal()` to `UserDetails` without checking: the API key caller breaks with a `ClassCastException`.

### Step 3 · The current user without static calls

- **Goal:** Read the principal directly in a controller, and read the caller in a service.
- **Why it matters:** The partner wants the report to name the caller. The code that writes the report is a service, not a controller.
- **Files created:** `security/CurrentUser.java`, `security/CurrentCaller.java`, `report/ReportService.java`, `web/dto/AccountResponse.java`, `test/.../current/CurrentCallerTests.java`
- **Files changed:** `web/MeController.java` (`/api/me/account`), `web/PartnerController.java`, `web/WebController.java`

#### Code

First, a controller that wants the *principal* rather than the whole `Authentication`. Spring Security offers `@AuthenticationPrincipal`. We wrap it in an annotation of our own:

```java
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@AuthenticationPrincipal
public @interface CurrentUser {
}
```

```java
@GetMapping("/account")
public ResponseEntity<?> account(@CurrentUser UserDetails user) {
    if (user == null) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,
                "The caller is an API client and has no user account.");
        return ResponseEntity.of(problem).build();
    }
    return ResponseEntity.ok(new AccountResponse(user.getUsername(),
            user.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList(),
            user.isEnabled(), user.isAccountNonLocked()));
}
```

Second, a service. It has no HTTP parameters, so it asks the holder. We put that one static call into a small bean:

```java
@Component
public class CurrentCaller {

    public Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    public String name() {
        Authentication authentication = authentication();
        return authentication == null ? "nobody" : authentication.getName();
    }

    public boolean hasRole(String role) { return hasAuthority(Roles.ROLE_PREFIX + role); }

    public boolean hasAuthority(String authority) { ... }
}
```

```java
@Service
public class ReportService {

    private final CurrentCaller currentCaller;

    public ReportService(CurrentCaller currentCaller) {
        this.currentCaller = currentCaller;
    }

    public String partnerReport() {
        return "Partner report for " + currentCaller.name() + ": 42 orders shipped yesterday.";
    }
}
```

`PartnerController` now calls `reportService.partnerReport()`, and the account page of the web chain uses `@CurrentUser UserDetails user` as well.

#### Explanation

`@AuthenticationPrincipal` asks Spring MVC for `Authentication.getPrincipal()`, cast to the parameter type. If the principal is not of that type, the parameter is `null`. That is why the script gets a 404 on `/api/me/account`: its principal is a `String`. Because `@CurrentUser` is annotated with `@AuthenticationPrincipal`, Spring treats it the same way; it is a *meta-annotation*.

The service does not need a parameter at all. The request is handled from start to end by one thread, and the `SecurityContextHolder` keeps the context per thread. So the service, called by the controller on the same thread, sees the same caller.

#### Expected result

```bash
curl -H "X-API-Key: bks_reports_5f1c9a7e2d4b8036" http://localhost:8080/api/partner/report
{"message":"Partner report for partner-reports: 42 orders shipped yesterday."}

curl -u bob:bob-password http://localhost:8080/api/me/account
{"username":"bob","authorities":["REPORT_EXPORT","ROLE_ADMIN","ROLE_USER"],
 "enabled":true,"accountNonLocked":true}

curl -i -H "X-API-Key: bks_reports_5f1c9a7e2d4b8036" http://localhost:8080/api/me/account
HTTP/1.1 404
```

Look at bob's authorities: `FACTOR_PASSWORD` is missing. The principal is the `UserDetails` from the store; the factor belongs to the `Authentication`, which the login created. (bob's `REPORT_EXPORT` arrives in Step 5; until then he has two roles.)

#### Verification

```bash
./mvnw test -Dtest='CurrentUserTests,CurrentCallerTests'
```

#### Common mistakes

- Asking for `@AuthenticationPrincipal User user` when the principal is a custom `UserDetails` class (module 02): the types do not match and the parameter is silently `null`.
- Reading the caller in a constructor or a `@PostConstruct` method. Beans are created at startup, when no request and no caller exist.

> **Checkpoint #2**
>
> **Question.** `ReportService` is a singleton: one object for the whole application. alice and the partner's script call it at the same moment. How can `currentCaller.name()` return two different names?
>
> **Answer.** The name is not stored in the service. Each call reads the `SecurityContextHolder`, which by default keeps one context per thread in a `ThreadLocal`. Tomcat handles the two requests on two threads, so each call sees its own caller. That is also why the context must be cleared at the end of every request, before the thread serves somebody else (Chapter 9).

### Step 4 · Where the context lives between requests

- **Goal:** See that the API forgets the login after each request and the web chain remembers it in the session.
- **Why it matters:** The SecurityContext of Steps 2 and 3 exists for one request. Whether the next request knows the caller is a separate decision.
- **Files created:** `test/.../current/SecurityContextStorageTests.java`
- **Files changed:** none

#### Code

No new production code: the two chains already behave differently. The API chain has been `STATELESS` since 01.06:

```text
.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
```

The web chain uses the default: after a form login, the context is saved in the HTTP session.

#### Expected result

```bash
# API: two requests, the second one has no credentials
curl -i -u alice:alice-password http://localhost:8080/api/me     # 200, no Set-Cookie
curl -i http://localhost:8080/api/me                            # 401

# Web: log in once with the form (the CSRF token comes from the login page)
curl -s -c cookies.txt http://localhost:8080/login | grep _csrf
curl -i -b cookies.txt -c cookies.txt \
     -d "username=alice&password=alice-password&_csrf=<token>" http://localhost:8080/login
HTTP/1.1 302
Set-Cookie: JSESSIONID=0E1652028C323E851327853E22BE9BF4; Path=/; HttpOnly
Location: /

curl -b cookies.txt http://localhost:8080/account
Your account, alice. Authorities: ROLE_USER.
```

#### Explanation

At the start of every request, the `SecurityContextHolderFilter` asks a `SecurityContextRepository` for a saved context. In the web chain, that repository looks in the HTTP session, under the attribute `SPRING_SECURITY_CONTEXT`. The form login saved the context there, so the next request with the `JSESSIONID` cookie starts already logged in. In the API chain, nothing is ever saved, so every request starts empty and must bring its credentials again. That is what *stateless* means.

Notice also that the login answered with a *new* `JSESSIONID`: Spring changes the session id at login to prevent session fixation attacks (module 11).

#### Verification

```java
@Test
void theWebChainSavesTheContextInTheSession() throws Exception {
    MvcResult login = mockMvc.perform(formLogin().user("alice").password("alice-password"))
            .andExpect(authenticated().withUsername("alice"))
            .andReturn();
    HttpSession session = login.getRequest().getSession(false);
    Object saved = session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
    assertThat(saved).isInstanceOf(SecurityContext.class);
}
```

```bash
./mvnw test -Dtest=SecurityContextStorageTests
```

#### Common mistakes

- Calling `SecurityContextHolder.getContext().setAuthentication(...)` in a custom login endpoint and expecting the user to stay logged in. Nothing saves that context; the JSON login of 01.07 deliberately stores nothing. Saving it is the job of a `SecurityContextRepository` (module 02 and module 11).

### Step 5 · Roles and authorities

- **Goal:** A support role for dave, an export permission for bob, and rules that use them.
- **Why it matters:** Not every permission should be a role. Roles describe *who someone is*; an authority can describe *one thing they may do*.
- **Files created:** `web/SupportController.java`, `web/ReportExportController.java`, `test/.../roles/RolesTests.java`
- **Files changed:** `config/UserConfig.java`, `config/SecurityConfig.java`, `report/ReportService.java`, `security/Roles.java`

#### Code

```java
// UserConfig: dave has one role
UserDetails dave = User.withUsername("dave").password(DAVE_HASH).roles(Roles.SUPPORT).build();

// bob: two roles and one authority that is not a role
UserDetails bob = User.withUsername("bob").password(BOB_HASH)
        .authorities(Roles.ROLE_PREFIX + Roles.USER, Roles.ROLE_PREFIX + Roles.ADMIN, Roles.REPORT_EXPORT)
        .build();
```

```java
// SecurityConfig, API chain
.requestMatchers("/api/partner/**").hasRole(Roles.PARTNER)
.requestMatchers("/api/support/**").hasAnyRole(Roles.SUPPORT, Roles.ADMIN)
.requestMatchers("/api/reports/export").hasAuthority(Roles.REPORT_EXPORT)
.requestMatchers("/api/admin/**").hasRole(Roles.ADMIN)
.requestMatchers("/api/user/**").hasRole(Roles.USER)
```

#### Explanation

Spring Security has only one concept: a `GrantedAuthority`, a string. A **role** is a naming convention on top of it: an authority whose name starts with `ROLE_`. The helpers that say "role" add the prefix for you:

| You write | Stored or checked |
| --- | --- |
| `.roles("SUPPORT")` | `ROLE_SUPPORT` |
| `.authorities("REPORT_EXPORT")` | `REPORT_EXPORT`, exactly |
| `hasRole("ADMIN")` | does the caller hold `ROLE_ADMIN`? |
| `hasAnyRole("SUPPORT", "ADMIN")` | `ROLE_SUPPORT` or `ROLE_ADMIN`? |
| `hasAuthority("REPORT_EXPORT")` | `REPORT_EXPORT`, exactly |

Why is bob written with `authorities(...)` and the prefix? Because `roles(...)` and `authorities(...)` both *replace* the list on the builder. Writing `.roles("USER", "ADMIN").authorities("REPORT_EXPORT")` leaves bob with only `REPORT_EXPORT`. A test in `RolesTests` proves it.

The order of the rules matters: the first matching rule wins (01.06). `/api/reports/export` is not under `/api/admin/**` on purpose: the export is not an admin page, it is a permission.

#### Expected result

```bash
curl -u dave:dave-password http://localhost:8080/api/support/tickets      # 200
curl -u bob:bob-password http://localhost:8080/api/support/tickets        # 200, hasAnyRole
curl -u dave:dave-password http://localhost:8080/api/admin/report         # 403
curl -u bob:bob-password http://localhost:8080/api/reports/export         # 200
curl -u alice:alice-password http://localhost:8080/api/reports/export     # 403
```

```text
AUTHORIZATION denied: user=dave target=GET /api/admin/report
AUTHORIZATION denied: user=alice target=GET /api/reports/export
```

#### Verification

```bash
./mvnw test -Dtest=RolesTests
```

#### Common mistakes

- `hasRole("ROLE_ADMIN")`. It would look for `ROLE_ROLE_ADMIN`; Spring Security refuses it at startup with an `IllegalArgumentException`.
- `.authorities("ADMIN")` together with `hasRole("ADMIN")`: the stored string has no prefix, the rule looks for one, and the result is a 403 that nobody understands.

> **Checkpoint #3**
>
> **Question.** A new administrator, eve, gets `.roles("USER", "ADMIN")`. Can she download the order export?
>
> **Answer.** No. The export rule is `hasAuthority("REPORT_EXPORT")`, and eve holds `ROLE_USER` and `ROLE_ADMIN`. Spring compares strings; it does not know that admins "usually" may export. That is the point of an authority: it is granted on its own. If every admin should be allowed, the rule should say `hasAnyAuthority("REPORT_EXPORT", "ROLE_ADMIN")`, or a role hierarchy should imply it (module 05).

### Step 6 · One answer for every 401: the AuthenticationEntryPoint

- **Goal:** Every 401 of the API chain becomes one `application/problem+json` body with the Basic challenge.
- **Why it matters:** The mobile app team needs one shape. Security needs answers that never reveal why a login failed.
- **Files created:** `errors/ProblemResponses.java`, `errors/ProblemDetailsAuthenticationEntryPoint.java`, `test/.../errors/AuthenticationEntryPointTests.java`
- **Files changed:** `config/SecurityConfig.java`

#### Code

An `AuthenticationEntryPoint` has one method. It is called when a request needs an authenticated caller and does not have one, and it writes the response.

```java
public class ProblemDetailsAuthenticationEntryPoint implements AuthenticationEntryPoint {

    static final String MISSING = "Authentication is required. Send an HTTP Basic header or an X-API-Key header.";
    static final String REFUSED = "The credentials were refused.";

    private final ProblemResponses problems;
    private final String realm;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        if (!"XMLHttpRequest".equals(request.getHeader("X-Requested-With"))) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"" + realm + "\", charset=\"UTF-8\"");
        }
        String detail = authException instanceof InsufficientAuthenticationException ? MISSING : REFUSED;
        problems.write(request, response, HttpStatus.UNAUTHORIZED, detail);
    }
}
```

`ProblemResponses` writes the RFC 9457 fields with Spring Boot's `JsonMapper`:

```text
Map<String, Object> body = new LinkedHashMap<>();
body.put("type", "about:blank");
body.put("title", status.getReasonPhrase());
body.put("status", status.value());
body.put("detail", detail);
body.put("instance", request.getRequestURI());
response.setStatus(status.value());
response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
jsonMapper.writeValue(response.getOutputStream(), body);
```

Then connect it in **three** places of the API chain:

```text
AuthenticationEntryPoint entryPoint = new ProblemDetailsAuthenticationEntryPoint(problems, REALM);

http
    .httpBasic(basic -> basic
            .realmName(REALM)
            .authenticationEntryPoint(entryPoint))                       // 1. wrong Basic header
    .addFilterBefore(apiKeyFilter(authenticationManager, entryPoint),
            BasicAuthenticationFilter.class)                             // 2. wrong API key
    .exceptionHandling(exceptions -> exceptions
            .authenticationEntryPoint(entryPoint));                      // 3. no credentials at all

// in apiKeyFilter(...)
filter.setFailureHandler(new AuthenticationEntryPointFailureHandler(entryPoint));
```

#### Explanation

A 401 can be detected in three places, and each one needs to know the entry point:

1. The `BasicAuthenticationFilter` finds a wrong Basic header. It calls the entry point configured on `httpBasic()`.
2. The API key `AuthenticationFilter` finds a wrong key. It calls its *failure handler*; `AuthenticationEntryPointFailureHandler` passes the exception on to the entry point.
3. Nobody sent credentials, and the `AuthorizationFilter` refuses the anonymous caller. The `ExceptionTranslationFilter` catches that refusal and calls the entry point configured on `exceptionHandling()`, with an `InsufficientAuthenticationException`.

The exception tells the entry point which case it is. `InsufficientAuthenticationException` means "no credentials": the detail says what to send. Every other exception means the credentials were refused, and the detail stops there. `BadCredentialsException`, `LockedException`, `DisabledException` and `ProviderNotFoundException` all look the same from outside. Only the log tells them apart.

Why not a `@RestControllerAdvice`? Because these exceptions are thrown in the security filters, before the `DispatcherServlet`. Spring MVC never sees them.

#### Expected result

```bash
curl -i http://localhost:8080/api/hello
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
Content-Type: application/problem+json;charset=UTF-8

{"type":"about:blank","title":"Unauthorized","status":401,
 "detail":"Authentication is required. Send an HTTP Basic header or an X-API-Key header.",
 "instance":"/api/hello"}

curl -i -H "X-API-Key: bks_reports_000000000000dead" http://localhost:8080/api/hello
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
Content-Type: application/problem+json;charset=UTF-8

{"type":"about:blank","title":"Unauthorized","status":401,
 "detail":"The credentials were refused.","instance":"/api/hello"}
```

The web chain is unchanged: `curl -i http://localhost:8080/account` still answers `302` with `Location: /login`. Its entry point is the one `formLogin()` installs.

#### Verification

```bash
./mvnw test -Dtest=AuthenticationEntryPointTests
```

#### Common mistakes

- Setting the entry point only on `exceptionHandling()`. Anonymous callers get the new body, but a wrong password still gets the default of `httpBasic()`, and a wrong key still gets an empty body.
- Putting the exception message into `detail`. "User account is locked" is exactly what an attacker wants to read.

> **Checkpoint #4**
>
> **Question.** In 01.08, a wrong key answered 401 without `WWW-Authenticate`, while a missing key answered with it. Now both have the challenge. Which line of code changed that?
>
> **Answer.** `filter.setFailureHandler(new AuthenticationEntryPointFailureHandler(entryPoint))`. Before, the API key filter used its default failure handler, which only sets the status 401. Now the failure is passed to the same entry point as every other 401, and that entry point writes the challenge and the body.

### Step 7 · One answer for every 403: the AccessDeniedHandler

- **Goal:** Every 403 of the API chain becomes problem+json; the web chain shows a page.
- **Why it matters:** A 403 is a different message from a 401: "I know who you are, and the answer is no." It deserves its own, equally consistent answer.
- **Files created:** `errors/ProblemDetailsAccessDeniedHandler.java`, `test/.../errors/AccessDeniedHandlerTests.java`
- **Files changed:** `config/SecurityConfig.java`, `web/WebController.java`

#### Code

```java
public class ProblemDetailsAccessDeniedHandler implements AccessDeniedHandler {

    static final String FORBIDDEN = "You are not allowed to access this resource.";
    static final String CSRF = "The request has no valid CSRF token.";

    private final ProblemResponses problems;

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        String detail = accessDeniedException instanceof CsrfException ? CSRF : FORBIDDEN;
        problems.write(request, response, HttpStatus.FORBIDDEN, detail);
    }
}
```

```java
// API chain
.exceptionHandling(exceptions -> exceptions
        .authenticationEntryPoint(entryPoint)
        .accessDeniedHandler(accessDeniedHandler))

// Web chain: a page for people, and an admin page to try it on
.requestMatchers("/error", "/", ACCESS_DENIED_PAGE).permitAll()
.requestMatchers("/admin").hasRole(Roles.ADMIN)
...
.exceptionHandling(exceptions -> exceptions.accessDeniedPage(ACCESS_DENIED_PAGE));
```

```java
// WebController: every HTTP method, the status stays 403
@RequestMapping(value = "/access-denied", produces = MediaType.TEXT_PLAIN_VALUE)
public String accessDenied(HttpServletResponse response) {
    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
    return "Access denied. You are signed in, but this page is not for your account.";
}
```

#### Explanation

The `ExceptionTranslationFilter` catches every `AccessDeniedException` thrown behind it and asks one question: *is the caller anonymous?* If yes, the right answer is "log in first", so it calls the **entry point** (Step 6). If no, the caller is known and simply not allowed, so it calls the **access denied handler**.

A second source of `AccessDeniedException` is the `CsrfFilter`: a POST, PUT or DELETE without a valid CSRF token. It calls the same handler directly. On the API chain, CSRF protection is still on (only the JSON login is excluded, 01.07), so a POST with a correct Basic header but no token gets a 403 with the CSRF detail.

`accessDeniedPage(...)` installs Spring's `AccessDeniedHandlerImpl`, which sets the status 403 and *forwards* to the page. A forward keeps the HTTP method, so a refused POST arrives at the page as a POST. That is why the page accepts every method.

The `detail` never names the missing role. "You need ROLE_ADMIN" would teach anybody who asks how the application is protected.

#### Expected result

```bash
curl -i -u alice:alice-password http://localhost:8080/api/admin/report
HTTP/1.1 403
Content-Type: application/problem+json;charset=UTF-8

{"type":"about:blank","title":"Forbidden","status":403,
 "detail":"You are not allowed to access this resource.","instance":"/api/admin/report"}

# A POST on the API without a CSRF token
curl -i -u alice:alice-password -X POST http://localhost:8080/api/hello
HTTP/1.1 403

{"type":"about:blank","title":"Forbidden","status":403,
 "detail":"The request has no valid CSRF token.","instance":"/api/hello"}

# The web chain, logged in as alice with the session cookie of Step 4
curl -i -b cookies.txt http://localhost:8080/admin
HTTP/1.1 403
Content-Type: text/plain;charset=UTF-8

Access denied. You are signed in, but this page is not for your account.
```

#### Verification

```bash
./mvnw test -Dtest=AccessDeniedHandlerTests
```

#### Common mistakes

- Expecting the access denied handler to run for an anonymous caller on a protected URL. It never does: that case is a 401, the entry point's job.
- Mapping the access-denied page with `@GetMapping`. A refused POST is forwarded as a POST and gets a 405 instead of the page.

> **Checkpoint #5**
>
> **Question.** Anonymous callers on `/api/admin/report` get 401, alice gets 403. The `AuthorizationFilter` threw the same `AccessDeniedException` in both cases. Who turned one of them into a 401?
>
> **Answer.** The `ExceptionTranslationFilter`. It looks at the `Authentication` in the SecurityContext. For an `AnonymousAuthenticationToken` it calls the entry point, because a login could still change the outcome. For alice it calls the access denied handler, because she is already logged in and logging in again would not help.

### Step 8 · Testing with pretend users: @WithMockUser

- **Goal:** Tests that describe authorization rules without knowing any password.
- **Why it matters:** QA wants "a SUPPORT caller gets 200" as one line, for every role, without creating users.
- **Files created:** `test/.../testing/SpringSecurityTestTests.java` (first half), and the `@WithMockUser` tests in `RolesTests`, `CurrentCallerTests` and `AccessDeniedHandlerTests`
- **Files changed:** `pom.xml` (`spring-boot-starter-security-test`, see Chapter 4)

#### Code

```java
@SpringBootTest
@AutoConfigureMockMvc
class SpringSecurityTestTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser
    void withMockUserIsUserWithRoleUser() throws Exception {
        // Defaults: name "user", password "password", ROLE_USER. "user" does not exist in our store!
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("user"));
    }

    @Test
    @WithMockUser(username = "nobody-in-the-store", roles = "ADMIN")
    void withMockUserNeedsNoStoredUser() throws Exception {
        mockMvc.perform(get("/api/admin/report")).andExpect(status().isOk());
    }

    @Test
    @WithUserDetails("dave")
    void withUserDetailsLoadsTheRealUserFromTheUserDetailsService() throws Exception {
        mockMvc.perform(get("/api/me/account"))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_SUPPORT"));
    }

    @Test
    void userPostProcessorDoesTheSameForOneRequest() throws Exception {
        mockMvc.perform(get("/api/support/tickets").with(user("dave").roles("SUPPORT")))
                .andExpect(status().isOk());
    }
}
```

The same annotation works without HTTP at all, for the service of Step 3:

```java
@Test
@WithMockUser(username = "partner-reports", roles = "PARTNER")
void theReportNamesTheCallerFromTheSecurityContext() {
    assertThat(reportService.partnerReport())
            .isEqualTo("Partner report for partner-reports: 42 orders shipped yesterday.");
}
```

#### Explanation

`@WithMockUser` does not log in. Before the test method runs, it builds an authenticated `UsernamePasswordAuthenticationToken` with a `User` principal and the given roles, and puts it into the SecurityContext. MockMvc hands that context to the filter chain, and the login filters find nothing to do. Only the *authorization* part of the chain is really tested.

| Tool | Where the user comes from | Password checked? |
| --- | --- | --- |
| `@WithMockUser` | built from the annotation | no |
| `@WithUserDetails("dave")` | loaded from our `UserDetailsService` bean | no |
| `@WithAnonymousUser` | an `AnonymousAuthenticationToken` | no |
| `.with(user("dave").roles(...))` | built for one request | no |
| `.with(anonymous())` | anonymous for one request | no |

#### Expected result

```bash
./mvnw test -Dtest=SpringSecurityTestTests
[INFO] Tests run: 15, Failures: 0, Errors: 0, Skipped: 0
```

#### Verification

Break a rule on purpose: change `hasAnyRole(Roles.SUPPORT, Roles.ADMIN)` to `hasRole(Roles.ADMIN)` and run `RolesTests`. `supportStaffReadTickets` fails with 403 instead of 200. Put the rule back.

#### Common mistakes

- `@WithMockUser(roles = "ROLE_ADMIN")`. Like `hasRole`, the `roles` attribute adds the prefix and refuses one that is already there. Use `authorities = "ROLE_ADMIN"` or `roles = "ADMIN"`.
- Testing a *login* with `@WithMockUser`. A test that "proves" a password works while never sending one proves nothing. Use the tools of Step 9.

### Step 9 · Testing real logins: httpBasic(), formLogin() and csrf()

- **Goal:** Tests that send real credentials and real CSRF tokens through the real filters.
- **Why it matters:** Authentication bugs (a wrong encoder, a lost provider, a broken login form) are invisible to `@WithMockUser`.
- **Files created:** `test/.../testing/SpringSecurityTestTests.java` (second half)
- **Files changed:** the tests of 01.08: most hand-built headers replaced by `httpBasic()`

#### Code

```java
@Test
void httpBasicSendsARealHeader() throws Exception {
    mockMvc.perform(get("/api/hello").with(httpBasic("alice", "alice-password")))
            .andExpect(status().isOk())
            .andExpect(authenticated().withUsername("alice").withRoles("USER"));
}

@Test
void httpBasicWithAWrongPasswordFails() throws Exception {
    mockMvc.perform(get("/api/hello").with(httpBasic("alice", "wrong")))
            .andExpect(status().isUnauthorized())
            .andExpect(unauthenticated());
}

@Test
void formLoginPostsTheLoginFormWithACsrfToken() throws Exception {
    mockMvc.perform(formLogin().user("bob").password("bob-password"))
            .andExpect(redirectedUrl("/"))
            .andExpect(authenticated().withUsername("bob").withRoles("USER", "ADMIN"));
}

@Test
@WithMockUser
void csrfAddsAValidTokenToAPost() throws Exception {
    mockMvc.perform(post("/account/newsletter").with(csrf())).andExpect(status().isOk());
}

@Test
@WithMockUser
void csrfUseInvalidTokenProvesTheProtection() throws Exception {
    mockMvc.perform(post("/account/newsletter").with(csrf().useInvalidToken()))
            .andExpect(status().isForbidden());
}
```

#### Explanation

`httpBasic(user, password)` adds the same `Authorization: Basic ...` header that our `BasicAuth` helper built by hand since 01.05, so the `BasicAuthenticationFilter`, the `ProviderManager`, the `DaoAuthenticationProvider` and the BCrypt check all run. `formLogin()` builds a POST to `/login` with the form fields and a valid CSRF token. `csrf()` adds a valid token to any request.

`authenticated()` and `unauthenticated()` check the SecurityContext at the end of the request: who the filters decided the caller was.

Why does the newsletter form need `csrf()` even with `@WithMockUser`? Because CSRF protection does not care who you are. The `CsrfFilter` runs before authorization and refuses every unsafe request without a token (Step 7). CSRF itself is the topic of module 15; here we only need to know how to send a token in a test.

> **The hand-built header stays where it is the topic**
>
> `HttpBasicHeaderTests` (from 01.05) still builds headers by hand: it is about the bytes of the header itself, such as erin's colon and umlaut. Everywhere else, `httpBasic()` says the same thing more clearly.

#### Expected result

All 15 tests of `SpringSecurityTestTests` pass, including a wrong password on the form (`redirectedUrl("/login?error")`) and the partner account, which the web chain's people-only manager refuses (01.07).

#### Verification

```bash
./mvnw test -Dtest='SpringSecurityTestTests,AccessDeniedHandlerTests'
```

#### Common mistakes

- Forgetting `csrf()` on a POST test and "fixing" the 403 by disabling CSRF in the application.
- Expecting MockMvc to show the content of the access-denied page after a refusal. MockMvc records a forward but does not follow it; check `forwardedUrl("/access-denied")` instead.

### Step 10 · The complete app: the module matrix

- **Goal:** One test that checks every caller of module 01 against every API endpoint.
- **Why it matters:** A security rule that disappears in a refactoring does not throw an exception. It only changes a cell of this table.
- **Files created:** `test/.../web/ModuleMatrixTests.java`, `postman/collection.json` (17 requests)
- **Files changed:** none

#### Code

```java
@ParameterizedTest(name = "{0}")
@CsvSource(delimiter = '|', textBlock = """
        # caller          | whoami | hello | me  | profile | tickets | export | admin | partner
        anonymous         | 200    | 401   | 401 | 401     | 401     | 401    | 401   | 401
        alice             | 200    | 200   | 200 | 200     | 403     | 403    | 403   | 403
        bob               | 200    | 200   | 200 | 200     | 200     | 200    | 200   | 403
        dave              | 200    | 200   | 200 | 403     | 200     | 403    | 403   | 403
        erin              | 200    | 200   | 200 | 200     | 403     | 403    | 403   | 403
        partner           | 200    | 200   | 200 | 403     | 403     | 403    | 403   | 200
        api-key           | 200    | 200   | 200 | 403     | 403     | 403    | 403   | 200
        revoked-api-key   | 401    | 401   | 401 | 401     | 401     | 401    | 401   | 401
        carol-disabled    | 401    | 401   | 401 | 401     | 401     | 401    | 401   | 401
        frank-locked      | 401    | 401   | 401 | 401     | 401     | 401    | 401   | 401
        alice-wrong-pw    | 401    | 401   | 401 | 401     | 401     | 401    | 401   | 401
        """)
void everyCallerOnEveryEndpoint(String caller, int whoami, int hello, int me, int profile,
                                int tickets, int export, int admin, int partner) throws Exception {
    List<Integer> expected = List.of(whoami, hello, me, profile, tickets, export, admin, partner);
    List<Integer> actual = new ArrayList<>();
    for (String path : PATHS) {
        actual.add(mockMvc.perform(as(caller, get(path))).andReturn().getResponse().getStatus());
    }
    assertThat(actual).as("status codes of %s on %s", caller, PATHS).isEqualTo(expected);
}

private static MockHttpServletRequestBuilder as(String caller, MockHttpServletRequestBuilder request) {
    return switch (caller) {
        case "anonymous" -> request;
        case "alice" -> request.with(httpBasic("alice", "alice-password"));
        case "api-key" -> request.header(ApiKeys.HEADER, ApiKeys.REPORTS);
        // ... one line per caller
        default -> throw new IllegalArgumentException(caller);
    };
}
```

#### Explanation

This matrix uses *real* logins on purpose: every row is a complete story from 01.01 to 01.09. alice's row proves her BCrypt hash (01.04), the Basic filter (01.05), the API chain (01.06), the manager (01.07) and her role (01.09). The key's row proves the provider of 01.08. carol's and frank's rows prove the account flags (01.03 and 01.07).

The table in the test is the table in Chapter 3. When a product owner asks "who may export orders?", the answer is one column of a file that runs on every build.

#### Expected result

```bash
./mvnw test
[INFO] Tests run: 219, Failures: 0, Errors: 0, Skipped: 0
```

The Postman collection has 17 requests that walk through the same story: the current user, the roles, and the error answers. Each request has a test script.

#### Verification

Change one cell, for example dave on `admin` from 403 to 200, and run `./mvnw test -Dtest=ModuleMatrixTests`. The failure names the caller and lists all eight status codes, so you see at once which cell differs.

#### Common mistakes

- Writing the matrix with `@WithMockUser`. It then checks the rules only; a broken password encoder or a missing provider would still be green.
- Testing only the happy cells. Most security bugs live in the 403 and 401 cells.

## 6. Verify the Behaviour

### Behaviour matrix

| # | Scenario / request | Expected | Observable evidence | Why |
| --- | --- | --- | --- | --- |
| 1 | alice, Basic, `GET /api/me` | 200 | `principalType: User`, roles `USER`, `FACTOR_PASSWORD` | the Authentication of the request |
| 2 | API key, `GET /api/me` | 200 | `partner-reports`, `principalType: String` | our provider's token |
| 3 | bob, `GET /api/me/account` | 200 | stored authorities, no `FACTOR_PASSWORD` | `@CurrentUser` gives the principal |
| 4 | API key, `GET /api/me/account` | 404 | "has no user account" | a `String` is not a `UserDetails` |
| 5 | API key, `GET /api/partner/report` | 200 | "Partner report for partner-reports" | the service reads the holder |
| 6 | alice, Basic, then `GET /api/me` without credentials | 200, then 401 | no `Set-Cookie` | API chain is stateless |
| 7 | form login as alice, then `GET /account` with the cookie | 302, then 200 | new `JSESSIONID`; "Your account, alice." | context saved in the session |
| 8 | dave, `GET /api/support/tickets` | 200 | "listed for dave" | `hasAnyRole` |
| 9 | dave, `GET /api/admin/report` | 403 | problem+json; log `AUTHORIZATION denied: user=dave` | SUPPORT is not ADMIN |
| 10 | bob, `GET /api/reports/export` | 200 | "Order export for bob" | `hasAuthority("REPORT_EXPORT")` |
| 11 | `@WithMockUser(roles = "ADMIN")` on the export | 403 | test `beingAdminIsNotEnoughForAnAuthorityRule` | a role is not the authority |
| 12 | anonymous, `GET /api/hello` | 401 | problem+json, "Authentication is required", Basic challenge | entry point via `ExceptionTranslationFilter` |
| 13 | alice with a wrong password | 401 | "The credentials were refused." | entry point via `BasicAuthenticationFilter` |
| 14 | frank (locked), revoked key | 401 | the same body as row 13; log `LockedException`, `DisabledException` | the reason is hidden |
| 15 | anonymous with `X-Requested-With: XMLHttpRequest` | 401 | problem+json, no `WWW-Authenticate` | no browser login dialog for scripts |
| 16 | alice, `GET /api/admin/report` | 403 | problem+json, does not mention ADMIN | access denied handler |
| 17 | alice, Basic, `POST /api/hello` without CSRF token | 403 | "The request has no valid CSRF token." | `CsrfFilter` calls the same handler |
| 18 | anonymous, `GET /account` or `/admin` | 302 | `Location: /login` | web chain's entry point |
| 19 | alice logged in, `GET /admin` | 403 | "Access denied. You are signed in, ..." | web chain's access-denied page |
| 20 | alice logged in, `POST /account/newsletter` with and without token | 200 / 403 | "alice is now subscribed" / access-denied page | CSRF on the web chain |

### Why did this happen?

**Rows 1 to 4.** The login created an `Authentication`, and the controller received it. Its principal is whatever the provider put there: the `DaoAuthenticationProvider` puts the `UserDetails` it loaded, our API key provider puts the client id. `@CurrentUser UserDetails` can only resolve the first kind. Chapter 9 shows the resolver.

**Row 5.** `ReportService` runs on the request's thread, so `SecurityContextHolder.getContext()` returns the request's context.

**Rows 6 and 7.** Same `SecurityContextHolderFilter`, different `SecurityContextRepository`. The API chain's repository saves nothing; the web chain's saves the context in the session. Chapter 9 compares the two.

**Rows 8 to 11.** The `AuthorizationFilter` compares strings. `hasRole` adds `ROLE_`, `hasAuthority` does not, and nothing connects `ROLE_ADMIN` with `REPORT_EXPORT`.

**Rows 12 to 15.** Three different components detected these 401s: the `ExceptionTranslationFilter` (row 12), the `BasicAuthenticationFilter` (rows 13 and 14 for frank), and the API key filter's failure handler (row 14 for the key). All three call our entry point. Row 15 is the entry point itself, leaving out the challenge for browser scripts.

**Rows 16 and 17.** Both are `AccessDeniedException`s for a known caller: one from the `AuthorizationFilter` through the `ExceptionTranslationFilter`, one directly from the `CsrfFilter`. Both end in our handler.

**Rows 18 to 20.** The web chain has its own entry point (from `formLogin()`) and its own handler (from `accessDeniedPage()`). The exceptions are the same as on the API; only the answers differ, because the audience is a person with a browser.

Every row is covered by a test: rows 1 to 5 in `CurrentUserTests`, 6 and 7 in `SecurityContextStorageTests`, 8 to 11 in `RolesTests`, 12 to 15 and 18 in `AuthenticationEntryPointTests`, 16, 17, 19 and 20 in `AccessDeniedHandlerTests`.

> **Checkpoint #6**
>
> **Question.** Row 13 (wrong password) and row 16 (alice on the admin report) both involve alice. Why is one a 401 and the other a 403, and why would swapping them be a bug?
>
> **Answer.** In row 13 the login failed, so the caller is unknown: 401 means "authenticate first", and a client may retry with other credentials. In row 16 the login succeeded and the rule said no: 403 means "you are known, and this is not for you", so retrying with the same credentials is useless. A client that receives 401 for a missing role would keep asking the user for a password that is already correct.

## Part 3 · Understand

Name the concepts you used, read the code as architecture, and follow a request through the filters that produced every answer.

## 7. Core Concepts

Concepts reused from earlier tutorials, in one line each: an `Authentication` is the question before a login and the answer after it (01.07); a `UserDetails` is a stored user with its authorities and account flags (01.03); a `SecurityFilterChain` is an ordered list of filters for the requests its matcher accepts (01.06); a provider creates the authenticated token (01.08). The new concepts follow.

#### SecurityContext

- **What you see:** The caller of `/api/me`: name, principal, authorities.
- **What Spring stores:** A small object with one field, the `Authentication`. It is created empty at the start of a request and filled by the login filter that succeeds, or by the `AnonymousAuthenticationFilter` if none does.
- **Why it matters:** It is the single answer to "who is calling?" for every rule and every line of code during the request.
- **Common mistake:** Thinking it is the session. The context lives for one request; a `SecurityContextRepository` may save it somewhere (the session) and load it again later.

#### SecurityContextHolder

- **What you see:** `SecurityContextHolder.getContext().getAuthentication()` in `/api/public/whoami` and in `CurrentCaller`.
- **What Spring stores:** The context of the current thread. The default strategy is a `ThreadLocal`: each thread has its own slot.
- **Why it matters:** It lets code deep in a service read the caller without passing it through every method. It also explains the limits: another thread has another slot.
- **Common mistake:** Reading it in code that runs on another thread (`@Async`, a thread pool, `CompletableFuture.supplyAsync`) and getting `null`. Module 20 shows the strategies that hand the context over.

#### Current user: Authentication, Principal and @AuthenticationPrincipal

- **What you see:** Three kinds of controller parameter: `Authentication authentication` in `MeController`, `Principal principal` in `SupportController`, `@CurrentUser UserDetails user` on the account pages.
- **What Spring stores:** Nothing new. Spring MVC reads the SecurityContext of the request and hands over the whole `Authentication` (which also is a `Principal`) or only its principal.
- **Why it matters:** Controllers stay free of static calls and are easy to test. The parameter type documents what the method needs.
- **Common mistake:** Assuming the principal is always a `UserDetails`. It is whatever the provider put there; for our API keys it is a `String`, and the parameter resolves to `null`.

#### SecurityContextRepository

- **What you see:** The web chain remembers alice after one form login; the API chain forgets every caller after each request.
- **What Spring stores:** On the web chain, the context in the HTTP session under `SPRING_SECURITY_CONTEXT` (`HttpSessionSecurityContextRepository`). On the stateless API chain, only in a request attribute that dies with the request.
- **Why it matters:** It decides whether an application is stateful (sessions, cookies) or stateless (credentials on every request, later tokens).
- **Common mistake:** Setting the context by hand in a login endpoint and forgetting to save it: the next request is anonymous again.

#### Role and authority

- **What you see:** `roles: ["ADMIN","USER"]` and `authorities: ["FACTOR_PASSWORD","REPORT_EXPORT","ROLE_ADMIN","ROLE_USER"]` for bob.
- **What Spring stores:** A collection of `GrantedAuthority` objects, each one a string. A role is an authority named `ROLE_` plus the role name. `FACTOR_PASSWORD` is added by Spring Security 7 to record how the caller logged in.
- **Why it matters:** Roles group people (customer, support, administrator). Authorities can name single permissions (export orders) that are granted independently of the role.
- **Common mistake:** Mixing the two spellings: `authorities("ADMIN")` with `hasRole("ADMIN")`, or `roles(...)` followed by `authorities(...)` on the same builder.

#### AuthenticationEntryPoint

- **What you see:** Every 401 of the API: problem+json and the Basic challenge. On the web chain: a redirect to `/login`.
- **What Spring stores:** Nothing. It is a strategy object, called with the request, the response and the `AuthenticationException` that explains why authentication is needed.
- **Why it matters:** It is the one place that decides how a chain asks a client to authenticate: a header challenge for an API, a login page for a browser.
- **Common mistake:** Configuring it on `exceptionHandling()` only. Login filters that detect wrong credentials have their own reference to an entry point or a failure handler.

#### AccessDeniedHandler

- **What you see:** Every 403 of the API: problem+json. On the web chain: the access-denied page.
- **What Spring stores:** Nothing. It is called with the `AccessDeniedException`, which may be an authorization refusal or a `CsrfException`.
- **Why it matters:** It answers a known caller who may not proceed. It must never reveal the rule that refused the request.
- **Common mistake:** Expecting it to run for anonymous callers. For them a refusal means "log in", which is the entry point's job.

#### spring-security-test

- **What you see:** `@WithMockUser`, `@WithUserDetails`, `@WithAnonymousUser`, and the MockMvc helpers `user()`, `anonymous()`, `httpBasic()`, `formLogin()`, `logout()`, `csrf()`, `authenticated()`.
- **What Spring stores:** The annotations put a ready-made context into a test copy of the holder (`TestSecurityContextHolder`) before the test method; MockMvc hands it to the filter chain. The request helpers change only the request.
- **Why it matters:** Authorization can be tested without knowing passwords; authentication can be tested with real credentials, both through the real filters.
- **Common mistake:** Using a pretend user to test a login, or forgetting `csrf()` on a POST.

### The life of a SecurityContext

```mermaid
flowchart TB
    START["Request arrives"] --> LOAD["SecurityContextHolderFilter<br/>loads a context from the repository"]
    LOAD --> EMPTY{"Saved context found?"}
    EMPTY -- "yes (web chain, session)" --> AUTH["Context holds the saved Authentication"]
    EMPTY -- "no" --> NEW["Empty context"]
    NEW --> LOGIN{"A login filter succeeds?"}
    LOGIN -- "yes" --> AUTH
    LOGIN -- "no credentials" --> ANON["AnonymousAuthenticationFilter<br/>sets AnonymousAuthenticationToken"]
    LOGIN -- "wrong credentials" --> FAIL["entry point: 401"]
    AUTH --> USE["rules, controllers, services read it"]
    ANON --> USE
    USE --> SAVE{"Web chain login?"}
    SAVE -- "yes" --> SESSION["saved in the HTTP session"]
    SAVE -- "no" --> CLEAR["cleared at the end of the request"]
    SESSION --> CLEAR
```

*Figure 7.1 - State diagram of a SecurityContext during one request.*

Every path ends in "cleared". Whether the next request starts with a context depends only on the "saved in the HTTP session" box, and that box exists only on the web chain.

> **Checkpoint #7**
>
> **Question.** bob's `/api/me` shows `FACTOR_PASSWORD`, his `/api/me/account` does not. Both read "the current user". Where does the difference come from?
>
> **Answer.** `/api/me` reads the `Authentication`, which the provider built at login time: it holds the stored authorities *plus* the factor that records how bob logged in. `/api/me/account` reads the principal, which is the `UserDetails` object from the user store, and the store knows nothing about how bob logged in today.

## 8. Source Code Deep Dive

### Component diagram

```mermaid
flowchart TB
    subgraph ERR["Error answers of the API chain"]
        direction TB
        SC["SecurityConfig"] --> KF["API key filter<br/>AuthenticationEntryPointFailureHandler"]
        SC --> EP["ProblemDetails<br/>AuthenticationEntryPoint"]
        SC --> AD["ProblemDetails<br/>AccessDeniedHandler"]
        KF --> EP
        EP --> PR["ProblemResponses<br/>JsonMapper"]
        AD --> PR
    end
    subgraph CUR["Current user"]
        direction TB
        MC["MeController, WebController<br/>Authentication, @CurrentUser"]
        PC["PartnerController<br/>ReportExportController"] --> RS["ReportService"] --> CC["CurrentCaller"] --> SCH["SecurityContextHolder"]
        SUP["SupportController<br/>Principal"]
    end
    ERR ~~~ CUR
```

*Figure 8.1 - Component diagram of the classes that are new or changed in 01.09.*

Two groups appear. On top, the error answers: the configuration creates the entry point and the handler, both delegate the writing to `ProblemResponses`. Below, the current user: controllers get it as a parameter, services through `CurrentCaller`.

#### MeController

- **Purpose:** Shows the current caller as the SecurityContext holds it.
- **Responsibilities:** `me(Authentication)` describes the `Authentication`; `account(@CurrentUser UserDetails)` describes the stored user or answers 404 for API clients.
- **Dependencies:** None injected. Everything arrives as a method parameter.
- **Lifecycle:** Singleton bean; the parameters are resolved anew for every request.
- **Design decisions:** The roles are derived from the authorities by stripping the prefix, to make the convention visible. `@Parameter(hidden = true)` keeps the security parameters out of Swagger UI, which would otherwise offer them as request fields.

#### CurrentUser

- **Purpose:** Our name for `@AuthenticationPrincipal`.
- **Responsibilities:** None of its own: it carries `@AuthenticationPrincipal`, which Spring finds as a meta-annotation.
- **Design decisions:** One place to change later, for example to add `errorOnInvalidType = true` or an expression. Controllers import our annotation, not Spring Security.

#### CurrentCaller

- **Purpose:** The current caller for code that is not a controller.
- **Methods:** `authentication()` returns the raw object or `null`; `isLoggedIn()` is false for anonymous callers and outside a request; `name()`; `hasRole(role)` adds the prefix; `hasAuthority(authority)` compares exactly.
- **Lifecycle:** Singleton. It keeps no state: every call reads the holder of the calling thread.
- **Design decisions:** The only static call to `SecurityContextHolder` in new code. A service that depends on `CurrentCaller` can be tested with `@WithMockUser` or with a mock.

#### ReportService

- **Purpose:** Writes the partner report and the order export for the current caller.
- **Dependencies:** `CurrentCaller`.
- **Relationships:** Used by `PartnerController` and `ReportExportController`. It does not check roles: the URL rules did that before the controller was called.

#### Roles

- **Purpose:** Every role and authority name as a constant: `USER`, `ADMIN`, `SUPPORT`, `PARTNER`, `REPORT_EXPORT`, and `ROLE_PREFIX`.
- **Design decisions:** Roles without the prefix (as `roles()` and `hasRole()` expect), the authority in full (as `hasAuthority()` expects). `UserConfig` and `SecurityConfig` use the same constants, so a rename cannot leave one side behind.

#### ProblemResponses

- **Purpose:** Writes an RFC 9457 body into a raw `HttpServletResponse`.
- **Method:** `write(request, response, status, detail)`: sets the status and `application/problem+json`, then serializes `type`, `title`, `status`, `detail` and `instance`.
- **Dependencies:** Spring Boot's `JsonMapper` bean (Jackson 3).
- **Design decisions:** A bean, so the JSON settings are the application's own. The entry point and the handler run before Spring MVC, where no message converter is available.

#### ProblemDetailsAuthenticationEntryPoint

- **Purpose:** Every 401 of the API chain.
- **Method:** `commence(request, response, exception)`: adds `WWW-Authenticate` unless the request comes from a browser script, then writes "required" for an `InsufficientAuthenticationException` and "refused" for everything else.
- **Lifecycle:** Created once in `SecurityConfig`, shared by `httpBasic()`, the API key filter's failure handler and `exceptionHandling()`.
- **Design decisions:** Not a bean: the web chain must not pick it up. The two detail texts are package-visible constants, so the tests compare against the same strings.

#### ProblemDetailsAccessDeniedHandler

- **Purpose:** Every 403 of the API chain.
- **Method:** `handle(request, response, exception)`: a CSRF detail for a `CsrfException`, a general detail for everything else.
- **Design decisions:** Never names the rule or the missing role. The `AUTHORIZATION denied` log line of 01.02 keeps the details for the operators.

#### SecurityConfig (changed)

- **Purpose:** The two chains, now with rules for the new roles, and with error answers.
- **API chain:** New rules for `/api/me/**`, `/api/support/**` and `/api/reports/export`; the entry point on `httpBasic()` and `exceptionHandling()`; the access denied handler; `AuthenticationEntryPointFailureHandler` on the API key filter.
- **Web chain:** `/admin` for `ROLE_ADMIN`, `/access-denied` open, `accessDeniedPage(...)`. The entry point stays the default of `formLogin()`.
- **Design decisions:** Entry point and handler are created inside the API chain's bean method, so each chain owns its own error answers.

#### UserConfig, WebController, PartnerController (changed)

- **UserConfig:** New user dave (`ROLE_SUPPORT`); bob written with `authorities(...)` to add `REPORT_EXPORT`.
- **WebController:** `/account` reads `@CurrentUser UserDetails`; new `/admin`, `/access-denied` (every method, status 403) and `POST /account/newsletter`.
- **PartnerController:** Delegates to `ReportService`, which names the caller.

## 9. Spring Security Internals

### The security flow

```mermaid
flowchart TB
    REQ["GET /api/admin/report"] --> SCHF["SecurityContextHolderFilter<br/>repository: nothing saved (stateless)"]
    SCHF --> CSRF["CsrfFilter<br/>GET: nothing to check"]
    CSRF --> KEY["AuthenticationFilter (API key)<br/>no header: skip"]
    KEY --> BASIC["BasicAuthenticationFilter<br/>alice: ProviderManager, context set"]
    BASIC -- "wrong password" --> EP["AuthenticationEntryPoint: 401"]
    BASIC --> ANON["AnonymousAuthenticationFilter<br/>already authenticated: skip"]
    ANON --> ETF["ExceptionTranslationFilter<br/>try: next filter"]
    ETF --> AZ["AuthorizationFilter<br/>hasRole ADMIN? alice: no"]
    AZ -- "AccessDeniedException" --> ETF
    ETF -- "anonymous caller" --> EP
    ETF -- "known caller" --> AD["AccessDeniedHandler: 403"]
    AZ -- "granted" --> MVC["DispatcherServlet, controller"]
    MVC --> CLR["finally: SecurityContextHolderFilter clears the holder"]
    AD --> CLR
    EP --> CLR
```

*Figure 9.1 - Security flow of the API chain: where the context is set, where it is read, and who writes each error.*

The flow has one success exit and three error exits. The entry point is reached from two places (a login filter, and the `ExceptionTranslationFilter`), the access denied handler from one in this request (and from the `CsrfFilter` for unsafe methods). Every exit passes through the `finally` block of the `SecurityContextHolderFilter`.

### The filter chain

The filters of the API chain did not change since 01.08. What changed is what some of them call.

| # | Filter |
|---|---|
| 1 | `DisableEncodeUrlFilter` |
| 2 | `WebAsyncManagerIntegrationFilter` |
| 3 | **`SecurityContextHolderFilter`** |
| 4 | `HeaderWriterFilter` |
| 5 | **`CsrfFilter`** |
| 6 | `LogoutFilter` |
| 7 | **`AuthenticationFilter`** |
| 8 | **`BasicAuthenticationFilter`** |
| 9 | `RequestCacheAwareFilter` |
| 10 | `SecurityContextHolderAwareRequestFilter` |
| 11 | `AnonymousAuthenticationFilter` |
| 12 | `SessionManagementFilter` |
| 13 | **`ExceptionTranslationFilter`** |
| 14 | **`AuthorizationFilter`** |

*API chain, 14 filters. Green: the filters of this tutorial. 3 loads and clears the SecurityContext. 5 calls the AccessDeniedHandler for a missing CSRF token. 7 and 8 call the AuthenticationEntryPoint for wrong credentials. 13 chooses between entry point and handler when 14 refuses. Bold: the filters used in this tutorial.*

*Figure 9.2 - Filter chain of the API chain.*

The web chain has 15 filters. It has the same 3, 5, 13 and 14, a `UsernamePasswordAuthenticationFilter` instead of 7 and 8, and the default login and logout page filters. Its entry point is a `LoginUrlAuthenticationEntryPoint`, its handler an `AccessDeniedHandlerImpl` with an error page.

### How the SecurityContextHolderFilter works

```java
// simplified from SecurityContextHolderFilter
Supplier<SecurityContext> deferred = securityContextRepository.loadDeferredContext(request);
try {
    securityContextHolderStrategy.setDeferredContext(deferred);
    chain.doFilter(request, response);
} finally {
    securityContextHolderStrategy.clearContext();
}
```

Two details matter. The context is *deferred*: the repository is only asked when somebody reads the context, so a stateless request never touches a session. And the holder is cleared in a `finally` block. Tomcat reuses threads, so without that line the next request on this thread could see alice's login. The filter does not save anything. Each login filter saves the context it created through its own repository: the form login into the session, the API key and Basic filters only into a request attribute that disappears with the request.

| Chain | Repository | Load | Save |
| --- | --- | --- | --- |
| API (`STATELESS`) | `RequestAttributeSecurityContextRepository` | request attribute (empty at the start) | request attribute, gone with the request |
| web | `DelegatingSecurityContextRepository`: session and request attribute | `SPRING_SECURITY_CONTEXT` in the session | in the session, after the form login |

### How a controller parameter is resolved

Spring MVC asks a list of argument resolvers for every parameter.

- `Authentication` and `Principal` are resolved by Spring MVC's `ServletRequestMethodArgumentResolver` from `request.getUserPrincipal()`. Spring Security wraps every request (filter 10, `SecurityContextHolderAwareRequestFilter`) so that this method returns the `Authentication` from the holder, or `null` for an anonymous caller.
- `@AuthenticationPrincipal`, also as a meta-annotation, is resolved by Spring Security's `AuthenticationPrincipalArgumentResolver`. It reads `getPrincipal()` from the holder and returns it if it fits the parameter type, otherwise `null` (or an exception with `errorOnInvalidType = true`).

### Inside the ExceptionTranslationFilter

```java
// simplified
try {
    chain.doFilter(request, response);               // AuthorizationFilter and everything behind it
} catch (AuthenticationException ex) {
    sendStartAuthentication(request, response, ex);  // entry point
} catch (AccessDeniedException ex) {
    Authentication caller = holder.getContext().getAuthentication();
    if (trustResolver.isAnonymous(caller) || trustResolver.isRememberMe(caller)) {
        sendStartAuthentication(request, response,
                new InsufficientAuthenticationException("Full authentication is required ..."));
    } else {
        accessDeniedHandler.handle(request, response, ex);
    }
}
```

This is where an `AccessDeniedException` becomes a 401 or a 403. It also explains the `MISSING` detail of our entry point: the `InsufficientAuthenticationException` is created right here. The filter only catches exceptions thrown *behind* it. The login filters (7 and 8) and the `CsrfFilter` (5) run before it, which is why they need their own references to the entry point and the handler.

`sendStartAuthentication` also clears the context and, on the web chain, saves the request in the `RequestCache`, so that after the login the browser is sent back to the page it wanted (module 02).

### Sequence of a refused request

```mermaid
sequenceDiagram
    participant C as alice
    participant H as SecurityContext<br/>HolderFilter
    participant B as BasicAuth<br/>Filter
    participant E as ExceptionTranslation<br/>Filter
    participant Z as Authorization<br/>Filter
    participant D as AccessDenied<br/>Handler
    C->>H: GET /api/admin/report
    H->>B: empty context
    B->>B: login OK
    B->>E: context: alice
    E->>Z: try
    Z-->>E: AccessDeniedException
    E->>E: anonymous? no
    E->>D: handle
    D-->>C: 403 problem+json
    H->>H: clearContext()
```

*Figure 9.3 - Sequence of alice's request to the admin report.*

### Sequence of a wrong API key

```mermaid
sequenceDiagram
    participant C as script
    participant K as API key<br/>filter
    participant M as Provider<br/>Manager
    participant F as EntryPoint<br/>FailureHandler
    participant P as ProblemDetails<br/>EntryPoint
    C->>K: GET /api/hello, revoked key
    K->>M: authenticate
    M-->>K: DisabledException
    K->>F: on failure
    F->>P: commence
    P-->>C: 401 problem+json
```

*Figure 9.4 - Sequence of a refused API key. The request never reaches the ExceptionTranslationFilter.*

### How spring-security-test reaches the filters

`@AutoConfigureMockMvc` builds MockMvc with Spring Security's configurer, so every request passes through the real `FilterChainProxy`. A test annotation such as `@WithMockUser` is read by a test execution listener before the test method. It creates a `SecurityContext` and stores it in the `TestSecurityContextHolder`. For every MockMvc request, a request post processor copies that context into a test `SecurityContextRepository`, so the `SecurityContextHolderFilter` loads it like a saved context. That is why a pretend user works even on the stateless API chain, and why the login filters have nothing to do.

`httpBasic()`, `formLogin()` and `csrf()` are simpler: they only change the request (a header, form fields, a token). `csrf()` also makes the CSRF token repository accept that token.

### Watching it with TRACE

With `logging.level.org.springframework.security=TRACE`, alice's request to the admin report shows the decision:

```text
Invoking BasicAuthenticationFilter (8/14)
Found username 'alice' in Basic Authorization header
Authenticating request with DaoAuthenticationProvider (1/2)
Set SecurityContextHolder to UsernamePasswordAuthenticationToken [Principal=...User [Username=alice, ...
Invoking ExceptionTranslationFilter (13/14)
Invoking AuthorizationFilter (14/14)
Checking authorization on GET /api/admin/report using AuthorityAuthorizationManager[authorities=[ROLE_ADMIN]]
Sending UsernamePasswordAuthenticationToken [...] to access denied handler since access is denied
```

And an anonymous request to `/api/hello`:

```text
Set SecurityContextHolder to AnonymousAuthenticationToken [Principal=anonymousUser, ...
Sending AnonymousAuthenticationToken [...] to authentication entry point since access is denied
```

> **Checkpoint #8**
>
> **Question.** Why can't a `@RestControllerAdvice` with an `@ExceptionHandler(AccessDeniedException.class)` replace our `AccessDeniedHandler` for URL rules?
>
> **Answer.** The `AuthorizationFilter` throws before the request reaches the `DispatcherServlet`, and the `ExceptionTranslationFilter` handles the exception right there. Spring MVC never sees it, so no `@ExceptionHandler` is consulted. An advice would only catch exceptions thrown inside controllers, for example by method security (module 07), and even there it would compete with the filter.

## Part 4 · Produce

The mistakes to avoid, what changes in production, and the questions you will be asked about it.

## 10. Common Mistakes

### 1 · Casting the principal without looking

> **❌ Wrong approach**
>
> ```java
UserDetails user = (UserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
return "Report for " + user.getUsername();
```

**Why it happens.** In most tutorials the principal is always a `UserDetails`. **Risk.** The partner's script logs in with an API key, its principal is a `String`, and the request ends in a `ClassCastException` and a 500. For an anonymous caller the principal is the string `"anonymousUser"`.

> **✅ Correct approach**
>
> ```text
return "Report for " + currentCaller.name();          // Authentication.getName() works for every login
// or, in a controller that really needs the stored user:
public ResponseEntity<?> account(@CurrentUser UserDetails user) { if (user == null) ... }
```

**Verification.** `theServiceLayerSeesTheSameCaller` and `currentUserIsNullForAnApiClient` in `CurrentUserTests`.

### 2 · Setting the context and expecting it to stay

> **❌ Wrong approach**
>
> ```text
Authentication result = authenticationManager.authenticate(attempt);
SecurityContextHolder.getContext().setAuthentication(result);   // "now the user is logged in"
```

**Why it happens.** The holder looks like the place where logins live. **Risk.** The context is cleared at the end of the request. Nothing saved it, so the next request is anonymous. Worse, writing into the shared context object instead of a new one can leak into other code that holds a reference to it.

> **✅ Correct approach**
>
> ```text
SecurityContext context = securityContextHolderStrategy.createEmptyContext();
context.setAuthentication(result);
securityContextHolderStrategy.setContext(context);
securityContextRepository.saveContext(context, request, response);   // only if it must survive
```

**Verification.** `theNextApiRequestIsAnonymousAgain` shows the stateless behaviour; for a stateful login, the session holds `SPRING_SECURITY_CONTEXT` as in `theWebChainSavesTheContextInTheSession`. Custom login endpoints that save the context are built in module 02.

### 3 · roles() and authorities() on the same builder

> **❌ Wrong approach**
>
> ```text
User.withUsername("bob").password(BOB_HASH)
        .roles("USER", "ADMIN")
        .authorities("REPORT_EXPORT")
        .build();
```

**Why it happens.** The two methods read like "add roles" and "add authorities". **Risk.** Each one *replaces* the list. bob ends up with only `REPORT_EXPORT` and loses the admin area without any error.

> **✅ Correct approach**
>
> ```text
.authorities("ROLE_USER", "ROLE_ADMIN", "REPORT_EXPORT")
```

**Verification.** `rolesAndAuthoritiesReplaceEachOther` in `RolesTests`; `GET /api/me/account` as bob lists all three.

### 4 · The prefix in the wrong place

> **❌ Wrong approach**
>
> ```java
.requestMatchers("/api/admin/**").hasRole("ROLE_ADMIN")       // startup fails
User.withUsername("bob").authorities("ADMIN")                  // no ROLE_ prefix: hasRole("ADMIN") says 403
```

**Why it happens.** Some helpers add `ROLE_`, others do not. **Risk.** The first line stops the application with `IllegalArgumentException`; the second gives a 403 that looks like a missing permission.

> **✅ Correct approach**
>
> ```text
hasRole(Roles.ADMIN)                          // "ADMIN", Spring adds ROLE_
.roles(Roles.ADMIN) or .authorities(Roles.ROLE_PREFIX + Roles.ADMIN)
```

**Verification.** `hasRoleRefusesThePrefix` and `anAuthorityWithoutThePrefixIsNoRole`.

### 5 · An entry point in one place only

> **❌ Wrong approach**
>
> ```java
http.httpBasic(Customizer.withDefaults())
    .exceptionHandling(e -> e.authenticationEntryPoint(entryPoint));
```

**Why it happens.** `exceptionHandling()` sounds like "all exceptions". **Risk.** Anonymous callers get the new problem+json, but a wrong password is answered by the default entry point of `httpBasic()`, and a wrong API key by the default failure handler: three shapes again.

> **✅ Correct approach**
>
> ```text
.httpBasic(basic -> basic.realmName(REALM).authenticationEntryPoint(entryPoint))
.exceptionHandling(e -> e.authenticationEntryPoint(entryPoint).accessDeniedHandler(handler))
apiKeyFilter.setFailureHandler(new AuthenticationEntryPointFailureHandler(entryPoint));
```

**Verification.** `AuthenticationEntryPointTests` checks the same body for the anonymous caller, a wrong password, a locked account and a wrong key.

### 6 · Error bodies that explain too much

> **❌ Wrong approach**
>
> ```text
problems.write(request, response, HttpStatus.UNAUTHORIZED, authException.getMessage());
// "User account is locked", "Bad credentials", "API key of partner-reports-2025 was revoked"
problems.write(request, response, HttpStatus.FORBIDDEN, "Requires ROLE_ADMIN");
```

**Why it happens.** Detailed errors feel helpful. **Risk.** "Locked" confirms that the account exists and that the password was right; "revoked" names a client; "Requires ROLE_ADMIN" documents the rules. All of it helps an attacker (OWASP: user enumeration, information exposure).

> **✅ Correct approach**
>
> ```text
String detail = authException instanceof InsufficientAuthenticationException ? MISSING : REFUSED;
```

**Verification.** `lockedAccountLooksExactlyLikeAWrongPassword` and `theAnswerDoesNotNameTheMissingRole`. The reasons stay in the log, for the operators.

### 7 · Testing logins with pretend users

> **❌ Wrong approach**
>
> ```java
@Test
@WithMockUser(username = "alice")
void aliceCanLogIn() throws Exception {
    mockMvc.perform(get("/api/hello")).andExpect(status().isOk());
}
```

**Why it happens.** `@WithMockUser` is the first tool people learn. **Risk.** The test passes even if alice's hash is wrong, the password encoder is missing, or the provider was removed: no login happens.

> **✅ Correct approach**
>
> ```java
mockMvc.perform(get("/api/hello").with(httpBasic("alice", "alice-password")))
        .andExpect(authenticated().withUsername("alice"));
```

**Verification.** Break bob's hash in `UserConfig`: `ModuleMatrixTests` fails at once, while a `@WithMockUser(roles = "ADMIN")` test stays green.

### 8 · Turning off CSRF to make a test pass

> **❌ Wrong approach**
>
> ```text
.csrf(csrf -> csrf.disable())   // "the POST test returned 403"
```

**Why it happens.** The test failed with 403 and the cause was not obvious. **Risk.** The web chain uses a session cookie, so without CSRF protection any website can make a logged-in browser send that POST (module 15).

> **✅ Correct approach**
>
> ```java
mockMvc.perform(post("/account/newsletter").with(csrf()))
```

**Verification.** `csrfAddsAValidTokenToAPost` and `csrfUseInvalidTokenProvesTheProtection`.

## 11. Production Considerations

### Security risks and best practices

- **Uniform errors.** One shape for every 401 and every 403, with no reason and no rule in the body. Keep the reasons in the log, which is protected.
- **Least privilege with authorities.** Give single permissions such as `REPORT_EXPORT` to the people who need them, instead of creating a role for each one or granting everything to administrators.
- **Deny by default.** Keep `anyRequest().authenticated()` as the last rule, and the matrix test that fails when a new endpoint is open by accident.
- **Clear the context.** Never replace the `SecurityContextHolderFilter` or keep a reference to a context after the request; thread reuse would leak logins between users.
- **Keep the challenge honest.** The `WWW-Authenticate` header should announce only login methods the API accepts. Leave it out for browser scripts, which would otherwise show the browser's login dialog.

### Performance

Reading the `SecurityContextHolder` is a `ThreadLocal` lookup and costs nothing measurable. The error answers are a few hundred bytes of JSON. The real cost on the API chain is still the BCrypt check on every Basic request (01.04): this is why module 03 moves to tokens. On the web chain the context is read from the session; with sessions stored outside the JVM (module 11) that is one lookup per request.

### Scalability

The API chain is stateless: any instance can serve any request, which is ideal behind a load balancer. The web chain keeps the context in the HTTP session, which lives in one JVM. With several instances, either use sticky sessions or move the sessions to a shared store such as Spring Session with JDBC or Redis (module 11).

### Observability, logging and monitoring

- Log the reason of every authentication failure and every authorization denial, with the principal name (masked for API keys, 01.08), the method and the path. Our `SecurityEventLogger` already does this.
- Count 401 and 403 responses per endpoint and per client. A sudden rise in 401 suggests credential stuffing (module 12); a rise in 403 suggests a broken client or a rule that changed.
- Never log the `Authorization` header, API keys, session ids or CSRF tokens.
- Put the current user's name into the log context (MDC) once per request, so every log line of the request carries it (module 29).

### Containerization and cloud deployment

Nothing changes in the image: the Dockerfile still runs the packaged jar as a non-root user. Behind a reverse proxy or API gateway, make sure the gateway forwards the `WWW-Authenticate` header and does not replace the problem+json bodies with its own error pages. If the gateway authenticates the caller itself, the application must still build its own `SecurityContext` from what the gateway forwards (module 09).

### Configuration and secrets

Role and authority names are code, not configuration: they belong in a class like `Roles`, versioned with the rules that use them. Which *user* holds which authority is data and moves to the database in module 02 and modules 05 and 06. The realm name and the error texts may be configuration if several applications share them.

### Maintenance and upgrades

- Spring Security 7 adds factor authorities such as `FACTOR_PASSWORD`. Code that lists "all authorities" (like `/api/me`) or compares the list exactly must expect them; rules that check one authority are unaffected.
- Keep the module matrix test. It is the safety net for every upgrade: a changed default in a new Spring Security version shows up as a changed cell.
- Prefer the public extension points used here (entry point, access denied handler, failure handler, `@AuthenticationPrincipal`) over subclassing Spring's filters; they stay stable across versions.

## 12. Interview Preparation

### Beginner questions

**1. What is the SecurityContext?**

**Short answer:** The holder of the current caller's `Authentication` during a request.

**Detailed explanation:** A login filter puts the authenticated token into it; the authorization rules and the application code read it. The `SecurityContextHolder` keeps it per thread.

**Real-world context:** Every "my orders" endpoint reads the current user from it, directly or through a controller parameter.

**2. How does a controller get the logged-in user?**

**Short answer:** With an `Authentication` or `Principal` parameter, or with `@AuthenticationPrincipal` for the principal itself.

**Detailed explanation:** Spring MVC resolves these parameters from the SecurityContext of the request. `@AuthenticationPrincipal` returns `null` if the principal does not fit the declared type.

**Real-world context:** `MeController` uses an `Authentication` parameter; the account pages use `@CurrentUser UserDetails`.

**3. What is the difference between 401 and 403?**

**Short answer:** 401: you are not authenticated. 403: you are authenticated but not allowed.

**Detailed explanation:** In Spring Security the `AuthenticationEntryPoint` produces the first, the `AccessDeniedHandler` the second. The `ExceptionTranslationFilter` chooses between them for a refused request.

**Real-world context:** A mobile app shows the login screen for 401, and an "access denied" message for 403.

### Intermediate questions

**4. What is the difference between a role and an authority?**

**Short answer:** Both are `GrantedAuthority` strings; a role is an authority with the prefix `ROLE_`.

**Detailed explanation:** `roles("ADMIN")` stores `ROLE_ADMIN`; `hasRole("ADMIN")` checks `ROLE_ADMIN`; `hasAuthority` checks the exact string. Roles usually group people, authorities name single permissions.

**Real-world context:** bob has the roles USER and ADMIN plus the authority `REPORT_EXPORT`.

**5. Why is the login of a stateless API forgotten after each request?**

**Short answer:** Its `SecurityContextRepository` saves the context only in a request attribute.

**Detailed explanation:** The `SecurityContextHolderFilter` loads a context at the start of each request from the repository. For a `STATELESS` chain nothing is ever saved across requests, so each request must authenticate again. The web chain saves the context in the session.

**Real-world context:** APIs send credentials or tokens on every request; websites use a session cookie.

**6. When does @WithMockUser fit, and when httpBasic()?**

**Short answer:** `@WithMockUser` for authorization rules, `httpBasic()` for authentication.

**Detailed explanation:** `@WithMockUser` puts a ready-made context in place; no filter checks a password. `httpBasic()` sends a real header, so the filter, the manager, the provider and the encoder all run.

**Real-world context:** Role tests use pretend users; the module matrix uses real logins.

### Senior questions

**7. Which components can call the AuthenticationEntryPoint, and why does that matter?**

**Short answer:** The `ExceptionTranslationFilter`, the login filters (such as `BasicAuthenticationFilter`), and failure handlers such as `AuthenticationEntryPointFailureHandler`.

**Detailed explanation:** The login filters run before the `ExceptionTranslationFilter`, so their failures never reach it. A custom entry point must be set on each of them, or the API answers some 401s with a default.

**Real-world context:** In 01.08 the API answered 401 in three shapes for exactly this reason.

**8. How does the SecurityContextHolder behave with @Async or virtual threads?**

**Short answer:** The default `ThreadLocal` strategy does not cross thread boundaries.

**Detailed explanation:** Code on another thread sees an empty context unless the task is wrapped (`DelegatingSecurityContextRunnable`, `DelegatingSecurityContextExecutor`) or a different strategy is chosen. Each virtual thread has its own `ThreadLocal`, so the same rule applies.

**Real-world context:** An e-mail sent asynchronously "on behalf of the user" needs the context handed over explicitly (module 20).

**9. What should a 401 or 403 body contain?**

**Short answer:** A stable, machine-readable shape (RFC 9457) and as little detail as possible.

**Detailed explanation:** "Missing" versus "refused" helps the client; "locked", "disabled", "unknown user" or the name of the missing role help an attacker. The reason goes into the log with a correlation id.

**Real-world context:** Our entry point distinguishes only `InsufficientAuthenticationException` from everything else.

### Architect questions

**10. How would you design roles and permissions for a growing product?**

**Short answer:** Few, stable roles for groups of people; fine-grained authorities for actions; rules that check authorities.

**Detailed explanation:** Map roles to permissions in data (module 06) or with a role hierarchy (module 05), so a new permission does not need a new role. Keep the names in code constants and cover them with a matrix test.

**Real-world context:** `REPORT_EXPORT` is granted to bob today; tomorrow it may belong to a finance role without changing the rule.

**11. Where should error answers be defined in a system with several services and a gateway?**

**Short answer:** One documented problem+json contract, implemented in each service's entry point and handler, and passed through unchanged by the gateway.

**Detailed explanation:** A shared library can provide the entry point and handler, but each service still decides its own chains. The gateway must not hide the challenge or rewrite bodies.

**Real-world context:** Module 19 builds such a system.

**12. How do you keep security rules from silently regressing?**

**Short answer:** An access matrix test that runs on every build, with real logins.

**Detailed explanation:** A parameterized test with one row per caller and one column per endpoint makes every rule visible and every change reviewable. Add a row for each new role and a column for each new endpoint; a default-deny rule makes forgotten endpoints fail closed.

**Real-world context:** `ModuleMatrixTests` covers 11 callers on 8 endpoints; module 22 extends this to whole systems.

## Part 5 · Practice

Change, break, fix and extend the project, then look back at module 01 and ahead to module 02.

## 13. Hands-On Exercises

Each exercise starts from the finished project. Run `./mvnw test` before and after; undo the changes of an exercise before starting the next one.

#### Exercise 1 · Forget one entry point (Break)

**Goal.** See mistake 5 of Chapter 10.

**Hints.** In `SecurityConfig`, replace `.httpBasic(basic -> basic.realmName(REALM).authenticationEntryPoint(entryPoint))` with `.httpBasic(basic -> basic.realmName(REALM))`. Call `/api/hello` without credentials, then with a wrong password.

**Expected result.** The anonymous call still gets problem+json. The wrong password gets Spring Boot's error JSON with `timestamp` and `path` again. `wrongPasswordGetsTheSameShape` fails.

#### Exercise 2 · Lose bob's roles (Break)

**Goal.** See that `roles()` and `authorities()` replace each other.

**Hints.** Write bob as `.roles(Roles.USER, Roles.ADMIN).authorities(Roles.REPORT_EXPORT)`. Call `/api/me` and `/api/admin/report` as bob.

**Expected result.** bob's authorities are `FACTOR_PASSWORD` and `REPORT_EXPORT` only; the admin report answers 403. The bob row of `ModuleMatrixTests` fails and shows which cells changed.

#### Exercise 3 · A greeting with the name (Modify)

**Goal.** Use the current user in an existing endpoint.

**Hints.** Change `AccessController.hello()` so that it answers "Hello alice, you are authenticated!". Use a `Principal` or `Authentication` parameter, not a static call. Update the tests that check the old text.

**Expected result.** alice, bob and the API key client each see their own name. The script sees `partner-reports`.

#### Exercise 4 · Leaky error messages (Fix)

**Goal.** Recognise and repair an entry point that tells too much.

**Hints.** Change the entry point to write `authException.getMessage()` as the detail. Call `/api/hello` as frank and with the revoked key, and read the answers as an attacker would. Then restore the two fixed texts.

**Expected result.** Before the fix, frank's answer says the account is locked, and the revoked key's answer names the client `partner-reports-2025`. After the fix, both say "The credentials were refused." and `lockedAccountLooksExactlyLikeAWrongPassword` passes again.

#### Exercise 5 · A test that tests nothing (Fix)

**Goal.** Turn a pretend-user test into a real login test.

**Hints.** Write a test `@WithMockUser(username = "erin") void erinCanLogIn()` that calls `/api/me`. Change erin's hash in `UserConfig` to bob's hash: the test stays green. Rewrite it with `httpBasic("erin", "bücher:2026")` and `authenticated().withUsername("erin")`.

**Expected result.** The rewritten test fails with the wrong hash and passes with the right one. Restore erin's hash.

#### Exercise 6 · A warehouse role (Extend)

**Goal.** Add a role, a user, a rule and a matrix row.

**Hints.** Add `WAREHOUSE` to `Roles`, a user `gina` with that role (generate a BCrypt hash with the `EncodePasswordRunner` of 01.04 or a test), an endpoint `GET /api/warehouse/stock` with `hasAnyRole(WAREHOUSE, ADMIN)`, and a ninth column and a twelfth row in `ModuleMatrixTests`.

**Expected result.** gina gets 200 on the stock and 403 everywhere a role is needed; bob gets 200 on the stock; everybody else 403 or 401.

#### Exercise 7 · Your own test annotation (Extend)

**Goal.** Make the tests speak the language of the bookshop.

**Hints.** Create `@WithSupportUser`, meta-annotated with `@Retention(RUNTIME)` and `@WithMockUser(username = "dave", roles = "SUPPORT")`. Use it in two tests of `RolesTests`.

**Expected result.** The tests pass, and a reader sees the business role instead of a list of attributes. Module 22 builds custom `@WithSecurityContext` annotations for richer principals.

#### Exercise 8 · The caller on another thread (Break)

**Goal.** See the limit of the `ThreadLocal` strategy.

**Hints.** In `ReportService.partnerReport()`, compute the name with `CompletableFuture.supplyAsync(currentCaller::name).join()`. Call the partner report with the API key.

**Expected result.** "Partner report for nobody": the pool thread has no context. Wrap the task with `new DelegatingSecurityContextExecutor(ForkJoinPool.commonPool())` as the executor and the name comes back. Undo the change.

### Solutions

**Exercise 1:** the `BasicAuthenticationFilter` takes its entry point from `httpBasic()`, not from `exceptionHandling()`. **Exercise 2:** use `authorities("ROLE_USER", "ROLE_ADMIN", "REPORT_EXPORT")`. **Exercise 3:** `public MessageResponse hello(Principal principal)` with `principal.getName()`; the endpoint is protected, so the parameter is never null. **Exercise 4:** the `InsufficientAuthenticationException` check with the two constants. **Exercise 7:** spring-security-test finds `@WithMockUser` as a meta-annotation, like Spring MVC finds `@AuthenticationPrincipal` on `@CurrentUser`. **Exercise 8:** `CompletableFuture.supplyAsync(currentCaller::name, new DelegatingSecurityContextExecutor(ForkJoinPool.commonPool()))`.

## 14. Summary

### Back to the bookshop

The four Monday messages are answered. The partner report names the client that asked for it, because the service reads the caller from the SecurityContext. dave reads tickets and nothing else, and bob exports orders because he was given that one permission. The mobile app sees one problem+json shape for every 401 and every 403, and attackers learn nothing from it. QA writes "a SUPPORT caller gets 200" in one annotation, and a single matrix test checks every caller of the module with real logins.

### What was learned

- The `SecurityContext` holds the `Authentication` of the current request; the `SecurityContextHolder` keeps it per thread and the `SecurityContextHolderFilter` loads and clears it.
- A `SecurityContextRepository` decides whether a login survives the request: the session for the web chain, nothing for the stateless API.
- Controllers get the caller as `Authentication`, `Principal` or `@AuthenticationPrincipal`; services through the holder, wrapped in `CurrentCaller`.
- Roles are authorities with the `ROLE_` prefix; `hasRole`, `hasAnyRole` and `hasAuthority` compare strings.
- The `AuthenticationEntryPoint` writes "authenticate first", the `AccessDeniedHandler` writes "not allowed"; the `ExceptionTranslationFilter` chooses between them, and login filters call the entry point directly.
- spring-security-test has pretend users for authorization tests and real request helpers for authentication tests.

### Module 01 in one table

| Step | Tutorial | What it added to the bookshop |
| --- | --- | --- |
| 01.01 | Default Security | The starter, the generated user, the default filter chain. |
| 01.02 | Authentication vs Authorization | 401 versus 403, URL rules, the event log. |
| 01.03 | InMemoryUserDetailsManager | Real users with roles and account flags. |
| 01.04 | PasswordEncoder | BCrypt hashes and the `DelegatingPasswordEncoder`. |
| 01.05 | HTTP Basic | The `Authorization` header, the realm, the challenge. |
| 01.06 | SecurityFilterChain | An API chain and a web chain. |
| 01.07 | AuthenticationManager | Hand-built managers and a JSON login endpoint. |
| 01.08 | AuthenticationProvider | API keys with a provider of our own. |
| **01.09** | **Complete App** | **The current user, roles and authorities, 401 and 403 answers, spring-security-test.** |

### Key takeaways

- Read the current user through parameters; keep the one static call in a small bean.
- Never assume the principal's type.
- Roles for people, authorities for permissions; one class with all the names.
- Configure the entry point everywhere a 401 can start, and tell only "missing" or "refused".
- Test rules with pretend users and logins with real credentials; keep a matrix test for the whole application.

### Important classes

`SecurityContext`, `SecurityContextHolder`, `SecurityContextHolderFilter`, `SecurityContextRepository`, `HttpSessionSecurityContextRepository`, `GrantedAuthority`, `AuthorityAuthorizationManager`, `ExceptionTranslationFilter`, `AuthenticationEntryPoint`, `AccessDeniedHandler`, `AuthenticationEntryPointFailureHandler`, `InsufficientAuthenticationException`, `CsrfException`, `SecurityMockMvcRequestPostProcessors`, `SecurityMockMvcRequestBuilders`, `SecurityMockMvcResultMatchers`.

### Important annotations

`@AuthenticationPrincipal` (and our `@CurrentUser`), `@WithMockUser`, `@WithUserDetails`, `@WithAnonymousUser`, `@ParameterizedTest` with `@CsvSource`.

### Important design patterns

- **Thread-bound context**: the `SecurityContextHolder` carries the caller along the call stack without parameters.
- **Strategy**: entry point, access denied handler, failure handler and context repository are exchangeable objects behind small interfaces.
- **Chain of responsibility**: the filters decide in order; the `ExceptionTranslationFilter` catches what the filters behind it throw.
- **Meta-annotation**: `@CurrentUser` and custom test annotations give framework features business names.
- **Table-driven test**: the access matrix as data.

## 15. Further Reading

### Official Spring documentation

- Servlet Authentication Architecture: SecurityContextHolder, SecurityContext, Authentication, AuthenticationEntryPoint: [docs.spring.io/spring-security/reference/servlet/authentication/architecture.html](https://docs.spring.io/spring-security/reference/servlet/authentication/architecture.html)
- Persisting Authentication (SecurityContextRepository): [docs.spring.io/spring-security/reference/servlet/authentication/persistence.html](https://docs.spring.io/spring-security/reference/servlet/authentication/persistence.html)
- Authorize HttpServletRequests (hasRole, hasAuthority): [docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html](https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html)
- Handling Security Exceptions (ExceptionTranslationFilter): [docs.spring.io/spring-security/reference/servlet/architecture.html#servlet-exceptiontranslationfilter](https://docs.spring.io/spring-security/reference/servlet/architecture.html#servlet-exceptiontranslationfilter)
- @AuthenticationPrincipal: [docs.spring.io/spring-security/reference/servlet/integrations/mvc.html#mvc-authentication-principal](https://docs.spring.io/spring-security/reference/servlet/integrations/mvc.html#mvc-authentication-principal)
- Testing method security (@WithMockUser, @WithUserDetails): [docs.spring.io/spring-security/reference/servlet/test/method.html](https://docs.spring.io/spring-security/reference/servlet/test/method.html)
- MockMvc support (httpBasic, csrf, formLogin, result matchers): [docs.spring.io/spring-security/reference/servlet/test/mockmvc/index.html](https://docs.spring.io/spring-security/reference/servlet/test/mockmvc/index.html)
- Spring Boot: Testing Spring Security: [docs.spring.io/spring-boot/reference/testing/spring-boot-applications.html](https://docs.spring.io/spring-boot/reference/testing/spring-boot-applications.html)

### OWASP

- Authentication Cheat Sheet, authentication and error messages: [cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html#authentication-and-error-messages)
- Authorization Cheat Sheet (least privilege, deny by default): [cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html)
- Error Handling Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Error_Handling_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Error_Handling_Cheat_Sheet.html)
- OWASP Top 10, A01 Broken Access Control: [owasp.org/Top10/A01_2021-Broken_Access_Control/](https://owasp.org/Top10/A01_2021-Broken_Access_Control/)
- ASVS, V4 Access Control and V7 Error Handling and Logging: [owasp.org/www-project-application-security-verification-standard/](https://owasp.org/www-project-application-security-verification-standard/)

### RFCs

- RFC 9457, Problem Details for HTTP APIs: [www.rfc-editor.org/rfc/rfc9457](https://www.rfc-editor.org/rfc/rfc9457)
- RFC 9110, HTTP Semantics, 401 Unauthorized: [www.rfc-editor.org/rfc/rfc9110#name-401-unauthorized](https://www.rfc-editor.org/rfc/rfc9110#name-401-unauthorized)
- RFC 9110, HTTP Semantics, 403 Forbidden: [www.rfc-editor.org/rfc/rfc9110#name-403-forbidden](https://www.rfc-editor.org/rfc/rfc9110#name-403-forbidden)
- RFC 7617, The 'Basic' HTTP Authentication Scheme: [www.rfc-editor.org/rfc/rfc7617](https://www.rfc-editor.org/rfc/rfc7617)

## 16. Next Tutorial

### 02.01 Default Login

Module 01 is complete. The bookshop has users, hashed passwords, two filter chains, its own managers and providers, the current user, roles, clean error answers and a test suite. Its API is in good shape. Its website is not: the login page is the one Spring generates, and everything about it (where it lives, what happens after a successful or failed login, how logout works) is a default we never looked at.

Module 02, Form Login, is about the people who use a browser. Tutorial 02.01 starts with the default login page: which filters generate it, how the `UsernamePasswordAuthenticationFilter` reads the form, how the `RequestCache` sends the user back to the page they wanted, and how the session keeps them logged in. Everything from this tutorial carries over: the web chain's entry point is the redirect you saw in Step 6, and its context lives in the session you saw in Step 4.

```mermaid
flowchart TB
    A["01.01 Default Security"] --> B["01.02 Authentication vs Authorization"] --> C["01.03 InMemoryUserDetailsManager"]
    C --> D["01.04 PasswordEncoder"] --> E["01.05 HTTP Basic"] --> F["01.06 SecurityFilterChain"]
    F --> G["01.07 AuthenticationManager"] --> H["01.08 AuthenticationProvider"] --> I["01.09 Complete App"]
    I --> J["02.01 Default Login"]
    style I fill:#5fa035,color:#fff
    style J fill:#eef3ef,stroke:#5fa035,stroke-width:3px
```

*Figure 16.1 - Module 01 is complete; module 02 begins.*

> **A problem this project cannot handle yet**
>
> alice logs in with the form, adds a book to her basket and goes for a coffee. When she comes back the next morning, her session has expired, and the login page does not even look like the bookshop. She wants a real login page, a "remember me" box, and to land on the page she wanted after logging in. And the users still live in code: dave's account was added by a developer, not by an administrator. Module 02 starts on both.

## Appendix A: Annotation Reference

#### @AuthenticationPrincipal

- **Purpose:** Resolves a controller parameter to `Authentication.getPrincipal()` of the current request.
- **Lifecycle:** Read by `AuthenticationPrincipalArgumentResolver` for every call of the method.
- **Example:** `public String account(@AuthenticationPrincipal UserDetails user)`
- **Common mistake:** Declaring a type the principal does not have: the parameter is silently `null`. Set `errorOnInvalidType = true` to get an exception instead.
- **Related:** `@CurrentUser` (ours), `@CurrentSecurityContext`.

#### @CurrentUser (project)

- **Purpose:** Our meta-annotation for `@AuthenticationPrincipal`.
- **Lifecycle:** As `@AuthenticationPrincipal`; `@Retention(RUNTIME)` and `@Target(PARAMETER)` are required.
- **Example:** `public ResponseEntity<?> account(@CurrentUser UserDetails user)`
- **Common mistake:** Forgetting `@Retention(RUNTIME)`: the annotation is gone at runtime and the parameter is never resolved.
- **Related:** `@AuthenticationPrincipal`.

#### @WithMockUser

- **Purpose:** Runs a test as an authenticated user built from the annotation: `username`, `roles` or `authorities`, `password`.
- **Lifecycle:** Applied before each test method (or each method of an annotated class), removed afterwards.
- **Example:** `@WithMockUser(username = "dave", roles = "SUPPORT")`
- **Common mistake:** `roles = "ROLE_ADMIN"` (refused) and using it to test logins.
- **Related:** `@WithUserDetails`, `@WithAnonymousUser`, `@WithSecurityContext` (module 22).

#### @WithUserDetails

- **Purpose:** Runs a test as a user loaded from the application's `UserDetailsService`.
- **Lifecycle:** As `@WithMockUser`; the user is loaded before the test method.
- **Example:** `@WithUserDetails("dave")`
- **Common mistake:** Expecting the password to be checked (it is not), or a user that the store does not contain (the test fails before it starts).
- **Related:** `@WithMockUser`; `userDetailsServiceBeanName` when there are several stores.

#### @WithAnonymousUser

- **Purpose:** Runs a test as an anonymous caller (`AnonymousAuthenticationToken`).
- **Example:** On a method of a class annotated with `@WithMockUser`, to test one anonymous case.
- **Common mistake:** Expecting the name `anonymousUser`: the test token is called `anonymous`.
- **Related:** `anonymous()` request post processor.

#### @ParameterizedTest, @CsvSource

- **Purpose:** JUnit 5: run one test method once per row of data.
- **Example:** `@CsvSource(delimiter = '|', textBlock = """ ... """)` in `ModuleMatrixTests`.
- **Common mistake:** Hiding many assertions in one row without a message: use `as(...)` so the failure names the caller.
- **Related:** `@MethodSource` for data that is built in code.

#### @SpringBootTest, @AutoConfigureMockMvc

- **Purpose:** Start the whole application context and a MockMvc that runs through the real security filters.
- **Lifecycle:** The context is cached and shared by test classes with the same configuration.
- **Common mistake:** Using a sliced test without the security configuration and testing Spring Boot's default security instead of ours.
- **Related:** `@WebMvcTest` with `@Import(SecurityConfig.class)`.

#### @Configuration, @Bean, @Order, @Component, @Service

- **Purpose:** Spring configuration and beans, as in 01.01 to 01.08. `@Order` sorts the two filter chains (01.06).
- **Example:** `@Service public class ReportService`, `@Component public class CurrentCaller`.
- **Common mistake:** Making the entry point a bean: every chain that looks one up by type could pick it.
- **Related:** `@EventListener` (01.02).

#### @RestController, @RequestMapping, @GetMapping, @PostMapping, @Parameter(hidden = true)

- **Purpose:** Spring MVC endpoints; springdoc's `hidden` keeps security parameters out of Swagger UI.
- **Example:** `public CurrentUserResponse me(@Parameter(hidden = true) Authentication authentication)`
- **Common mistake:** `@GetMapping` on the access-denied page: forwarded POSTs then get 405.
- **Related:** `@Tag`, `@Operation`, `@ApiResponse`.

## Appendix B: Class Reference

#### SecurityContext, SecurityContextHolder

- **Purpose:** The context holds one `Authentication`; the holder keeps the context of the current thread.
- **Methods:** `getContext()`, `setContext(...)`, `createEmptyContext()`, `clearContext()`; `getAuthentication()`, `setAuthentication(...)`.
- **Relationships:** Filled by login filters, loaded and cleared by `SecurityContextHolderFilter`, read by `AuthorizationFilter` and application code.
- **Usage:** `SecurityContextHolder.getContext().getAuthentication()` in `CurrentCaller`.

#### SecurityContextHolderFilter, SecurityContextRepository

- **Purpose:** The filter loads the context from the repository at the start of a request and clears the holder at the end. The repository loads and saves contexts.
- **Implementations:** `HttpSessionSecurityContextRepository`, `RequestAttributeSecurityContextRepository`, `DelegatingSecurityContextRepository`.
- **Usage:** Configured by `sessionManagement()` and `securityContext()` on `HttpSecurity`.

#### GrantedAuthority, AuthorityUtils, AuthorityAuthorizationManager

- **Purpose:** An authority is one string; `AuthorityUtils` creates and converts lists of them; `AuthorityAuthorizationManager` implements `hasRole`, `hasAnyRole`, `hasAuthority` and `hasAnyAuthority`.
- **Methods:** `getAuthority()`; `AuthorityUtils.createAuthorityList(...)`, `authorityListToSet(...)`; `AuthorityAuthorizationManager.hasRole(...)`.
- **Usage:** In `RolesTests` and behind every `requestMatchers(...).hasRole(...)`.

#### AuthenticationEntryPoint

- **Purpose:** Starts authentication: writes the 401 or the redirect.
- **Methods:** `commence(request, response, authException)`.
- **Implementations:** `BasicAuthenticationEntryPoint`, `LoginUrlAuthenticationEntryPoint`, `HttpStatusEntryPoint`, ours: `ProblemDetailsAuthenticationEntryPoint`.
- **Usage:** `.exceptionHandling(e -> e.authenticationEntryPoint(entryPoint))`, `.httpBasic(b -> b.authenticationEntryPoint(entryPoint))`.

#### AccessDeniedHandler

- **Purpose:** Answers a known caller who is not allowed.
- **Methods:** `handle(request, response, accessDeniedException)`.
- **Implementations:** `AccessDeniedHandlerImpl` (status 403, optional error page), ours: `ProblemDetailsAccessDeniedHandler`.
- **Usage:** `.exceptionHandling(e -> e.accessDeniedHandler(handler))` or `.accessDeniedPage("/access-denied")`.

#### ExceptionTranslationFilter

- **Purpose:** Catches `AuthenticationException` and `AccessDeniedException` thrown behind it and calls the entry point or the access denied handler.
- **Relationships:** Sits right before the `AuthorizationFilter`; uses an `AuthenticationTrustResolver` to recognise anonymous callers.
- **Usage:** Configured through `exceptionHandling()`.

#### AuthenticationEntryPointFailureHandler

- **Purpose:** An `AuthenticationFailureHandler` that delegates to an entry point.
- **Usage:** `filter.setFailureHandler(new AuthenticationEntryPointFailureHandler(entryPoint))` on the API key filter.

#### InsufficientAuthenticationException, CsrfException

- **Purpose:** The first means "no (sufficient) authentication", created by the `ExceptionTranslationFilter` for anonymous callers. The second is the `AccessDeniedException` of the `CsrfFilter` (`InvalidCsrfTokenException`, `MissingCsrfTokenException`).
- **Usage:** Our entry point and handler choose their `detail` by these types.

#### SecurityMockMvcRequestPostProcessors, SecurityMockMvcRequestBuilders, SecurityMockMvcResultMatchers

- **Purpose:** The MockMvc helpers of spring-security-test.
- **Methods:** `user(...)`, `anonymous()`, `httpBasic(...)`, `csrf()`; `formLogin()`, `logout()`; `authenticated()`, `unauthenticated()`.
- **Usage:** `mockMvc.perform(get("/api/hello").with(httpBasic("alice", "alice-password"))).andExpect(authenticated())`

#### CurrentCaller, ReportService, Roles (project)

- **Purpose:** The current caller for services; reports for that caller; role and authority names.
- **Methods:** `name()`, `isLoggedIn()`, `hasRole(...)`, `hasAuthority(...)`; `partnerReport()`, `orderExport()`.
- **Usage:** `PartnerController` calls `reportService.partnerReport()`.

#### ProblemResponses, ProblemDetailsAuthenticationEntryPoint, ProblemDetailsAccessDeniedHandler (project)

- **Purpose:** The problem+json writer and the API chain's 401 and 403.
- **Relationships:** Created in `SecurityConfig.apiSecurityFilterChain`; both use `ProblemResponses`.
- **Usage:** See Steps 6 and 7.

#### MeController, SupportController, ReportExportController (project)

- **Purpose:** The current user, the support area (`hasAnyRole`) and the order export (`hasAuthority`).
- **Usage:** `GET /api/me`, `GET /api/me/account`, `GET /api/support/tickets`, `GET /api/reports/export`.
