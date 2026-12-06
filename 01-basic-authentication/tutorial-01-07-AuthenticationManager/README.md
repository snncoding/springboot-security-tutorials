# 01.07 - AuthenticationManager

**Spring Security From Beginner To Architect** · Module 01 Basic Authentication · Step 7 of 15

The object behind every login. What an AuthenticationManager is, how ProviderManager finds the provider that checks a password, how to call it from your own code with a JSON login endpoint, and how each filter chain can get the manager you choose.

| Material | Where |
|---|---|
| Full guide (PDF, English) | [pdf/tutorial-01-07-guide.pdf](pdf/tutorial-01-07-guide.pdf) |
| Full guide (PDF, Turkish) | [pdf/tutorial-01-07-guide-tr.pdf](pdf/tutorial-01-07-guide-tr.pdf) |
| Postman | [postman/collection.json](postman/collection.json), [postman/environment.json](postman/environment.json) |
| Extra docs | [docs/](docs/) |

Quick start (users `alice` / `alice-password`, `bob` / `bob-password`, `carol` / `carol-password` (disabled), `erin` / `bücher:2026`, `partner` / `partner-password` (PARTNER, API only), `frank` / `frank-password` (locked); JSON login at `POST /api/auth/login`, API with HTTP Basic under `/api/**`, login page at `/login` for everything else):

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

### "Is this password right?"

The bookshop has two doors now: a stateless API with HTTP Basic for programs, and a login page with a session for people. The mobile team is building the bookshop app, and they come with a simple request.

"Our app has its own login screen. When a customer types a user name and a password, we want to know *right away* whether they are correct, and get a clear JSON answer. Only then do we store them in the phone's keychain and send them with HTTP Basic on every call. Today the only way to find out is to call some protected endpoint and guess from the 401 what went wrong. And the 401 makes the web view show the browser's grey dialog."

They want one endpoint: `POST /api/auth/login` with `{"username": "...", "password": "..."}` in the body. The answer is either "yes, this is alice, with these roles" or a plain "no".

The operations team brings back the wish from the end of 01.06: "The partner's script account must never be able to log in through the login page. It is meant for the API only."

### Why the problem exists

Since 01.03 a password has been checked many thousands of times in this project, but never by our own code. Somewhere inside the filters, something takes the user name and the password, asks the user store, compares the BCrypt hash, checks whether the account is disabled, and answers "yes" or "no". The HTTP Basic filter of the API chain uses it. The login form of the web chain uses it. Our controllers cannot, because we have never seen it.

That object is the **`AuthenticationManager`**. Spring Security creates it for us, wires it into every login filter and keeps it to itself. To build a login endpoint of our own, we need to get hold of it. To keep the partner off the login page, we need to give the web chain a different one.

> **An everyday analogy**
>
> A bank has a counter where the clerk checks your identity card before you can open a safe deposit box. The clerk does not check the card personally: they hand it to the bank's verification office in the back, which knows every customer, checks the photo and the expiry date, and answers "valid" or "not valid". The cash machine outside uses the same office. A new self-service kiosk wants to ask the same office directly. And the bank decides that the staff entrance should use a verification office that only knows employees.

### What happens if we ignore it

- **Guessing from side effects.** Clients call a protected endpoint only to learn whether a password is right. A 401 then mixes "wrong password" with "not allowed here" and brings the browser's Basic dialog with it.
- **A second, hand-made password check.** A developer who cannot find the manager writes `passwordEncoder.matches(...)` in a controller. That check forgets the disabled and locked flags, the hidden "user not found", the events and the password upgrade of 01.04.
- **The wrong users at the wrong door.** As long as both chains share one manager, every account can log in through every door, including technical accounts through the login page.
- **Silent gaps.** A manager built by hand that forgets one setting simply stops publishing events, or keeps the password in memory. Nothing fails; something is just missing.

### Real-world examples

- **Mobile and single-page apps.** A JSON login endpoint that checks the credentials and, from module 03 on, returns a token.
- **"Confirm your password".** Before deleting an account or changing an e-mail address, the application asks the logged-in user for the password again and checks it with the same manager.
- **Back office and customer site in one application.** Employees and customers live in the same user store, but each login page only accepts its own group.
- **Several user stores.** Customers in a database, employees in the company directory (module 25): one manager asks both, one after the other.

### Common use cases

- Calling `authenticate(...)` from a controller or a service.
- Deciding which manager each filter chain uses.
- Reading the reason for a failed login (disabled, locked, bad credentials) in the logs, without telling the caller.
- Building a manager by hand, without losing anything Spring Security used to set up.

### When NOT to use what we build here

> **Do not replace the login filters with a controller**
>
> A JSON endpoint that checks a password is the right tool when the client needs a yes or no, or, from module 03 on, a token. It is not a replacement for form login or HTTP Basic. Those filters do more than check the password: they keep the login for the rest of the request or the session, answer with the right challenge or redirect, and protect against session fixation. If you only need "log in and stay logged in" in a browser, keep the login form.

Building a manager by hand is also optional. If Spring Security's default manager does what you need and you only want to call it, you can take it from `AuthenticationConfiguration` (Chapter 7). Build your own when you want to see and control exactly what it contains.

> **Teaser**
>
> frank's account is locked. Somebody tries to log in as frank with a *wrong* password. Spring Security does not answer "wrong password". It answers "account locked". Why would it reveal that, and what must our login endpoint do about it?

## 2. What We Are Building

### Learning objectives

After this tutorial you will be able to:

1. Explain the contract of `AuthenticationManager`: an unauthenticated token goes in, an authenticated token or an `AuthenticationException` comes out.
2. Explain how `ProviderManager` asks its `AuthenticationProvider`s and its parent, and when it throws `ProviderNotFoundException`.
3. Find out which manager a filter chain really uses, and explain the managers Spring Security builds by itself.
4. Publish an `AuthenticationManager` bean, and connect it to a chain with `http.authenticationManager(...)`.
5. Call the manager from your own code to build a JSON login endpoint, and turn every `AuthenticationException` into one safe answer.
6. Give one filter chain a manager of its own that accepts only some users.
7. List what a hand-built manager must not forget: the password encoder, the password upgrade, the event publisher and the credential erasure.

### Actors

| User | Password | Roles | Purpose |
| --- | --- | --- | --- |
| `alice` | `alice-password` | USER | a customer: uses the app, the web pages and the API |
| `bob` | `bob-password` | USER, ADMIN | the administrator; may look inside the managers |
| `carol` | `carol-password` | USER, disabled | a switched-off account |
| `erin` | `bücher:2026` | USER | colon and umlaut in the password (01.05) |
| `partner` | `partner-password` | PARTNER | the partner's script: API yes, login page **no** |
| `frank` | `frank-password` | USER, locked | **new:** a locked account, for example after too many failed logins |

| Other caller | Credentials | In the story |
| --- | --- | --- |
| The bookshop app | JSON body on `POST /api/auth/login`, then Basic | The mobile team's login screen. |
| Browser with a session | login form, cookie `JSESSIONID` | alice and bob on the web pages. |
| Script | `Authorization: Basic ...` | The partner's nightly report. |
| mallory | a user name that does not exist | Somebody probing for accounts. |

### Endpoints

| Method | Path | Chain | Who may call it | Returns |
| --- | --- | --- | --- | --- |
| POST | `/api/auth/login` | API | Everybody | **New:** who you are, or the same 401 for every failure |
| GET | `/api/admin/authentication-manager` | API | Role `ADMIN` | **New:** which manager each login filter calls |
| GET | `/api/public/whoami` | API | Everybody | Who the API thinks you are |
| GET | `/api/hello`, `/api/user/profile` | API | Any login, role `USER` | Messages |
| GET | `/api/partner/report` | API | Role `PARTNER` | The partner's report |
| GET | `/api/admin/report`, `/api/admin/users/{username}`, `/api/admin/filter-chains` | API | Role `ADMIN` | As in 01.06 |
| GET | `/`, `/account` | web | Everybody, people logged in | Home page, account page |
| GET, POST | `/login`, `/logout` | web | Everybody | The generated login and logout pages |

### Expected behaviour, in plain words

- `POST /api/auth/login` with correct credentials answers 200 with the user's name and roles. The password is not part of the result any more.
- Every failure, a wrong password, an unknown user, a disabled or a locked account, gets exactly the same 401. Only the log says which one it was.
- The endpoint stores nothing: no session, no cookie. The next request is anonymous again.
- HTTP Basic on the API and the login endpoint use the **same** manager, so they always agree.
- The login page uses a **different** manager that does not know technical accounts. The partner gets "bad credentials" there, but keeps working on the API.
- bob can see which manager each login filter calls, and which user store each manager reads.

### Where this tutorial sits

|  | Tutorial | What it adds |
| --- | --- | --- |
| Previous | 01.06 SecurityFilterChain | Two chains, `securityMatcher`, `@Order`, `FilterChainProxy`. |
| **This** | **01.07 AuthenticationManager** | **The object the login filters call: `AuthenticationManager`, `ProviderManager`, our own login endpoint, a manager per chain.** |
| Next | 01.08 AuthenticationProvider | What a `ProviderManager` asks: writing an `AuthenticationProvider` of our own. |

### The reader's view

```mermaid
flowchart TB
    APP["Bookshop app<br/>POST /api/auth/login, JSON"] --> Q{"Is this user name<br/>and password valid?"}
    SCRIPT["Script<br/>Basic header on /api/**"] --> Q
    BROWSER["Browser<br/>login form on /login"] --> Q2{"Is this a person<br/>with a valid password?"}
    Q -- "yes" --> OK["200 / request continues"]
    Q -- "no" --> NO["401"]
    Q2 -- "yes" --> OK2["302 to / and a session"]
    Q2 -- "no" --> NO2["302 to /login?error"]
```

*Figure 2.1 - Reader perspective. Three ways to send a password, two questions behind them.*

The app and the script ask the same question, so they get the same answer for the same user. The browser asks a stricter question: technical accounts are not people.

### High-level architecture

```mermaid
flowchart TB
    APP["Bookshop app"] --> LC["LoginController<br/>POST /api/auth/login"]
    SCRIPT["Scripts, curl"] --> BAF["BasicAuthenticationFilter<br/>API chain"]
    BROWSER["Browser"] --> UPF["UsernamePasswordAuthenticationFilter<br/>web chain"]
    LC --> AM["AuthenticationManager bean<br/>all users"]
    BAF --> AM
    UPF --> WM["web chain's manager<br/>people only"]
    AM --> US["User store<br/>six users, BCrypt"]
    WM --> US
```

*Figure 2.2 - Architecture. Two managers, one user store.*

The user store, the BCrypt hashes and the two chains are those of 01.06. What is new is the middle row: two managers that we build ourselves and give to the right callers.

## 3. See the Final Result First

This is what the finished application does. You will run the same commands in Chapter 5; for now, read the answers.

### The JSON login endpoint

```bash
# Correct credentials: who you are, without the password
curl -i -X POST http://localhost:8080/api/auth/login \
     -H "Content-Type: application/json" \
     -d '{"username":"alice","password":"alice-password"}'
HTTP/1.1 200
Content-Type: application/json

{"username":"alice","authenticated":true,"authorities":["FACTOR_PASSWORD","ROLE_USER"],
 "type":"UsernamePasswordAuthenticationToken","credentialsErased":true,
 "message":"Credentials accepted. Nothing was stored: no session, no token."}

# A wrong password
curl -i -X POST http://localhost:8080/api/auth/login \
     -H "Content-Type: application/json" -d '{"username":"alice","password":"wrong"}'
HTTP/1.1 401
Content-Type: application/problem+json

{"detail":"Invalid username or password.","status":401,"title":"Unauthorized"}

# mallory (unknown), carol (disabled), frank (locked): the very same answer
{"detail":"Invalid username or password.","status":401,"title":"Unauthorized"}
```

There is no `WWW-Authenticate` header on the 401, so a web view shows no dialog, and there is no `Set-Cookie` on the 200.

### What the log says

```text
AUTHENTICATION success: user=alice authorities=[ROLE_USER, FactorGrantedAuthority [...]]
AUTHENTICATION failure: user=alice reason=BadCredentialsException
AUTHENTICATION failure: user=mallory reason=BadCredentialsException
AUTHENTICATION failure: user=carol reason=DisabledException
AUTHENTICATION failure: user=frank reason=LockedException
```

The caller sees one answer; the operator sees four different reasons. That split is deliberate (Step 6).

### The managers, seen by bob

```bash
curl -u bob:bob-password http://localhost:8080/api/admin/authentication-manager
{"bean":{"id":"ProviderManager@5ea9373e",
         "providers":["DaoAuthenticationProvider(InMemoryUserDetailsManager)"],
         "eraseCredentials":true,"eventPublisher":"DefaultAuthenticationEventPublisher","parent":null},
 "chains":[
   {"chain":1,"filter":"BasicAuthenticationFilter","sameAsBean":true,
    "manager":{"id":"ProviderManager@5ea9373e", ...}},
   {"chain":2,"filter":"UsernamePasswordAuthenticationFilter","sameAsBean":false,
    "manager":{"id":"ProviderManager@3b77940f",
               "providers":["DaoAuthenticationProvider(PeopleOnlyUserDetailsService)"], ...}}]}
```

The API chain's filter calls the bean itself (same id). The web chain's filter calls another `ProviderManager`, whose provider reads a people-only view of the user store. The ids change at every start; compare them, do not copy them.

### The login page and the partner

```bash
# On the API, the partner works as before
curl -u partner:partner-password http://localhost:8080/api/partner/report
{"message":"Partner report: 42 orders shipped yesterday."}

# On the login page (with the CSRF token of the page), the same password fails
POST /login  username=partner  password=partner-password
HTTP/1.1 302
Location: /login?error
```

### The whole picture

| Caller | JSON login | Basic on /api/hello | Login page | Log reason on failure |
| --- | --- | --- | --- | --- |
| alice | 200 | 200 | 302 to / |  |
| alice, wrong password | 401 | 401 + challenge | 302 to /login?error | BadCredentialsException |
| mallory (unknown) | 401 | 401 + challenge | 302 to /login?error | BadCredentialsException |
| carol (disabled) | 401 | 401 + challenge | 302 to /login?error | DisabledException |
| frank (locked) | 401 | 401 + challenge | 302 to /login?error | LockedException |
| partner | 200 | 200 | 302 to /login?error | BadCredentialsException (login page only) |

Read the last row: the partner is accepted in two columns and refused in the third. That is the only place where the two managers disagree.

> **Checkpoint #1**
>
> **Question.** The app calls `POST /api/auth/login` as alice and gets 200. Right after that it calls `GET /api/public/whoami` without a header. Who is the caller?
>
> **Answer.** `anonymousUser`. The login endpoint only asked the manager a question and returned the answer. It did not create a session and did not keep the result anywhere. The API stays stateless: the app must send its credentials (or, from module 03 on, a token) with every request.

## Part 2 · Build

Build the application in ten small steps, see progress after each one, and check every row of the behaviour matrix.

## 4. Project Setup

The project starts from the end state of 01.06 and adds no dependency. `AuthenticationManager`, `ProviderManager` and `DaoAuthenticationProvider` live in `spring-security-core`, which the security starter already brings.

### Technology stack

| Technology | Version | Role in this tutorial |
| --- | --- | --- |
| Java | 21 | Language; records for the request and response bodies. |
| Spring Boot | 4.2 | Application, auto-configuration, the default `AuthenticationEventPublisher`. |
| Spring Security | 7.2 (managed by Boot) | `AuthenticationManager`, `ProviderManager`, `DaoAuthenticationProvider`, both chains. |
| Spring MVC | 7 (managed by Boot) | `@RequestBody`, `@ExceptionHandler`, `ProblemDetail`. |
| springdoc-openapi | 3.2.1 | Swagger UI, with the new login endpoint. |
| Maven wrapper | 3.9 | Build. |

### Dependencies

| Dependency | What it adds | Why we need it |
| --- | --- | --- |
| `spring-boot-starter-webmvc` | Spring MVC, Tomcat, Jackson | The endpoints, the JSON body of the login request, `ProblemDetail` answers. |
| `spring-boot-starter-security` | Spring Security web, config, core and crypto | The managers, both chains, the BCrypt hashes. |
| `springdoc-openapi-starter-webmvc-ui` | Swagger UI | Trying the login endpoint in the browser (Chapter 10). |
| `spring-boot-starter-webmvc-test` | JUnit 5, AssertJ, MockMvc | Integration and security tests (Chapter 13). |

### Configuration

```properties
spring.application.name=tutorial-01-07-authentication-manager
# USERS: defined in code, in config/UserConfig.java, with BCrypt hashes.
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.api-docs.path=/v3/api-docs
logging.level.com.snncoding.security.authenticationmanager.events=INFO
#logging.level.org.springframework.security=TRACE
```

Nothing new here: the managers are configured in Java. For this tutorial, a narrower logger is even more useful than `TRACE` for everything: `logging.level.org.springframework.security.authentication=TRACE` shows only what `ProviderManager` and `DaoAuthenticationProvider` do (Chapter 9).

### Folder structure

```text
tutorial-01-07-AuthenticationManager/
├── README.md                       this guide in Markdown (same chapters)
├── pom.xml                         same dependencies as 01.06
├── mvnw, mvnw.cmd, .mvn/           Maven wrapper
├── Dockerfile                      runtime image for the packaged jar
├── docker-compose.yml              runs the image on port 8080
├── postman/
│   ├── collection.json             10 requests: JSON login, Basic, the managers
│   └── environment.json            baseUrl and the six users
├── docs/
│   ├── architecture.md             the managers before and after
│   ├── request-flow.md             sequence diagrams of a login
│   ├── annotations.md              @PostMapping, @RequestBody, @ExceptionHandler
│   └── interview-questions.md      questions with answers
├── database/schema/README.md       no database in this step
├── pdf/
│   ├── tutorial-01-07-guide.pdf    this guide
│   └── tutorial-01-07-guide-tr.pdf this guide in Turkish
└── src/
    ├── main/java/com/snncoding/security/authenticationmanager/
    │   ├── AuthenticationManagerApplication.java
    │   ├── config/
    │   │   ├── AuthenticationConfig.java          NEW: the managers, built by hand
    │   │   ├── PeopleOnlyUserDetailsService.java  NEW: the user store without technical accounts
    │   │   ├── SecurityConfig.java                CHANGED: a manager per chain, the login endpoint
    │   │   ├── UserConfig.java                    CHANGED: + frank (locked)
    │   │   ├── PasswordConfig.java                the PasswordEncoder bean of 01.04
    │   │   └── OpenApiConfig.java                 describes the managers
    │   ├── events/                                SecurityEventsConfig, SecurityEventLogger
    │   ├── inspect/
    │   │   └── AuthenticationManagerInspector.java  NEW: which manager each filter calls
    │   └── web/
    │       ├── LoginController.java               NEW: POST /api/auth/login
    │       ├── AuthenticationManagerController.java  NEW: GET /api/admin/authentication-manager
    │       ├── AccessController.java, AdminUserController.java, PartnerController.java,
    │       │   FilterChainController.java, WebController.java   as in 01.06
    │       └── dto/                               + LoginRequest, LoginResponse,
    │                                                ManagerResponse, ChainManagerResponse,
    │                                                AuthenticationManagerResponse
    └── test/java/com/snncoding/security/authenticationmanager/
        ├── BasicAuth.java                         + frank()
        ├── StoredUsersTests.java                  + frank
        ├── SpringBootBacksOffTests.java
        ├── config/PeopleOnlyUserDetailsServiceTests.java   NEW (no Spring context)
        ├── manager/
        │   ├── AuthenticationManagerTests.java    NEW: the contract, called directly
        │   ├── ManagerPerChainTests.java          NEW: which manager answers where
        │   └── HandBuiltManagerPitfallsTests.java NEW: what a forgotten line costs
        ├── chains/FilterChainTests.java           as in 01.06
        └── web/
            ├── LoginEndpointTests.java            NEW: the matrix of POST /api/auth/login
            ├── AccessMatrixTests.java             + frank
            ├── SecurityEventsTests.java           + locked, login endpoint, login page
            ├── HttpBasicHeaderTests.java, RealServerStatusCodeTests.java   as in 01.06
```

## 5. Step-by-Step Implementation

We build the project in ten small steps. Steps 1 and 2 start from 01.06 and find the managers Spring Security already has. Steps 3 and 4 publish our own manager and connect it to the API chain. Steps 5 to 7 build the JSON login endpoint and its answers. Step 8 gives the web chain a manager of its own, and steps 9 and 10 document and test everything.

### Step 1 · Create the project

- **Goal:** The end state of 01.06 under a new name, plus a locked user.
- **Why it matters:** The chains, the rules and the users stay the same, so every difference you see comes from the managers.
- **Files created:** `pom.xml`, Maven wrapper, `AuthenticationManagerApplication.java`, and copies of the `config`, `events` and `web` packages of 01.06.
- **Files changed:** `config/UserConfig.java`

#### Code

Generate the project at [start.spring.io](https://start.spring.io): Maven, Java 21, Spring Boot 4.2.0, group `com.snncoding.security`, artifact `tutorial-01-07-authentication-manager`, package `com.snncoding.security.authenticationmanager`, dependencies *Spring Web* and *Spring Security*, then add springdoc. Copy the classes of 01.06 into the new package and add frank to the user store:

```java
// frank-password
static final String FRANK_HASH = "{bcrypt}$2a$10$B0AoWrTCpEnTcg37VDh.MufSYhSowB2wvhYa5ru9Wsyid.KsbVcpq";

// New in 01.07: a locked account, for example after too many failed logins (module 12).
UserDetails frank = User.withUsername("frank").password(FRANK_HASH).roles("USER").accountLocked(true).build();
return new InMemoryUserDetailsManager(alice, bob, carol, erin, partner, frank);
```

#### Explanation

`accountLocked(true)` sets the `accountNonLocked` flag of `UserDetails` to false. carol is *disabled* (switched off by an administrator), frank is *locked* (blocked for a while, usually after failed logins). Both refuse a login, but with different exceptions, which we will see in Step 7.

#### Expected result

The application starts and behaves exactly like 01.06. frank cannot log in anywhere.

#### Verification

```bash
./mvnw spring-boot:run
curl -i -u frank:frank-password http://localhost:8080/api/hello    # 401 + challenge
# log: AUTHENTICATION failure: user=frank reason=LockedException
```

#### Common mistakes

- Keeping the old package name `filterchain` in some classes; component scanning then misses them.
- Typing a new BCrypt hash by hand. Generate it with the `PasswordEncoder` (01.04), and keep the `{bcrypt}` prefix.

### Step 2 · Find out who checks the password

- **Goal:** See, in the running application, which object each login filter calls.
- **Why it matters:** We cannot replace what we have never looked at. The same endpoint shows the result after every following step.
- **Files created:** `inspect/AuthenticationManagerInspector.java`, `web/AuthenticationManagerController.java`, `web/dto/ManagerResponse.java`, `web/dto/ChainManagerResponse.java`, `web/dto/AuthenticationManagerResponse.java`
- **Files changed:** none

#### Code

Both login filters keep the manager in a private field called `authenticationManager`. There is no public getter, so the inspector reads the field with Spring's `DirectFieldAccessor`. That is fine for a learning tool and never acceptable in production code.

```java
@Component
public class AuthenticationManagerInspector {

    private final List<SecurityFilterChain> chains;

    // For every chain: its login filter and the manager that filter calls.
    public List<ChainManagerResponse> chains() {
        List<ChainManagerResponse> result = new ArrayList<>();
        for (int i = 0; i < chains.size(); i++) {
            for (Filter filter : chains.get(i).getFilters()) {
                if (filter instanceof BasicAuthenticationFilter
                        || filter instanceof UsernamePasswordAuthenticationFilter) {
                    AuthenticationManager used = (AuthenticationManager)
                            new DirectFieldAccessor(filter).getPropertyValue("authenticationManager");
                    result.add(new ChainManagerResponse(i + 1, filter.getClass().getSimpleName(),
                            used == authenticationManager, describe(used)));
                }
            }
        }
        return result;
    }

    // A ProviderManager: its providers, its event publisher and its parent (recursively).
    static ManagerResponse describe(AuthenticationManager manager) { ... }
}
```

`describe` writes an id made of the class name and the identity hash, so two entries with the same id are the same object. The controller simply returns `new AuthenticationManagerResponse(inspector.bean(), inspector.chains())` under `/api/admin/authentication-manager`, which the `/api/admin/**` rule already protects.

#### Expected result

Called as bob on the unchanged 01.06 configuration (there is no manager bean yet, so `bean` is `null`):

```text
{"bean":null,
 "chains":[
  {"chain":1,"filter":"BasicAuthenticationFilter","sameAsBean":false,
   "manager":{"id":"ProviderManager@52621501","providers":["AnonymousAuthenticationProvider"],
              "parent":{"id":"ProviderManager@21e5f0b6",
                        "providers":["DaoAuthenticationProvider(InMemoryUserDetailsManager)"],"parent":null}}},
  {"chain":2,"filter":"UsernamePasswordAuthenticationFilter","sameAsBean":false,
   "manager":{"id":"ProviderManager@20ffb8d5","providers":["AnonymousAuthenticationProvider"],
              "parent":{"id":"ProviderManager@21e5f0b6",
                        "providers":["DaoAuthenticationProvider(InMemoryUserDetailsManager)"],"parent":null}}}]}
```

#### Explanation

There are **three** `ProviderManager`s. Each chain has a small one of its own, which only knows anonymous tokens. Its *parent* is the same third manager in both chains (`@21e5f0b6`), and that one holds the `DaoAuthenticationProvider` that checks passwords against our user store. Spring Security calls it the *global* manager. When alice's Basic header arrives, the chain's manager has no provider for user names and passwords, so it asks its parent. Chapter 9 shows where these managers come from.

#### Verification

```bash
curl -u bob:bob-password http://localhost:8080/api/admin/authentication-manager
curl -i -u alice:alice-password http://localhost:8080/api/admin/authentication-manager   # 403
```

#### Common mistakes

- Expecting one manager. The local managers and their parent are easy to miss without looking.
- Copying the `DirectFieldAccessor` trick into application code. Private fields change between versions without notice.

> **Checkpoint #2**
>
> **Question.** In the output of Step 2, the manager of the API chain has only an `AnonymousAuthenticationProvider`. How can it accept alice's password?
>
> **Answer.** It cannot, and it does not try. `AnonymousAuthenticationProvider` does not support a user name and password token, so the chain's `ProviderManager` passes the request to its parent. The parent, the global manager, has the `DaoAuthenticationProvider` that checks the password. "Ask my providers, then my parent" is the core of `ProviderManager`.

### Step 3 · Publish an AuthenticationManager bean

- **Goal:** Build a manager ourselves and make it a bean, so our own code can inject it.
- **Why it matters:** The login endpoint of Step 5 needs an `AuthenticationManager` to call. None of the three managers of Step 2 is a bean.
- **Files created:** `config/AuthenticationConfig.java`
- **Files changed:** `inspect/AuthenticationManagerInspector.java` (shows the bean too)

#### Code

```java
@Configuration
public class AuthenticationConfig {

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                UserDetailsPasswordService userDetailsPasswordService,
                                                PasswordEncoder passwordEncoder,
                                                AuthenticationEventPublisher authenticationEventPublisher) {
        // Checks a user name and a password: loads the user, checks the flags, compares the hash.
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        // Without this line the provider creates its own DelegatingPasswordEncoder.
        provider.setPasswordEncoder(passwordEncoder);
        // Without this line old hashes are no longer upgraded at login (01.04).
        provider.setUserDetailsPasswordService(userDetailsPasswordService);

        ProviderManager manager = new ProviderManager(provider);
        // Without this line there are no success or failure events.
        manager.setAuthenticationEventPublisher(authenticationEventPublisher);
        // The default, written out: the password is removed from the result.
        manager.setEraseCredentialsAfterAuthentication(true);
        return manager;
    }
}
```

The four parameters are beans the application already has: the `InMemoryUserDetailsManager` (it is both a `UserDetailsService` and a `UserDetailsPasswordService`), the `PasswordEncoder` of 01.04, and the `DefaultAuthenticationEventPublisher` that Spring Boot registers. The inspector now also injects the `AuthenticationManager` and reports it as `bean`.

#### Explanation

This is exactly what Spring Security did for us in the global manager, line by line. Each comment names what we would lose by leaving a line out. Chapter 14 shows those losses with tests.

#### Expected result

The bean exists, but nothing else changed:

```text
{"bean":{"id":"ProviderManager@75de7009",
         "providers":["DaoAuthenticationProvider(InMemoryUserDetailsManager)"],"parent":null, ...},
 "chains":[
  {"chain":1,"filter":"BasicAuthenticationFilter","sameAsBean":false,
   "manager":{"id":"ProviderManager@dada335", ..., "parent":{"id":"ProviderManager@62f9c790", ...}}},
  {"chain":2,"filter":"UsernamePasswordAuthenticationFilter","sameAsBean":false, ...}]}
```

Both chains still call their own managers, whose parent is still a global manager, a *different* object from our bean. The startup log still says `Global AuthenticationManager configured with UserDetailsService bean with name userDetailsService`.

#### Verification

Compare the ids: `bean.id` appears nowhere under `chains`, and both `sameAsBean` values are `false`.

#### Common mistakes

- Believing that a published bean replaces the managers of the chains. In Spring Security 7.2 it does not (Checkpoint #3).
- Declaring the bean without the event publisher. Logins through the bean then leave no trace in the log.

> **Checkpoint #3**
>
> **Question.** After Step 3 the application has two `DaoAuthenticationProvider`s reading the same user store. Why is that a risk, even though both accept the same passwords today?
>
> **Answer.** They are configured in two places. A change made to one, for example a different encoder, a password upgrade service or later a lockout check, does not reach the other. HTTP Basic and our login endpoint could then disagree about the same user. One manager per question, used by everybody who asks that question, avoids the drift. That is Step 4.

### Step 4 · Give the API chain the bean

- **Goal:** The `BasicAuthenticationFilter` of the API chain calls our bean.
- **Why it matters:** The app checks the password with the login endpoint, then uses HTTP Basic. Both must give the same answer for the same user.
- **Files created:** none
- **Files changed:** `config/SecurityConfig.java`

#### Code

```java
@Bean
@Order(1)
SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, AuthenticationManager authenticationManager)
        throws Exception {
    http
            .securityMatcher("/api/**")
            // New in 01.07: the BasicAuthenticationFilter of this chain uses our bean.
            .authenticationManager(authenticationManager)
            .authorizeHttpRequests(auth -> auth ... )        // as in 01.06
            .httpBasic(basic -> basic.realmName(REALM))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    return http.build();
}
```

#### Explanation

`http.authenticationManager(...)` tells `HttpSecurity`: "do not build a manager for this chain, use this one". Every filter of the chain that needs a manager, here the `BasicAuthenticationFilter`, receives it.

#### Expected result

```text
{"chain":1,"filter":"BasicAuthenticationFilter","sameAsBean":true,
 "manager":{"id":"ProviderManager@5ea9373e",
            "providers":["DaoAuthenticationProvider(InMemoryUserDetailsManager)"],"parent":null, ...}}
```

The API chain's manager now has the bean's id, one provider and no parent. The `AnonymousAuthenticationProvider` is gone as well: it was added to the chain's own manager, which is no longer built. Anonymous access still works; the `AnonymousAuthenticationFilter` creates its token without asking any manager.

#### Verification

```bash
curl -i -u alice:alice-password http://localhost:8080/api/hello      # 200, as before
curl -i -u frank:frank-password http://localhost:8080/api/hello      # 401, LockedException in the log
curl -u bob:bob-password http://localhost:8080/api/admin/authentication-manager   # chain 1: sameAsBean true
```

#### Common mistakes

- Calling `http.authenticationManager(...)` in one chain and expecting the other chain to follow. Each `HttpSecurity` is configured on its own (01.06).

### Step 5 · Call the manager from your own code

- **Goal:** `POST /api/auth/login` takes a JSON body and asks the manager.
- **Why it matters:** This is the app's request from Chapter 1, and the first time our own code calls `authenticate(...)`.
- **Files created:** `web/LoginController.java`, `web/dto/LoginRequest.java`, `web/dto/LoginResponse.java`
- **Files changed:** `config/SecurityConfig.java`

#### Code

```java
public record LoginRequest(String username, String password) {
    @Override
    public String toString() {                     // never print the password by accident
        return "LoginRequest[username=" + username + ", password=[PROTECTED]]";
    }
}
```

```java
@RestController
@RequestMapping("/api/auth")
public class LoginController {

    private final AuthenticationManager authenticationManager;

    public LoginController(AuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request) {
        // 1. The question. isAuthenticated() is false.
        Authentication attempt = UsernamePasswordAuthenticationToken.unauthenticated(
                request.username(), request.password());

        // 2. The answer: an authenticated token, or an AuthenticationException.
        Authentication result = authenticationManager.authenticate(attempt);

        // 3. Read the result. It is NOT stored anywhere.
        return new LoginResponse(
                result.getName(),
                result.isAuthenticated(),
                result.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList(),
                result.getClass().getSimpleName(),
                result.getCredentials() == null,
                "Credentials accepted. Nothing was stored: no session, no token.");
    }
}
```

The first attempt with curl gives a surprise:

```bash
curl -i -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" \
     -d '{"username":"alice","password":"alice-password"}'
HTTP/1.1 403
```

This is the first `POST` of the API, and the `CsrfFilter` of the API chain expects a CSRF token. It runs before the login filter and before authorization, so it answers first. Exclude the endpoint from the check and try again:

```text
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
```

Now the rule `anyRequest().authenticated()` of the API chain applies: you would have to be logged in to log in. Two lines fix both:

```text
.authorizeHttpRequests(auth -> auth
        .requestMatchers("/api/public/**").permitAll()
        // New in 01.07: anybody may TRY to log in.
        .requestMatchers(HttpMethod.POST, LOGIN_ENDPOINT).permitAll()
        ...)
.httpBasic(basic -> basic.realmName(REALM))
// New in 01.07: the first POST of the API. Only the login endpoint skips the CSRF check.
.csrf(csrf -> csrf.ignoringRequestMatchers(LOGIN_ENDPOINT))
```

#### Explanation

The controller does the same three things the login filters do: build an *unauthenticated* `UsernamePasswordAuthenticationToken` from the request, pass it to `authenticate`, use the *authenticated* token that comes back. The result is a new object: it carries the stored user (not the typed name), the authorities, `isAuthenticated() == true` and, after erasure, no password.

Why is skipping CSRF safe here? A CSRF attack abuses a browser that is already logged in. This endpoint reads the password from the body, sets no cookie and creates no session, so there is nothing to abuse, and an attacker who knows the password does not need a forged request. Every other `POST` in the API chain is still checked. Module 15 explains CSRF in full; 03.10 discusses it for token APIs.

#### Expected result

```text
HTTP/1.1 200
{"username":"alice","authenticated":true,"authorities":["FACTOR_PASSWORD","ROLE_USER"],
 "type":"UsernamePasswordAuthenticationToken","credentialsErased":true,
 "message":"Credentials accepted. Nothing was stored: no session, no token."}
```

`FACTOR_PASSWORD` is added by Spring Security 7 to every successful password login: it records *how* the user proved who they are. Module 13 uses it for multi-factor login.

#### Verification

```bash
curl -X POST .../api/auth/login -H "Content-Type: application/json" -d '{"username":"ALICE","password":"alice-password"}'
# "username":"alice": the stored name, not the typed one
curl -X POST .../api/auth/login -H "Content-Type: application/json" -d '{"username":"erin","password":"bücher:2026"}'
# 200: in JSON the colon is just a character, nothing is split
curl -i http://localhost:8080/api/public/whoami      # "anonymousUser": nothing was stored
```

#### Common mistakes

- Building the token with `new UsernamePasswordAuthenticationToken(user, password, authorities)`. The three-argument constructor creates an *authenticated* token: you would be claiming the result before asking the question. Use the factory methods `unauthenticated(...)` and `authenticated(...)`.
- Switching CSRF off for the whole API chain because of one endpoint.

### Step 6 · One answer for every failure

- **Goal:** Every failed login gets the same 401 JSON answer, without the Basic challenge.
- **Why it matters:** The app needs a clear "no". An attacker must not learn which accounts exist or what state they are in.
- **Files created:** none
- **Files changed:** `web/LoginController.java`

#### Code

Without any handling, a wrong password gives this:

```text
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
{"timestamp":"...","status":401,"error":"Unauthorized","path":"/api/auth/login"}
```

The `BadCredentialsException` left the controller and reached the `ExceptionTranslationFilter` of the API chain, which answered with the HTTP Basic entry point. That is the right answer for `/api/hello`, and the wrong one here: the web view shows the grey dialog. We catch the exception in the controller:

```text
static final String FAILURE_DETAIL = "Invalid username or password.";

@ExceptionHandler(AuthenticationException.class)
ProblemDetail loginFailed(AuthenticationException exception) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, FAILURE_DETAIL);
    problem.setTitle("Unauthorized");
    return problem;
}
```

#### Explanation

`AuthenticationException` is the parent of every login failure: `BadCredentialsException`, `DisabledException`, `LockedException` and more. One handler for the parent covers them all, and it never looks at the subclass. The reason is not lost: the `ProviderManager` has already published a failure event, and the `SecurityEventLogger` of 01.02 writes it to the log.

#### Expected result

```text
HTTP/1.1 401
Content-Type: application/problem+json
{"detail":"Invalid username or password.","status":401,"title":"Unauthorized"}
```

#### Verification

```text
for u in "alice wrong" "mallory secret" "carol carol-password"; do set -- $u
  curl -s -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" \
       -d "{\"username\":\"$1\",\"password\":\"$2\"}"; echo; done
# three identical bodies; the log shows BadCredentialsException, BadCredentialsException, DisabledException
```

#### Common mistakes

- Returning `exception.getMessage()`. "User is disabled" and "User account is locked" tell an attacker that the user exists.
- A global `@RestControllerAdvice` for `AuthenticationException`. It would also catch exceptions meant for the entry point of other endpoints. Keep the handler in the login controller.

### Step 7 · A locked account

- **Goal:** Watch frank's login fail, with the right and with a wrong password.
- **Why it matters:** It shows the order of the checks inside the manager, and why Step 6 was necessary.
- **Files created:** none
- **Files changed:** none

#### Code

```bash
curl -s -X POST .../api/auth/login -H "Content-Type: application/json" -d '{"username":"frank","password":"frank-password"}'
curl -s -X POST .../api/auth/login -H "Content-Type: application/json" -d '{"username":"frank","password":"wrong"}'
```

#### Expected result

Both answers are the same 401. The log is not:

```text
AUTHENTICATION failure: user=frank reason=LockedException
AUTHENTICATION failure: user=frank reason=LockedException
```

#### Explanation

The `DaoAuthenticationProvider` works in a fixed order: load the user, check the account flags (locked, disabled, expired), and only then compare the password. A locked account is refused before the password is looked at, so a wrong password still says "locked". The answer to the teaser of Chapter 1: Spring Security reveals it to *us* on purpose, so that we can log it, count it and tell the real owner. Telling it to the caller would reveal that frank exists and is locked to anybody who types his name. That is why Step 6 gives every failure one answer.

#### Verification

```bash
curl -i -u frank:wrong http://localhost:8080/api/hello
# 401 + challenge; log: LockedException. HTTP Basic uses the same manager, so the same order.
```

#### Common mistakes

- Telling the user "your account is locked" after a *wrong* password. Show that message only through a channel the real owner controls, for example an e-mail (module 12).

> **Checkpoint #4**
>
> **Question.** mallory does not exist. Why does the log say `BadCredentialsException` and not `UsernameNotFoundException`, although the user store did throw the latter?
>
> **Answer.** `DaoAuthenticationProvider` hides it: with `hideUserNotFoundExceptions` (true by default) it turns "no such user" into "bad credentials". Even the events cannot be used to list valid user names. carol and frank are different: their accounts exist, so the flags are checked and reported.

### Step 8 · A manager of its own for the web chain

- **Goal:** The login page accepts people only; the partner's technical account is refused there.
- **Why it matters:** It answers the operations team's wish from Chapter 1, and shows how a chain gets a manager that differs from the bean.
- **Files created:** `config/PeopleOnlyUserDetailsService.java`
- **Files changed:** `config/AuthenticationConfig.java`, `config/SecurityConfig.java`

#### Code

First, a view of the user store without technical accounts. It asks the real store and hides every account with the role `PARTNER`:

```java
public class PeopleOnlyUserDetailsService implements UserDetailsService {

    static final String TECHNICAL_ROLE = "ROLE_PARTNER";
    private final UserDetailsService users;

    public PeopleOnlyUserDetailsService(UserDetailsService users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        UserDetails user = users.loadUserByUsername(username);
        boolean technical = user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).anyMatch(TECHNICAL_ROLE::equals);
        if (technical) {
            // Same exception as an unknown user: the login page cannot tell the difference.
            throw new UsernameNotFoundException("Technical accounts cannot use the login page");
        }
        return user;
    }
}
```

Then `AuthenticationConfig` moves the manager-building lines of Step 3 into a private method `providerManager(...)`, used twice:

```java
@Bean
AuthenticationManager authenticationManager(...) {          // all users
    return providerManager(userDetailsService, userDetailsPasswordService, passwordEncoder, publisher);
}

static AuthenticationManager webAuthenticationManager(...) { // people only, NOT a bean
    return providerManager(new PeopleOnlyUserDetailsService(userDetailsService),
            userDetailsPasswordService, passwordEncoder, publisher);
}
```

Finally the web chain asks for the ingredients and builds its manager:

```java
@Bean
@Order(2)
SecurityFilterChain webSecurityFilterChain(HttpSecurity http,
                                           UserDetailsService userDetailsService,
                                           UserDetailsPasswordService userDetailsPasswordService,
                                           PasswordEncoder passwordEncoder,
                                           AuthenticationEventPublisher authenticationEventPublisher)
        throws Exception {
    http
            // New in 01.07: the login form of this chain asks a manager that only knows people.
            .authenticationManager(AuthenticationConfig.webAuthenticationManager(
                    userDetailsService, userDetailsPasswordService, passwordEncoder, authenticationEventPublisher))
            .authorizeHttpRequests(...)            // as in 01.06
            .formLogin(Customizer.withDefaults())
            .logout(Customizer.withDefaults());
    return http.build();
}
```

#### Explanation

The web chain's manager is built exactly like the bean, but its provider reads a different user store. It is deliberately **not** a bean. With two `AuthenticationManager` beans, `LoginController` could no longer simply inject "the" manager, and with two `UserDetailsService` beans Spring Security would stop configuring its global manager. A chain does not need a bean; it needs an object.

#### Expected result

```text
{"chain":2,"filter":"UsernamePasswordAuthenticationFilter","sameAsBean":false,
 "manager":{"id":"ProviderManager@3b77940f",
            "providers":["DaoAuthenticationProvider(PeopleOnlyUserDetailsService)"],"parent":null, ...}}
```

#### Verification

```bash
curl -c jar.txt -b jar.txt http://localhost:8080/login | grep _csrf          # copy the token
curl -i -c jar.txt -b jar.txt -d "username=partner&password=partner-password&_csrf=TOKEN" \
     http://localhost:8080/login
HTTP/1.1 302
Location: /login?error
# log: AUTHENTICATION failure: user=partner reason=BadCredentialsException
curl -u partner:partner-password http://localhost:8080/api/partner/report   # 200, unchanged
```

#### Common mistakes

- Making the second manager a `@Bean` too. Injecting `AuthenticationManager` then fails with "expected single matching bean but found 2".
- Forgetting the event publisher in the second manager. Failed logins on the login page would then disappear from the log, while those on the API stay visible.

> **Checkpoint #5**
>
> **Question.** The partner's password is correct on the login page, but the answer is "bad credentials". Was the password compared at all?
>
> **Answer.** No. `PeopleOnlyUserDetailsService` throws `UsernameNotFoundException` while the user is loaded, before any password check. The provider hides it as `BadCredentialsException`, like for mallory. For the login page, the partner simply does not exist.

### Step 9 · Document the login endpoint in Swagger

- **Goal:** Swagger UI shows the login endpoint without the Basic lock, and describes both managers.
- **Why it matters:** The app developers read the API in Swagger UI first.
- **Files created:** none
- **Files changed:** `web/LoginController.java`, `config/OpenApiConfig.java`

#### Code

```java
@PostMapping("/login")
@SecurityRequirements      // empty: no Basic header needed, the credentials are in the body
@Operation(summary = "Checks a user name and a password",
        description = "Open to everybody. Calls AuthenticationManager.authenticate(). Every failure "
                + "(wrong password, unknown user, disabled or locked account) gives the same 401, so the "
                + "response never tells whether a user exists. Nothing is stored: no session, no token.")
@ApiResponse(responseCode = "200", description = "Credentials accepted")
@ApiResponse(responseCode = "401", description = "Credentials refused, whatever the reason")
public LoginResponse login(@RequestBody LoginRequest request) { ... }
```

`OpenApiConfig` gets the new title "Tutorial 01.07 - AuthenticationManager", the two managers in its description, and frank in the list of users.

#### Explanation

The whole API declares HTTP Basic as its security requirement (01.05). An empty `@SecurityRequirements` on one operation removes it there, so Swagger UI shows no lock and sends no header.

#### Expected result

The "Login" group appears with `POST /api/auth/login`, without a lock icon.

#### Verification

Open Swagger UI, log in on the login page as bob, and try the endpoint with "Try it out" (Chapter 10).

#### Common mistakes

- Leaving the lock on the login endpoint: Swagger UI then sends the Basic header of the last *Authorize*, and the result depends on who was authorized, not on the body.

### Step 10 · Prove it with tests

- **Goal:** Every behaviour of this chapter is pinned by a test.
- **Why it matters:** A hand-built manager can lose a feature silently. Only a test notices.
- **Files created:** `AuthenticationManagerTests`, `ManagerPerChainTests`, `HandBuiltManagerPitfallsTests`, `LoginEndpointTests`, `PeopleOnlyUserDetailsServiceTests`
- **Files changed:** `BasicAuth`, `StoredUsersTests`, `AccessMatrixTests`, `SecurityEventsTests`

#### Code

```java
@ParameterizedTest(name = "{0} / {1} -> 401, reason {2}")
@CsvSource({
        "alice,   wrong,          BadCredentialsException",
        "mallory, secret,         BadCredentialsException",
        "carol,   carol-password, DisabledException",
        "carol,   wrong,          DisabledException",
        "frank,   frank-password, LockedException",
        "frank,   wrong,          LockedException"})
void everyFailureGivesTheSame401(String username, String password, String reason, CapturedOutput output)
        throws Exception {
    login(username, password)
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.detail").value("Invalid username or password."))
            .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));

    assertThat(output).contains("AUTHENTICATION failure: user=" + username + " reason=" + reason);
}
```

#### Explanation

One test method, six rows: the outside answer must be identical, the inside reason must be right. Chapter 13 lists all tests.

#### Expected result

```bash
./mvnw test
Tests run: 110, Failures: 0, Errors: 0, Skipped: 0
```

#### Verification

Remove `manager.setAuthenticationEventPublisher(...)` from `AuthenticationConfig` and run the tests again: the event tests and the six login rows fail, although every status code is still right.

#### Common mistakes

- Testing only status codes. The events and the erased password are invisible in a status code.

## 6. Verify the Behaviour

### Behaviour matrix

| # | Scenario / request | Expected | Observable evidence |
| --- | --- | --- | --- |
| 1 | alice, correct, `POST /api/auth/login` | 200 | name, roles, `credentialsErased: true`, no cookie |
| 2 | `ALICE`, correct | 200 | `"username":"alice"` |
| 3 | alice, wrong password | 401 | same body, no challenge; log `BadCredentialsException` |
| 4 | mallory (unknown) | 401 | same body; log `BadCredentialsException` |
| 5 | carol (disabled), correct | 401 | same body; log `DisabledException` |
| 6 | frank (locked), correct | 401 | same body; log `LockedException` |
| 7 | frank, wrong password | 401 | same body; log `LockedException` |
| 8 | empty JSON object `{}` | 401 | same body; log `user=` (empty name) |
| 9 | no body at all | 400 | the manager is never called |
| 10 | `GET /api/public/whoami` after row 1 | 200 | `"name":"anonymousUser"` |
| 11 | `GET /api/auth/login` | 401 | challenge: only `POST` is open |
| 12 | bob, Basic, `POST /api/hello` (no CSRF token) | 403 | other POSTs are still CSRF-checked |
| 13 | frank, Basic, `GET /api/hello` | 401 | challenge; event `AuthenticationFailureLockedEvent` |
| 14 | alice, login page | 302 | `Location: /`, session |
| 15 | partner, login page | 302 | `Location: /login?error`; log `BadCredentialsException` |
| 16 | partner, Basic, `GET /api/partner/report` | 200 | the API still knows the partner |
| 17 | bob, `GET /api/admin/authentication-manager` | 200 | chain 1 `sameAsBean: true`, chain 2 `false` |
| 18 | alice, same endpoint | 403 | role ADMIN required |

### Why did this happen?

#### Rows 1 and 2: the answer is a new object

The manager does not mark alice's request as "authenticated". It builds a new token from the *stored* user: that is why `ALICE` comes back as `alice`, and why the result has roles the request never had. Before returning it, the `ProviderManager` erases the password.

#### Rows 3 to 8: one face outside, many reasons inside

The provider throws a different exception for each reason, and the manager publishes a matching event (`AuthenticationFailureBadCredentialsEvent`, `...DisabledEvent`, `...LockedEvent`). Our handler deliberately ignores the difference. Rows 5 and 7 show why: the account flags are checked before the password, so the reason alone would tell an attacker that an account exists. Row 8 is a login without a name; the provider treats it as a user that cannot be found.

#### Rows 9 to 12: what the endpoint is not

Row 9 fails in Spring MVC, before our method runs. Row 10 shows that a successful `authenticate` call keeps nothing. Row 11: only `POST` was opened. Row 12: we excluded one path from CSRF, not the chain.

#### Rows 13 to 16: which manager answered

Row 13 comes from the bean, called by the `BasicAuthenticationFilter`: same order of checks, same event. Rows 14 and 15 come from the web chain's manager. For alice it behaves like the bean; for the partner, its user store has no such user. Row 16 shows that the API's manager was not touched.

#### Rows 17 and 18: looking inside

The ids prove which object each filter calls; the `/api/admin/**` rule of 01.02 protects the view. Chapter 9 explains how `HttpSecurity` decides which manager a filter gets.

### Request flow

```mermaid
flowchart TB
    R["POST /api/auth/login<br/>{username, password}"] --> CH["API chain<br/>CSRF skipped, permitAll"]
    CH --> LC["LoginController<br/>unauthenticated token"]
    LC --> PM["ProviderManager bean"]
    PM --> DAO["DaoAuthenticationProvider"]
    DAO --> L{"user found?"}
    L -- "no" --> BC["BadCredentialsException"]
    L -- "yes" --> F{"locked, disabled,<br/>expired?"}
    F -- "yes" --> AE["LockedException,<br/>DisabledException, ..."]
    F -- "no" --> P{"password<br/>matches?"}
    P -- "no" --> BC
    P -- "yes" --> OK["authenticated token,<br/>password erased"]
    BC --> H["@ExceptionHandler<br/>401, same body"]
    AE --> H
    OK --> R200["200 LoginResponse"]
```

*Figure 6.1 - Request flow of the JSON login. Three exits to the same 401, one exit to 200.*

> **Checkpoint #6**
>
> **Question.** Rows 6 and 13 are both frank with his correct password. Why does row 6 answer without a `WWW-Authenticate` header, while row 13 sends the challenge?
>
> **Answer.** Both are refused by the same manager with the same `LockedException`. The difference is who catches it. In row 6 our controller's `@ExceptionHandler` turns it into a JSON 401. In row 13 the `BasicAuthenticationFilter` catches it and calls the chain's entry point, which writes the Basic challenge (01.05). The manager decides *whether*; the caller decides *how to answer*.

## Part 3 · Understand

Now that the behaviour is built and verified: the concepts behind it, the code that produces it, and the internals of Spring Security that run it.

## 7. Core Concepts

Reused from earlier tutorials, in one line each: `UserDetailsService` and `InMemoryUserDetailsManager` hold the users (01.03); `PasswordEncoder` compares hashes (01.04); the `BasicAuthenticationFilter` reads the header (01.05); `FilterChainProxy` picks one of two chains (01.06); the `SecurityEventLogger` writes authentication events (01.02).

Met here, taught later: writing an `AuthenticationProvider` (01.08), where a login is kept between and during requests (`SecurityContext`, 01.09), the current user in a controller (01.10), custom entry points (01.12), account lockout after failed logins (module 12), tokens (module 03), CSRF (module 15).

#### AuthenticationManager

- **You see:** One method: `Authentication authenticate(Authentication authentication)`. Our `LoginController` calls it.
- **Spring stores:** Nothing by itself. It is an interface; the work is done by the implementation, almost always a `ProviderManager`.
- **Why it matters:** It is the single entry point of authentication. Every login mechanism, HTTP Basic, form login, our JSON endpoint and later tokens, ends with a call to it.
- **Mistakes:** Expecting it to log the user in. It only answers the question; keeping the answer is somebody else's job (Checkpoint #1).

The contract has exactly three outcomes:

| Outcome | Meaning | In this project |
| --- | --- | --- |
| An authenticated `Authentication` | "Yes, this is who it is." | alice: `isAuthenticated() == true`, roles, no password. |
| An `AuthenticationException` | "No, and here is why." | wrong password, unknown user, disabled, locked. |
| `null` | "I cannot decide." | Only used between a provider and its `ProviderManager`; a manager returns a result or throws. |

#### Authentication: question and answer

- **You see:** `UsernamePasswordAuthenticationToken.unauthenticated("alice", "alice-password")` going in; `"type":"UsernamePasswordAuthenticationToken"` coming out (row 1).
- **Spring stores:** A principal (the typed name, later the stored user), credentials (the password, later `null`), authorities and an `authenticated` flag.
- **Why it matters:** The same class is used for the question and for the answer. Only the flag and the content tell them apart.
- **Mistakes:** Using the three-argument constructor for the question. It sets `authenticated = true` before anybody checked anything.

#### ProviderManager

- **You see:** `"id":"ProviderManager@..."` with a list of `providers` and a `parent` in `/api/admin/authentication-manager`.
- **Spring stores:** An ordered list of `AuthenticationProvider`s, an optional parent manager, an event publisher and the flag `eraseCredentialsAfterAuthentication`.
- **Why it matters:** It lets one application support many kinds of login. It asks each provider "do you support this kind of token?", lets the first one that does decide, falls back to its parent, and finally throws `ProviderNotFoundException`.
- **Mistakes:** Forgetting the event publisher or the erasure flag when building one by hand (Chapter 14).

#### AuthenticationProvider and DaoAuthenticationProvider

- **You see:** `"DaoAuthenticationProvider(InMemoryUserDetailsManager)"`: one provider, and the user store it reads.
- **Spring stores:** The `UserDetailsService`, the `PasswordEncoder`, the optional `UserDetailsPasswordService`, and the flag `hideUserNotFoundExceptions`.
- **Why it matters:** It is the provider for user name and password. It loads the user, checks the account flags, compares the password, upgrades an old hash and builds the authenticated token. 01.08 writes a provider of our own.
- **Mistakes:** Writing a second password check next to it in a controller, with fewer checks.

#### AuthenticationException

- **You see:** Four reasons in the log, one answer in the response (rows 3 to 8).
- **Spring stores:** A class per reason, all subclasses of `AuthenticationException`: `BadCredentialsException`, `UsernameNotFoundException`, and the account status exceptions `DisabledException`, `LockedException`, `AccountExpiredException`, `CredentialsExpiredException`.
- **Why it matters:** The reason is useful to the operator and dangerous in the hands of the caller.
- **Mistakes:** Letting it escape a controller: the `ExceptionTranslationFilter` then answers with the chain's entry point, here the Basic challenge.

| Exception | Thrown when | Before or after the password check |
| --- | --- | --- |
| `UsernameNotFoundException` | the user store does not know the name | before; hidden as `BadCredentialsException` |
| `LockedException` | `accountNonLocked` is false (frank) | before |
| `DisabledException` | `enabled` is false (carol) | before |
| `AccountExpiredException` | `accountNonExpired` is false | before |
| `BadCredentialsException` | the password does not match | the password check itself |
| `CredentialsExpiredException` | `credentialsNonExpired` is false | after a correct password |
| `ProviderNotFoundException` | no provider supports the token type | no check at all |

#### Global and local managers

- **You see:** In Step 2: one small manager per chain, both with the same parent.
- **Spring stores:** The *global* manager is built once by `AuthenticationConfiguration` from the application's single `UserDetailsService` bean (or single `AuthenticationProvider` bean). Each `HttpSecurity` builds a *local* manager whose parent is the global one, unless you call `http.authenticationManager(...)`.
- **Why it matters:** It explains why a published bean was ignored in Step 3: the chains never asked for it.
- **Mistakes:** Publishing a bean and assuming every chain uses it. Check with the inspector or with a test.

#### Credential erasure

- **You see:** `"credentialsErased":true` in the login response.
- **Spring stores:** After a successful login, `ProviderManager` calls `eraseCredentials()` on the result. The token sets its credentials to `null` and asks the `User` principal to drop its password hash too.
- **Why it matters:** The result often lives longer than the request: in a session, in a log line, in a serialized object. Without the password it cannot leak it.
- **Mistakes:** Switching it off "because the password is needed later". If you need it later, you have a design problem (module 30 for secrets).

#### Authentication events

- **You see:** `AUTHENTICATION success` and `AUTHENTICATION failure ... reason=...` in the log, for all three login doors.
- **Spring stores:** An `AuthenticationEventPublisher` in each manager. Spring Boot registers a `DefaultAuthenticationEventPublisher` bean, which maps each exception to an event class (`LockedException` to `AuthenticationFailureLockedEvent`, ...).
- **Why it matters:** The events are how an application learns about failed logins without telling the caller. Module 12 counts them to lock accounts; module 29 stores them for auditing.
- **Mistakes:** A hand-built `ProviderManager` without a publisher uses a silent default that publishes nothing.

### A state view of one login attempt

```mermaid
stateDiagram-v2
    [*] --> Unauthenticated: request arrives
    Unauthenticated --> Authenticated: authenticate() succeeds
    Unauthenticated --> Refused: AuthenticationException
    Authenticated --> Erased: eraseCredentials()
    Erased --> [*]: returned to the caller
    Refused --> [*]: event published, caller answers
```

*Figure 7.1 - The token's life inside one authenticate() call. Nothing survives the request unless the caller keeps it.*

The "caller answers" step is where the doors differ: our controller writes a JSON 401, the `BasicAuthenticationFilter` writes the challenge, the login form redirects to `/login?error`.

> **Checkpoint #7**
>
> **Question.** Our bean and the web chain's manager are both `ProviderManager`s with one `DaoAuthenticationProvider`. What exactly is different between them, and what is the same?
>
> **Answer.** Only the `UserDetailsService` their provider reads: the real store for the bean, the people-only view for the web chain. The password encoder, the password upgrade service, the event publisher and the erasure flag are the same, because both are built by the same private method. That is why alice gets the same result at both doors, and the partner does not.

## 8. Source Code Deep Dive

### Component diagram

```mermaid
flowchart TB
    SC["SecurityConfig<br/>two chains"] --> AC["AuthenticationConfig"]
    AC --> BEAN["AuthenticationManager bean"]
    AC --> WEBM["web chain's manager"]
    WEBM --> PO["PeopleOnlyUserDetailsService"]
    BEAN --> UC["UserConfig<br/>InMemoryUserDetailsManager"]
    PO --> UC
    BEAN --> PC["PasswordConfig<br/>PasswordEncoder"]
    WEBM --> PC
    LC["LoginController"] --> BEAN
    INS["AuthenticationManagerInspector"] --> BEAN
    INS --> SC
    AMC["AuthenticationManagerController"] --> INS
    BEAN -.-> EV["SecurityEventLogger"]
    WEBM -.-> EV
```

*Figure 8.1 - Components. AuthenticationConfig builds both managers from the same ingredients.*

### AuthenticationConfig.java

- **Purpose:** Builds the two managers of the application.
- **Responsibilities:** Publish the `AuthenticationManager` bean; offer `webAuthenticationManager(...)` for the web chain; keep the building rules in one private method, `providerManager(...)`.
- **Dependencies:** `UserDetailsService` and `UserDetailsPasswordService` (the same `InMemoryUserDetailsManager`), `PasswordEncoder`, `AuthenticationEventPublisher`.
- **Lifecycle:** The bean is created at startup, before the chains, because the API chain's bean method asks for it. The web manager is created inside the web chain's bean method.
- **Methods:** `authenticationManager(...)`: the bean, all users. `webAuthenticationManager(...)`: static, not a bean, wraps the user store in `PeopleOnlyUserDetailsService`. `providerManager(...)`: one `DaoAuthenticationProvider` with encoder and upgrade service, one `ProviderManager` with publisher and erasure.
- **Design decisions:** One building method, so the two managers cannot drift apart. Every setter is written out, even the default `setEraseCredentialsAfterAuthentication(true)`, so the reader sees the complete list.

### PeopleOnlyUserDetailsService.java

- **Purpose:** The user store as the login page should see it.
- **Responsibilities:** Delegate to the real store; refuse accounts with `ROLE_PARTNER` with a `UsernameNotFoundException`.
- **Dependencies:** Any `UserDetailsService`.
- **Lifecycle:** Created once, with the web chain's manager. Not a bean.
- **Methods:** `loadUserByUsername`: load, check the roles, return or throw.
- **Design decisions:** A decorator instead of a second user store: there is still exactly one place where users and passwords live. The exception is the same as for an unknown user, so the login page leaks nothing.

### SecurityConfig.java

- **Purpose:** The two chains of 01.06, each with a manager we chose.
- **Responsibilities:** API chain: `.authenticationManager(bean)`, `POST /api/auth/login` open and excluded from CSRF. Web chain: `.authenticationManager(webAuthenticationManager(...))`.
- **Dependencies:** The `AuthenticationManager` bean; the four ingredients for the web manager.
- **Lifecycle:** Both bean methods run once at startup; `http.build()` creates the filters and hands each login filter its manager.
- **Methods:** `apiSecurityFilterChain`, `webSecurityFilterChain`; the constants `REALM` and `LOGIN_ENDPOINT`.
- **Design decisions:** The login endpoint uses an exact `POST` matcher in `permitAll`, so `GET /api/auth/login` stays protected (row 11).

### LoginController.java

- **Purpose:** The JSON login endpoint.
- **Responsibilities:** Turn the body into an unauthenticated token, call the manager, describe the result; turn every `AuthenticationException` into one 401.
- **Dependencies:** The `AuthenticationManager` bean only.
- **Lifecycle:** A singleton; `login` runs per request after the API chain let the request through.
- **Methods:** `login(LoginRequest)`: question, answer, response. `loginFailed(AuthenticationException)`: `@ExceptionHandler`, returns a `ProblemDetail` with status 401.
- **Design decisions:** The handler lives in this controller, not in a global advice, so it cannot change the answers of other endpoints. The response says explicitly that nothing was stored.

### AuthenticationManagerInspector.java and AuthenticationManagerController.java

- **Purpose:** Show which manager each login filter calls.
- **Responsibilities:** Walk the filters of every chain, read the `authenticationManager` field of the two login filters, describe each `ProviderManager` with its providers, user store, publisher and parent.
- **Dependencies:** `List<SecurityFilterChain>` (sorted by `@Order`), the `AuthenticationManager` bean.
- **Lifecycle:** Reads at call time; nothing is cached.
- **Methods:** `bean()`, `chains()`, `describe(AuthenticationManager)`, `describe(AuthenticationProvider)`.
- **Design decisions:** Private fields are read with `DirectFieldAccessor`. Acceptable in a teaching tool that tests protect; never in production code.

### LoginRequest and LoginResponse

`LoginRequest` is a record with its own `toString()` that never prints the password. `LoginResponse` carries the name, the flag, the authorities, the token class, `credentialsErased` and a message. Neither contains the password or its hash.

### Important design decisions

- **Exactly one `AuthenticationManager` bean.** Injection stays simple, and nothing can pick the wrong one.
- **Build managers by hand, completely.** Visible configuration, but the duty to set every part (Chapter 14).
- **Same answer outside, exact reason inside.** The handler ignores the subclass; the events keep it.
- **Restrict users per door with a view, not a copy.** One user store, filtered where needed.

## 9. Spring Security Internals

### Three doors, two managers

```mermaid
flowchart TB
    T["Tomcat"] --> FCP["FilterChainProxy"]
    FCP -->|"/api/**"| API["API chain"]
    FCP -->|"any request"| WEB["web chain"]
    API --> BAF["BasicAuthenticationFilter"]
    API --> DS1["DispatcherServlet"]
    DS1 --> LC["LoginController"]
    WEB --> UPF["UsernamePasswordAuthenticationFilter"]
    BAF --> PM["ProviderManager bean"]
    LC --> PM
    UPF --> WM["web ProviderManager"]
    PM --> D1["DaoAuthenticationProvider"]
    WM --> D2["DaoAuthenticationProvider"]
```

*Figure 9.1 - Security flow. Two filters and one controller call authenticate(); the chain decides which manager a filter gets.*

### The filter chains

The chains themselves are those of 01.06. The login filter of each chain is where the manager is called:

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
| 11 | `SessionManagementFilter` |
| 12 | `ExceptionTranslationFilter` |
| 13 | `AuthorizationFilter` |

*API chain, 13 filters. Green: the filter that calls the AuthenticationManager bean. The CsrfFilter (5) now lets POST /api/auth/login through; the AuthorizationFilter (13) permits it; the controller then calls the same bean. Bold: the filters used in this tutorial.*

*Figure 9.2 - The API chain. The login endpoint's own call to the manager happens after filter 13, in the controller.*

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
| 11 | `RequestCacheAwareFilter` |
| 12 | `SecurityContextHolderAwareRequestFilter` |
| 13 | `AnonymousAuthenticationFilter` |
| 14 | `ExceptionTranslationFilter` |
| 15 | `AuthorizationFilter` |

*Web chain, 15 filters. Green: the filter that calls the web chain's own, people-only manager on POST /login. Bold: the filters used in this tutorial.*

*Figure 9.3 - The web chain. Same filters as in 01.06; only the manager behind filter 7 changed.*

### Inside ProviderManager

```java
// simplified from the Spring Security 7.2 source
public Authentication authenticate(Authentication authentication) {
    AuthenticationException lastException = null;
    Authentication result = null;
    for (AuthenticationProvider provider : getProviders()) {
        if (!provider.supports(authentication.getClass())) {
            continue;                                         // not my kind of token
        }
        try {
            result = provider.authenticate(authentication);
            if (result != null) {
                break;                                        // first answer wins
            }
        }
        catch (AccountStatusException ex) {                   // locked, disabled, expired
            publishFailure(ex);
            throw ex;                                         // stop at once, ask nobody else
        }
        catch (AuthenticationException ex) {
            lastException = ex;                               // remember, try the next one
        }
    }
    if (result == null && parent != null) {
        result = parent.authenticate(authentication);         // the parent decides
    }
    if (result != null) {
        if (eraseCredentialsAfterAuthentication) {
            ((CredentialsContainer) result).eraseCredentials();
        }
        eventPublisher.publishAuthenticationSuccess(result);
        return result;
    }
    if (lastException == null) {
        lastException = new ProviderNotFoundException("No AuthenticationProvider found for ...");
    }
    publishFailure(lastException);
    throw lastException;
}
```

Three details explain this tutorial's behaviour. An account status exception ends the search immediately: a locked user is not retried with another provider. A bad password is only remembered, so another provider (or the parent) could still accept the user. And events are published by the manager that answered, so a manager without a publisher is silent.

### Inside DaoAuthenticationProvider

The order of checks, from `AbstractUserDetailsAuthenticationProvider`, the parent class of `DaoAuthenticationProvider`:

1. **Load the user** with the `UserDetailsService`. `UsernameNotFoundException` becomes `BadCredentialsException` (`hideUserNotFoundExceptions`). To keep the timing of an unknown user close to that of a known one, the provider still runs one password comparison against a dummy hash.
2. **Pre-authentication checks**: locked, disabled, account expired.
3. **Password check** with the `PasswordEncoder`.
4. **Post-authentication check**: credentials expired.
5. **Success**: upgrade the hash if `upgradeEncoding` says so and a `UserDetailsPasswordService` is set (01.04), then build an authenticated `UsernamePasswordAuthenticationToken` with the stored user as principal, its authorities plus `FACTOR_PASSWORD`.

### Where the managers come from

```mermaid
flowchart TB
    AC["AuthenticationConfiguration"] --> G{"exactly one<br/>UserDetailsService bean?"}
    G -- "yes" --> GM["global ProviderManager<br/>DaoAuthenticationProvider"]
    G -- "no" --> GB["fall back to an<br/>AuthenticationManager bean"]
    HS["HttpSecurity of a chain"] --> Q{"http.authenticationManager(...)<br/>called?"}
    Q -- "yes" --> USE["use exactly that manager"]
    Q -- "no" --> LOC["build a local ProviderManager<br/>parent = global manager"]
    GM -.-> LOC
```

*Figure 9.4 - How HttpSecurity decides which manager a chain gets.*

`AuthenticationConfiguration` builds the global manager from configurers. One of them looks for exactly one `UserDetailsService` bean and wraps it in a `DaoAuthenticationProvider`, together with the single `PasswordEncoder`, `UserDetailsPasswordService` and `CompromisedPasswordChecker` beans, if there are any. That is the line `Global AuthenticationManager configured with UserDetailsService bean with name userDetailsService` in the startup log. Only if nothing could be built does it fall back to an `AuthenticationManager` bean. Our application has a `UserDetailsService` bean, so the global manager is still built, but no chain uses it any more.

Each chain's `HttpSecurity` gets that global manager as the parent of its own builder. Configurers like `anonymous()` add providers to the local builder. When the chain is built, `HttpSecurity` either takes the manager you passed or builds the local one, stores it as a shared object, and the login configurers (`httpBasic()`, `formLogin()`) give it to their filters.

### Sequence: alice on the JSON login

```mermaid
sequenceDiagram
    participant C as App
    participant F as API chain filters
    participant LC as LoginController
    participant PM as ProviderManager
    participant DAO as DaoAuthenticationProvider
    participant U as InMemoryUserDetailsManager
    C->>F: POST /api/auth/login
    F->>F: CsrfFilter skips, AuthorizationFilter permits
    F->>LC: login(alice, ...)
    LC->>PM: authenticate(unauthenticated)
    PM->>DAO: supports? yes
    DAO->>U: loadUserByUsername(alice)
    U-->>DAO: UserDetails, bcrypt hash
    DAO->>DAO: flags ok, password ok
    DAO-->>PM: authenticated token
    PM->>PM: eraseCredentials, success event
    PM-->>LC: authenticated token
    LC-->>C: 200 LoginResponse
```

*Figure 9.5 - Sequence of a successful JSON login.*

### Sequence: the partner on the login page

```mermaid
sequenceDiagram
    participant B as Browser
    participant UPF as UsernamePasswordAuthenticationFilter
    participant WM as web ProviderManager
    participant DAO as DaoAuthenticationProvider
    participant PO as PeopleOnlyUserDetailsService
    B->>UPF: POST /login partner
    UPF->>WM: authenticate(unauthenticated)
    WM->>DAO: authenticate
    DAO->>PO: loadUserByUsername(partner)
    PO-->>DAO: UsernameNotFoundException
    DAO-->>WM: BadCredentialsException
    WM->>WM: failure event
    WM-->>UPF: BadCredentialsException
    UPF-->>B: 302 /login?error
```

*Figure 9.6 - Sequence of a refused technical account on the login page.*

### Internal classes, in execution order

| # | Class | Role in a JSON login |
| --- | --- | --- |
| 1 | `FilterChainProxy` | Picks the API chain for `/api/auth/login`. |
| 2 | `CsrfFilter` | Skips the check for the excluded path. |
| 3 | `BasicAuthenticationFilter` | No Basic header: does nothing. |
| 4 | `AnonymousAuthenticationFilter` | Makes the request anonymous. |
| 5 | `AuthorizationFilter` | `permitAll` for `POST /api/auth/login`. |
| 6 | `LoginController` | Builds the question, calls the manager. |
| 7 | `ProviderManager` | Finds the provider, erases, publishes. |
| 8 | `DaoAuthenticationProvider` | Loads, checks flags, checks the password. |
| 9 | `DefaultAuthenticationEventPublisher` | Turns the result into an event. |
| 10 | `SecurityEventLogger` | Writes the log line. |

### Who answers a failure

The manager never writes a response. It throws. What the client sees depends on who catches the exception: our `@ExceptionHandler` (JSON 401), the `BasicAuthenticationFilter` (the entry point's challenge), the `UsernamePasswordAuthenticationFilter` (its failure handler's redirect to `/login?error`), or, when nobody catches it inside the controller, the `ExceptionTranslationFilter` (the entry point again). 01.12 replaces the entry point.

> **Checkpoint #8**
>
> **Question.** In Step 2, the chains' local managers had `AnonymousAuthenticationProvider`. After Step 4 the API chain's manager does not. Why does anonymous access to `/api/public/whoami` still work?
>
> **Answer.** The `AnonymousAuthenticationFilter` creates the anonymous token itself and puts it in place; it never asks a manager. The provider only exists to validate anonymous tokens that someone *does* pass to a manager, which does not happen in this application. The configurer added it to the local builder, and that builder is simply not used any more.

## Part 4 · Run and Test

Run the application in Swagger UI, in Docker and in the test suite, and check every row of the behaviour matrix by hand.

## 10. Swagger/OpenAPI Guide

### How to start Swagger

1. Start the application: `./mvnw spring-boot:run`.
2. Open <http://localhost:8080/swagger-ui.html> in a private browser window.
3. Swagger UI belongs to the web chain, so the generated login page appears. Log in as `bob` / `bob-password`. This login is checked by the web chain's people-only manager.
4. Try the same with `partner` / `partner-password` in another private window: "Bad credentials". The partner cannot open Swagger UI any more (row 15).

> *Screenshot placeholder: the login page with "Bad credentials" after the partner's attempt*

### How to authenticate

As in 01.06, there are two logins in Swagger UI, one per chain:

- **For the web chain:** the session from the login page. It loads Swagger UI and `/v3/api-docs`.
- **For the API chain:** the **Authorize** button and the *basicAuth* dialog. Every operation with a lock icon sends the `Authorization` header.
- **For the login endpoint:** nothing. `POST /api/auth/login` has no lock icon; the credentials go in the request body.

> *Screenshot placeholder: the "Login" group with POST /api/auth/login, without a lock icon*

### How to test endpoints

1. Open `POST /api/auth/login`, click *Try it out*, enter `{"username": "alice", "password": "alice-password"}` and execute: 200 with `"credentialsErased": true`.
2. Change the password to `wrong`: 401 with `"detail": "Invalid username or password."`. No browser dialog appears, because the answer has no challenge.
3. Try `carol`, `frank` and `mallory`: the same 401 each time. Watch the application log: three different reasons.
4. Click *Authorize*, enter bob, and execute `GET /api/admin/authentication-manager`: chain 1 uses the bean, chain 2 a people-only manager.

> *Screenshot placeholder: GET /api/admin/authentication-manager as bob, with both chains and their managers*

> **Authorize does not affect the login endpoint**
>
> Because `@SecurityRequirements` is empty on `POST /api/auth/login`, Swagger UI does not send the Basic header there, even after *Authorize*. The answer depends only on the body. Send the header anyway with curl and a wrong password, and the `BasicAuthenticationFilter` refuses the request before the controller runs.

### Endpoint reference

| Endpoint | Chain and security | Request | Response | Errors |
| --- | --- | --- | --- | --- |
| `POST /api/auth/login` | API, `permitAll()`, no CSRF | JSON `LoginRequest` | `LoginResponse` | 401 `problem+json` for every failure, 400 without body |
| `GET /api/admin/authentication-manager` | API, `hasRole("ADMIN")` | Basic header | `AuthenticationManagerResponse` | 401, 403 |
| `GET /api/public/whoami` | API, `permitAll()` | optional Basic header | `CallerResponse` | 401 if the header is wrong |
| `GET /api/hello` | API, `authenticated()` | Basic header | `MessageResponse` | 401 with challenge |
| `GET /api/user/profile` | API, `hasRole("USER")` | Basic header | `MessageResponse` | 401, 403 |
| `GET /api/partner/report` | API, `hasRole("PARTNER")` | Basic header | `MessageResponse` | 401, 403 |
| `GET /api/admin/report`, `/api/admin/users/{username}`, `/api/admin/filter-chains` | API, `hasRole("ADMIN")` | Basic header | as in 01.06 | 401, 403 (404 for an unknown user) |
| `GET /`, `GET /account` | web | session cookie for `/account` | text | 302 to `/login` |

## 11. Database and H2 Guide

### Database design

This tutorial has **no database**. Both managers read the six users of the `InMemoryUserDetailsManager`, one directly and one through the people-only view.

When users move into a database (02.07), the managers do not change. Only the `UserDetailsService` given to the `DaoAuthenticationProvider` is replaced; `PeopleOnlyUserDetailsService` wraps the new one just as well.

```mermaid
erDiagram
    USERS ||--o{ AUTHORITIES : has
    USERS {
        varchar username PK "frank"
        varchar password "{bcrypt}$2a$10$B0Ao..."
        boolean enabled "true"
        boolean account_non_locked "false (planned)"
    }
    AUTHORITIES {
        varchar username FK
        varchar authority "ROLE_USER"
    }
```

*Figure 11.1 - Preview (02.07): the same users in tables. The standard schema has only "enabled"; a lock flag needs its own column (module 12).*

> **Security considerations for the future tables**
>
> A lock is not the same as a disable. A lock is usually set by the application after failed logins and lifted after a while or by the owner; a disable is set by an administrator. Store them separately, with the time the lock was set, so that module 12 can lift it automatically. Never store the reason for a failed login together with the password data.

### H2 file database

The series uses an H2 file database (`jdbc:h2:file:./database/securitydb`) from the first tutorial that stores data. Tutorial 01.07 stores nothing on disk.

### Configuration (preview)

```properties
spring.datasource.url=jdbc:h2:file:./database/securitydb
spring.datasource.username=sa
spring.datasource.password=
spring.h2.console.enabled=true
spring.h2.console.path=/h2-console
```

### H2 Console

From 02.07 on, the console is served at `/h2-console` by the web chain, so only people who pass the people-only manager can reach its login page. The console's own database login is a separate, second password.

> *Screenshot placeholder: H2 console with the USERS table (from tutorial 02.07 on)*

### Useful queries (from 02.07 on)

```text
-- Accounts that cannot log in at the moment
SELECT username, enabled FROM users WHERE enabled = FALSE;

-- Technical accounts, which the login page refuses
SELECT username FROM authorities WHERE authority = 'ROLE_PARTNER';
```

### Inspecting data

In this tutorial, inspect the users through `GET /api/admin/users/{username}` as bob (frank shows `"accountNonLocked": false`), and the managers through `GET /api/admin/authentication-manager`.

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
    image: tutorial-01-07-authentication-manager
    container_name: tutorial-01-07-authentication-manager
    ports:
      - "8080:8080"
    # No environment variables for the users: they are defined in code (UserConfig), as BCrypt hashes.
    # Passwords travel in the Basic header, the login form and the JSON login body: in production, put TLS in front.
```

### Environment variables

None. The managers are built in code. `SPRING_SECURITY_USER_NAME` and `SPRING_SECURITY_USER_PASSWORD` would be ignored, because the application declares its own `UserDetailsService` (`SpringBootBacksOffTests`).

### Running locally

```bash
./mvnw package               # Windows: mvnw.cmd package
docker compose up --build
curl -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" \
     -d '{"username":"alice","password":"alice-password"}'                 # 200
docker compose down
```

### Several containers

The JSON login endpoint keeps nothing, so any container can answer any login. But each container has its own managers and its own in-memory users: a lock set in one container (module 12) would be unknown to the others until the users move to a shared database.

### Verify the container

```bash
curl -s -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" \
     -d '{"username":"frank","password":"frank-password"}'
{"detail":"Invalid username or password.","status":401,"title":"Unauthorized"}
docker compose logs app | grep "AUTHENTICATION failure"
... AUTHENTICATION failure: user=frank reason=LockedException
```

The caller and the operator see different things, also in the container.

## 13. Testing Guide

110 tests in twelve classes. Run them with `./mvnw test`. Until 01.14 the tests use plain MockMvc and a hand-made Basic header; 01.14 introduces `spring-security-test`.

### Unit tests: AuthenticationManagerTests and PeopleOnlyUserDetailsServiceTests

`AuthenticationManagerTests` (11 tests) calls the bean directly, without HTTP. It is the clearest description of the contract.

| Test | What it proves |
| --- | --- |
| `theBeanIsAProviderManagerWithOneDaoAuthenticationProvider` | What the bean is made of. |
| `theQuestionIsAnUnauthenticatedToken` | `unauthenticated(...)`: not authenticated, no authorities. |
| `correctCredentialsReturnANewAuthenticatedToken` | A new object comes back; the question stays unauthenticated. |
| `thePasswordIsErasedFromTheResult` | `getCredentials()` is `null`. |
| `thePrincipalIsTheStoredUserNotTheTypedName` | `ALICE` in, `alice` out. |
| `aWrongPasswordIsBadCredentials`, `anUnknownUserIsAlsoBadCredentials` | The hidden "user not found". |
| `aDisabledAccountIsDisabledException`, `aLockedAccountIsLockedException` | One exception per account state. |
| `theAccountFlagsAreCheckedBeforeThePassword` | frank with a wrong password: still `LockedException`. |
| `aTokenTypeNoProviderSupportsIsProviderNotFound` | A `TestingAuthenticationToken`: `ProviderNotFoundException`. |

`PeopleOnlyUserDetailsServiceTests` (3 tests) needs no Spring context at all: an `InMemoryUserDetailsManager` with two users, wrapped by the view.

### Security tests: ManagerPerChainTests and HandBuiltManagerPitfallsTests

`ManagerPerChainTests` (10 tests) checks which manager answers where: exactly one bean; the API chain uses it; the web chain has its own with the people-only store; neither has a parent and both publish events; bob may see them and alice may not; the partner is refused by the login page and accepted by Basic and the JSON login; alice and bob still use the login page.

`HandBuiltManagerPitfallsTests` (2 tests) builds managers inside the test to show what a missing line costs:

```java
@Test
void withoutAnEventPublisherNoEventIsPublished() {
    ProviderManager manager = new ProviderManager(provider());

    Authentication result = manager.authenticate(
            UsernamePasswordAuthenticationToken.unauthenticated("alice", "alice-password"));

    assertThat(result.isAuthenticated()).isTrue();
    assertThat(events.stream(AuthenticationSuccessEvent.class)).isEmpty();
}
```

### Security tests: LoginEndpointTests

16 tests (one of them a parameterized test with six rows) cover the JSON login over HTTP: accepted logins, the identical 401 for every failure with the right reason in the log, the 400 without a body, no session and no cookie, the next request anonymous, only `POST` open, CSRF still active for other POSTs, and a wrong Basic header failing before the controller runs.

### Security tests: SecurityEventsTests, HttpBasicHeaderTests, FilterChainTests, RealServerStatusCodeTests

`SecurityEventsTests` grows to 9 tests: frank's `AuthenticationFailureLockedEvent` through Basic, the same events from the login endpoint, and the partner's `BadCredentialsException` on the login page. The other three classes run unchanged: the chains still speak HTTP Basic and form login exactly as in 01.06.

### Integration tests: AccessMatrixTests, StoredUsersTests, SpringBootBacksOffTests

`AccessMatrixTests` (21) adds frank's 401. `StoredUsersTests` (6) checks that all six users are BCrypt hashes and that frank is enabled but locked. `SpringBootBacksOffTests` (2) is unchanged.

### Behaviour matrix coverage

| Row | Test |
| --- | --- |
| 1 | `aliceIsAccepted`, `aSuccessfulLoginCreatesNoSessionAndNoCookie` |
| 2 | `theStoredNameIsReturnedNotTheTypedOne` |
| 3 to 7 | `everyFailureGivesTheSame401` (six rows) |
| 8 | `anEmptyJsonObjectIsRefusedLikeAWrongPassword` |
| 9 | `aMissingBodyIsABadRequest` |
| 10 | `theNextRequestIsStillAnonymous` |
| 11 | `onlyPostIsOpen` |
| 12 | `theLoginEndpointNeedsNoCsrfTokenButOtherPostsDo` |
| 13 | `lockedFrankGets401EvenWithTheCorrectPassword`, `lockedFrankFailsWithALockedEventThroughHttpBasic` |
| 14 | `peopleStillUseTheLoginPage` |
| 15 | `thePartnerCannotUseTheLoginPage`, `thePartnerOnTheLoginPageIsABadCredentialsFailure` |
| 16 | `thePartnerStillUsesTheApiWithBasic`, `partnerReadsThePartnerReport` |
| 17 | `bobCanSeeTheManagers`, `theApiChainUsesTheBean`, `theWebChainHasAManagerOfItsOwn` |
| 18 | `aliceMayNotSeeTheManagers` |

### Manual tests with curl and Swagger

Chapter 3 and Steps 5 to 8 contain every curl command. Keep a second terminal open with the application log: for this tutorial the log is half of the result.

### Manual tests with Postman

Import `postman/collection.json` and `postman/environment.json` and select *Tutorial 01.07 - Local*. The environment holds the six users. Run the collection in order.

| # | Request | Expected |
| --- | --- | --- |
| 1 | `POST /api/auth/login` as alice | 200, `credentialsErased`, no cookie |
| 2 | wrong password | 401, same body, no challenge |
| 3 | unknown user mallory | 401, same body |
| 4 | disabled carol | 401, same body |
| 5 | locked frank | 401, same body |
| 6 | `GET /api/public/whoami` right after | 200, `anonymousUser` |
| 7 | `GET /api/hello` as alice with Basic | 200 |
| 8 | `GET /api/hello` as frank with Basic | 401 with challenge |
| 9 | `GET /api/admin/authentication-manager` as bob | 200: API chain uses the bean, web chain its own |
| 10 | the same as alice | 403 |

> **The login page is not in the collection**
>
> A form login needs the CSRF token from the login page and a cookie, which makes it awkward in Postman. Test the partner's refusal in the browser (Chapter 10) or with the curl commands of Step 8.

## Part 5 · Produce

What goes wrong in real projects, what changes in production, and how to talk about it in an interview.

## 14. Common Mistakes

### 1 · Publishing a bean and assuming the chains use it

> **❌ Wrong approach**
>
> ```java
@Bean
AuthenticationManager authenticationManager(...) { ... }   // and nothing else
```

**Why it happens.** It looks like Spring's usual "declare a bean and the default backs off". **Risk.** In Spring Security 7.2 every chain still builds its own manager with the global one as parent (Step 3). Two password checks exist side by side, and a later change to one of them does not reach the other.

> **✅ Correct approach**
>
> ```java
http.authenticationManager(authenticationManager)   // in every chain that should use it
```

**Verification.** `GET /api/admin/authentication-manager`: `sameAsBean: true`; `theApiChainUsesTheBean`.

### 2 · A hand-built manager without an event publisher

> **❌ Wrong approach**
>
> ```text
return new ProviderManager(provider);
```

**Why it happens.** The example in a blog post only needed one line. **Risk.** `ProviderManager`'s default publisher publishes nothing. No success or failure events, no audit lines, and module 12's lockout would never count a failed login. Every status code stays right, so nobody notices.

> **✅ Correct approach**
>
> ```text
ProviderManager manager = new ProviderManager(provider);
manager.setAuthenticationEventPublisher(authenticationEventPublisher);   // Spring Boot's bean
```

**Verification.** `withoutAnEventPublisherNoEventIsPublished` shows the gap; `neitherManagerHasAParentAndBothPublishEvents` and the six login rows guard the fix.

### 3 · Forgetting the password encoder or the upgrade service

> **❌ Wrong approach**
>
> ```text
DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
return new ProviderManager(provider);
```

**Why it happens.** It works in the first test. **Risk.** Without `setPasswordEncoder`, the provider creates its own `DelegatingPasswordEncoder`: today the same, tomorrow not, if the application changes its encoder. Without `setUserDetailsPasswordService`, old hashes are never upgraded at login (01.04), and nothing reports it.

> **✅ Correct approach**
>
> Pass the application's beans: `setPasswordEncoder(passwordEncoder)` and `setUserDetailsPasswordService(userDetailsPasswordService)`. Keep the building in one method, as in `AuthenticationConfig.providerManager(...)`.

**Verification.** Exercise 4 brings back 01.04's legacy user and proves the upgrade.

### 4 · Telling the caller why the login failed

> **❌ Wrong approach**
>
> ```java
@ExceptionHandler(AuthenticationException.class)
ProblemDetail loginFailed(AuthenticationException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
}
```

**Why it happens.** "User account is locked" looks helpful. **Risk.** Account status is checked before the password, so anybody can learn that frank exists and is locked, without knowing his password (Step 7). That is user enumeration.

> **✅ Correct approach**
>
> One fixed message for every `AuthenticationException`; the reason goes to the log through the events.

**Verification.** `everyFailureGivesTheSame401`, six rows, one body.

### 5 · Letting the exception escape the controller

> **❌ Wrong approach**
>
> ```java
@PostMapping("/login")
public LoginResponse login(@RequestBody LoginRequest request) {
    Authentication result = authenticationManager.authenticate(...);   // no handler anywhere
    ...
}
```

**Why it happens.** The 401 looks correct in a quick test. **Risk.** The `ExceptionTranslationFilter` answers with the chain's entry point: `WWW-Authenticate: Basic`. Browsers and web views open their login dialog over the app's own login screen.

> **✅ Correct approach**
>
> An `@ExceptionHandler(AuthenticationException.class)` in the login controller that returns the 401 itself.

**Verification.** `header().doesNotExist(WWW_AUTHENTICATE)` in `everyFailureGivesTheSame401`.

### 6 · A second manager as a second bean

> **❌ Wrong approach**
>
> ```java
@Bean AuthenticationManager authenticationManager(...) { ... }
@Bean AuthenticationManager webAuthenticationManager(...) { ... }
```

**Why it happens.** Everything else in the configuration is a bean. **Risk.** Every `AuthenticationManager` injection point fails at startup with "expected single matching bean but found 2". With `@Primary` it starts, but a class can now silently receive the wrong manager.

> **✅ Correct approach**
>
> One bean for the manager your code injects. Build other managers as plain objects and pass them to `http.authenticationManager(...)`.

**Verification.** `thereIsExactlyOneAuthenticationManagerBean`.

### 7 · Checking the password yourself

> **❌ Wrong approach**
>
> ```java
UserDetails user = userDetailsService.loadUserByUsername(request.username());
if (!passwordEncoder.matches(request.password(), user.getPassword())) {
    throw new BadCredentialsException("Bad credentials");
}
```

**Why it happens.** The developer did not know the manager could be injected. **Risk.** carol and frank can log in (no flag checks); an unknown user throws `UsernameNotFoundException` and becomes a different answer; no events, no hash upgrade, no erasure, no timing protection.

> **✅ Correct approach**
>
> `authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(...))`. One place decides what a valid login is.

**Verification.** `aDisabledAccountIsDisabledException`, `aLockedAccountIsLockedException`.

## 15. Production Considerations

### Security risks

- **Brute force and credential stuffing.** A JSON login endpoint is the easiest target in the application: no page, no CSRF token, one request per guess. Add rate limiting and lockout (module 12) before exposing it.
- **User enumeration.** Same body, same status, and roughly the same time for every failure. `DaoAuthenticationProvider` already runs a dummy hash for unknown users; do not add work that only happens for known ones.
- **Passwords in transit and in logs.** TLS in front of everything. Never log request bodies of the login endpoint; `LoginRequest.toString()` hides the password as a second line of defence.

### Best practices

- One manager per kind of question, used by every door that asks it.
- Build managers in one method that sets everything; test the parts you cannot see (events, erasure).
- Restrict users per door with a view on the store or, from 01.08 on, a provider of your own; never with a copy of the users.
- Keep the login endpoint's error handler local to that controller.

### Performance

A login costs one BCrypt comparison, about 50 to 100 ms at strength 10, by design. The JSON endpoint does not change that, but it makes it cheap for a client to ask often. Clients should check once and then reuse the credentials (or a token, module 03), not call the login endpoint before every request.

### Scalability

The managers keep no state between calls, and the login endpoint creates no session, so any instance can answer any login. State only appears with lockout counters (module 12), which must then live in a shared store.

### Monitoring

Count failure events by reason and by user: a burst of `BadCredentialsException` for many names from one address is credential stuffing; many for one name is a brute-force attempt; `LockedException` for a real customer is a support call waiting to happen.

### Logging

Log the user name and the exception class, as `SecurityEventLogger` does. Never log the password, the hash or the full request body. Treat user names as personal data in your log retention rules.

### Observability

Module 29 turns the authentication events into metrics and stored audit records. The prerequisite is the one from mistake 2: every manager must publish.

### Containerization and cloud deployment

No change to the image. Behind a load balancer or an API gateway, the login endpoint is the place for the strictest request limits. Make sure the gateway does not log request bodies either.

### Configuration and secrets

The managers have no secrets of their own. The users still come from code; module 30 moves credentials out of the source.

### Maintenance and upgrades

A manager built by hand does not pick up new defaults of future Spring Security versions automatically. Spring Security 6.3 added the `CompromisedPasswordChecker` to the provider of the global manager, for example; a hand-built provider only gets it if you set it. Read the release notes for `DaoAuthenticationProvider` and `ProviderManager` at every upgrade, and keep the inspector tests: they show at once if a chain stops using your manager.

## 16. Interview Preparation

### Beginner questions

**1. What is an AuthenticationManager?**

**Short answer:** The interface with one method, `authenticate(Authentication)`, that decides whether a login is valid.

**Detailed explanation:** It receives an unauthenticated token, for example a user name and a password, and returns an authenticated token with the user and its authorities, or throws an `AuthenticationException`.

**Real-world context:** Every login filter of Spring Security calls it; your own login endpoint can call it too.

**2. What is the difference between the token before and after authenticate()?**

**Short answer:** Before: the typed name and password, not authenticated. After: the stored user, its authorities, authenticated, without the password.

**Detailed explanation:** The manager returns a new object. `UsernamePasswordAuthenticationToken.unauthenticated(...)` builds the question; providers build the answer with `authenticated(...)`.

**Real-world context:** Logging the wrong one leaks a password; checking `isAuthenticated()` on the wrong one is a bug.

**3. Why does an unknown user give the same error as a wrong password?**

**Short answer:** To avoid user enumeration.

**Detailed explanation:** `DaoAuthenticationProvider` turns `UsernameNotFoundException` into `BadCredentialsException` (`hideUserNotFoundExceptions`), and runs a dummy password check so the timing is similar.

**Real-world context:** OWASP's authentication guidance asks for generic error messages for exactly this reason.

### Intermediate questions

**4. How does ProviderManager choose a provider?**

**Short answer:** In order: the first provider that supports the token type and returns a result wins.

**Detailed explanation:** Unsupported providers are skipped. A `BadCredentialsException` is remembered and the next provider is tried; an account status exception stops the search at once. If no provider decides, the parent is asked; otherwise `ProviderNotFoundException` is thrown.

**Real-world context:** Database users and LDAP users in one application: two providers, one manager.

**5. How do you use the AuthenticationManager in a controller?**

**Short answer:** Publish it as a bean (or take it from `AuthenticationConfiguration`), inject it, call `authenticate`.

**Detailed explanation:** Build an unauthenticated `UsernamePasswordAuthenticationToken`, call the manager, handle `AuthenticationException` locally with one generic 401. Open the endpoint with `permitAll` and decide consciously about CSRF.

**Real-world context:** The first half of every JSON or token login endpoint (module 03).

**6. Why is a locked user with a wrong password reported as locked?**

**Short answer:** The account flags are checked before the password.

**Detailed explanation:** `AbstractUserDetailsAuthenticationProvider` runs the pre-authentication checks (locked, disabled, expired) right after loading the user. That is why the reason must not reach the caller.

**Real-world context:** A classic finding in penetration tests of login endpoints.

### Senior questions

**7. Does publishing an AuthenticationManager bean change what the filter chains use?**

**Short answer:** Not in Spring Security 7.2 when the application also has a `UserDetailsService` bean.

**Detailed explanation:** Each `HttpSecurity` builds a local `ProviderManager` whose parent is the global manager from `AuthenticationConfiguration`. The global manager is built from the single `UserDetailsService` bean and only falls back to an `AuthenticationManager` bean if nothing else could be built. Use `http.authenticationManager(bean)`.

**Real-world context:** The source of "my custom check works in the endpoint but not with Basic" bugs.

**8. What do you lose when you build a ProviderManager by hand?**

**Short answer:** Everything you do not set.

**Detailed explanation:** The event publisher (silent by default), the application's password encoder, the password upgrade service, the compromised password checker. Erasure stays on by default. Write every setter explicitly and test the invisible ones.

**Real-world context:** Audit logs that silently stopped after a "small refactoring" of the security configuration.

**9. How can two filter chains accept different users?**

**Short answer:** Give each chain its own manager with `http.authenticationManager(...)`.

**Detailed explanation:** The managers can differ in their providers or in the user store a provider reads. Keep at most one of them a bean; the others are plain objects created in the chain's bean method.

**Real-world context:** Employees on the admin console, customers on the shop, technical accounts on the API only.

### Architect questions

**10. Where should "who may log in through which door" be decided?**

**Short answer:** In the authentication layer of that door, not in the authorization rules.

**Detailed explanation:** If the partner may log in on the web chain but is then denied everything, the login itself already succeeded: a session exists, events say "success", and any rule forgotten later lets it through. Refusing the login at the door keeps the account from ever being authenticated there.

**Real-world context:** Separating machine identities from human identities is a recurring audit requirement.

**11. When does a JSON login endpoint make sense, and when not?**

**Short answer:** For clients that manage their own credentials or tokens; not as a replacement for browser login.

**Detailed explanation:** Apps and single-page clients need a machine-readable yes or no, later a token. Browsers are better served by form login, which also handles the session, its fixation protection and the redirects. Whatever the endpoint returns, it must be rate-limited and must not create state it does not manage.

**Real-world context:** The first design decision of every token-based API (modules 03 and 04).

**12. How would you design authentication for several user stores?**

**Short answer:** One `ProviderManager` with one provider per store, in a deliberate order.

**Detailed explanation:** The order decides which store answers when a name exists in both; an account status exception in the first store ends the search. Where doors need different stores, give each chain its own manager, possibly sharing a parent for common providers.

**Real-world context:** Customers in a database and employees in Active Directory (module 25).

## Part 6 · Practice

Change, break, fix and extend the project, then look back and ahead.

## 17. Hands-On Exercises

Each exercise starts from the finished project. Run `./mvnw test` before and after; undo the changes of an exercise before starting the next one.

#### Exercise 1 · Unplug the API chain (Break)

**Goal.** See Step 3's state again, and which test notices.

**Hints.** Remove `.authenticationManager(authenticationManager)` from the API chain. Start the application, call `/api/admin/authentication-manager` as bob and run the tests.

**Expected result.** Chain 1 shows `sameAsBean: false`, an `AnonymousAuthenticationProvider` and a parent with its own `DaoAuthenticationProvider`. Every login still works, so most tests pass; `theApiChainUsesTheBean` and `bobCanSeeTheManagers` fail. The startup log line `Global AuthenticationManager configured ...` now describes a manager that is used again.

#### Exercise 2 · A silent manager (Break)

**Goal.** Feel how invisible a missing event publisher is.

**Hints.** In `AuthenticationConfig.providerManager(...)`, comment out `setAuthenticationEventPublisher`. Log in with curl as alice and as frank, through the JSON endpoint and with Basic. Watch the log, then run the tests.

**Expected result.** Every status code is unchanged, and the log shows no `AUTHENTICATION` lines at all, for both chains. The six rows of `everyFailureGivesTheSame401`, the event tests and `neitherManagerHasAParentAndBothPublishEvents` fail. The inspector shows `"eventPublisher":"NullEventPublisher"`.

#### Exercise 3 · Keep the password (Modify)

**Goal.** See credential erasure by switching it off.

**Hints.** Set `manager.setEraseCredentialsAfterAuthentication(false)`. Add a temporary log line in `LoginController` that prints `result.getCredentials()`. Log in as alice.

**Expected result.** The response says `"credentialsErased": false`, and the log line prints `alice-password` in clear text. That one line is exactly the leak erasure prevents. `thePasswordIsErasedFromTheResult` fails. Put both lines back.

#### Exercise 4 · The lost upgrade (Fix)

**Goal.** Prove that the password upgrade of 01.04 depends on one line of `AuthenticationConfig`.

**Hints.** Add 01.04's legacy user to `UserConfig`: `User.withUsername("dave").password("{noop}dave-password").roles("USER").build()`. Remove `provider.setUserDetailsPasswordService(...)`. Log in as dave through `POST /api/auth/login`, then call `GET /api/admin/users/dave` as bob. Then put the line back, restart and repeat.

**Expected result.** Without the line, dave logs in but stays `"passwordFormat":"noop"` forever. With it, the first login turns it into `"bcrypt"`. (Remove dave afterwards: `StoredUsersTests` expects BCrypt for everybody.)

#### Exercise 5 · The parent lets the partner in (Explore)

**Goal.** Understand what a parent manager really means.

**Hints.** Build the web chain's manager with the bean as its parent: `new ProviderManager(List.of(peopleOnlyProvider), authenticationManager)`, and set its publisher. Log in as the partner on the login page.

**Expected result.** The partner is **accepted** and redirected to `/`. The people-only provider failed with `BadCredentialsException`, which `ProviderManager` only remembers; it then asks the parent, which knows the partner. `thePartnerCannotUseTheLoginPage` fails. A parent widens a manager; it never restricts it.

#### Exercise 6 · Confirm your password (Extend)

**Goal.** Use the manager for a second real-world case: checking the password of somebody who is already logged in.

**Hints.** Add `POST /api/user/confirm-password` with a body `{"password": "..."}`. Get the caller's name from a `java.security.Principal` method parameter (01.10 explains it properly). Call `authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(principal.getName(), body.password()))`. Return 204 on success; handle `AuthenticationException` with the same 401 body as the login. Remember CSRF.

**Expected result.** alice with her Basic header and `{"password":"alice-password"}`: 204. With `{"password":"wrong"}`: 401 with the generic body, and a `BadCredentialsException` line in the log. Without a Basic header: 401 with the challenge, from the chain, before your code runs.

#### Exercise 7 · Follow a login in the log (Explore)

**Goal.** See `ProviderManager` and `DaoAuthenticationProvider` at work.

**Hints.** Start with `--logging.level.org.springframework.security.authentication=TRACE`. Log in as frank through the JSON endpoint, then as the partner on the login page.

**Expected result.** For frank: `Authenticating request with DaoAuthenticationProvider (1/1)`, `Failed to authenticate since user account is locked`, and `Authentication failed for user 'frank' since their account status is User account is locked`. For the partner: `Failed to find user 'partner'` and `Authentication failed with provider DaoAuthenticationProvider since Bad credentials`.

### Solutions

#### Exercise 5

```text
static AuthenticationManager webAuthenticationManager(...) {
    DaoAuthenticationProvider peopleOnly = new DaoAuthenticationProvider(new PeopleOnlyUserDetailsService(users));
    peopleOnly.setPasswordEncoder(passwordEncoder);
    ProviderManager manager = new ProviderManager(List.of(peopleOnly), parentManager);   // the bean
    manager.setAuthenticationEventPublisher(publisher);
    return manager;
}
```

Use a parent when a chain should accept *more* than the shared manager, for example an extra provider for a special token, and keep everything the parent accepts.

#### Exercise 6

```java
public record PasswordConfirmation(String password) { }

@PostMapping("/api/user/confirm-password")
public ResponseEntity<Void> confirm(Principal principal, @RequestBody PasswordConfirmation body) {
    authenticationManager.authenticate(
            UsernamePasswordAuthenticationToken.unauthenticated(principal.getName(), body.password()));
    return ResponseEntity.noContent().build();
}
```

Add `"/api/user/confirm-password"` to `csrf.ignoringRequestMatchers(...)`, or send a CSRF token. The rule `/api/user/**` already requires `ROLE_USER`.

## 18. Summary

### Back to the bookshop

The mobile team has its answer: `POST /api/auth/login` says "yes, this is alice" or a plain "no", in JSON, without a dialog, and the app then uses HTTP Basic with credentials it knows are right. Basic and the login endpoint can never disagree, because they ask the same manager. The operations team has its answer too: the login page asks a manager that does not know technical accounts, so the partner's script stays on the API. And the log still tells the operator exactly why each failed login failed.

### What was learned

- Every login ends in `AuthenticationManager.authenticate(...)`: an unauthenticated token in, an authenticated token or an exception out.
- `ProviderManager` asks its providers in order, then its parent, then throws `ProviderNotFoundException`.
- Spring Security builds a global manager and a local one per chain; a published bean does not replace them until a chain is given it.
- A manager built by hand must be given the encoder, the upgrade service and the event publisher.
- Our own code can call the manager, and must turn every failure into one safe answer.

### Key takeaways

- One question, one manager, every door that asks it.
- Same answer outside, exact reason inside.
- The manager decides *whether*; the caller decides *how to answer*, and whether to remember.
- Check what a chain really uses; do not assume.

### Important classes

`AuthenticationManager`, `ProviderManager`, `AuthenticationProvider`, `DaoAuthenticationProvider`, `UsernamePasswordAuthenticationToken`, `AuthenticationException` and its subclasses, `AuthenticationEventPublisher`, `AuthenticationConfiguration`, `HttpSecurity`.

### Important annotations

`@PostMapping`, `@RequestBody`, `@ExceptionHandler`, `@SecurityRequirements`, and from earlier tutorials `@Bean`, `@Order`, `@EventListener`.

### Important design patterns

- **Chain of responsibility:** `ProviderManager` passes the token along its providers, then to its parent.
- **Strategy:** each `AuthenticationProvider` is one way to authenticate; the manager picks by token type.
- **Decorator:** `PeopleOnlyUserDetailsService` adds a rule around the real user store.
- **Observer:** authentication events, published by the manager, consumed by the `SecurityEventLogger`.

## 19. Further Reading

### Official Spring documentation

- Servlet authentication architecture (AuthenticationManager, ProviderManager, AuthenticationProvider): [docs.spring.io/spring-security/reference/servlet/authentication/architecture.html](https://docs.spring.io/spring-security/reference/servlet/authentication/architecture.html)
- Username/password authentication, publishing an AuthenticationManager bean: [docs.spring.io/spring-security/reference/servlet/authentication/passwords/index.html](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/index.html)
- DaoAuthenticationProvider: [docs.spring.io/spring-security/reference/servlet/authentication/passwords/dao-authentication-provider.html](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/dao-authentication-provider.html)
- Authentication events: [docs.spring.io/spring-security/reference/servlet/authentication/events.html](https://docs.spring.io/spring-security/reference/servlet/authentication/events.html)
- Spring MVC error responses (ProblemDetail): [docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html)

### OWASP references

- OWASP Authentication Cheat Sheet, "Authentication and Error Messages": [cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html)
- OWASP Credential Stuffing Prevention Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Credential_Stuffing_Prevention_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Credential_Stuffing_Prevention_Cheat_Sheet.html)
- OWASP ASVS, V2 Authentication / V6 Authentication (depending on the edition): [owasp.org/www-project-application-security-verification-standard/](https://owasp.org/www-project-application-security-verification-standard/)

### Standards

- RFC 9457 - Problem Details for HTTP APIs (the `application/problem+json` body)
- RFC 9110 - HTTP Semantics, sections 15.5.2 (401) and 15.5.4 (403)
- RFC 7617 - The 'Basic' HTTP Authentication Scheme

### In this series

01.03 InMemoryUserDetailsManager · 01.04 PasswordEncoder · 01.05 HTTP Basic · 01.06 SecurityFilterChain · 01.08 AuthenticationProvider · 01.09 SecurityContext · 01.12 AuthenticationEntryPoint · 01.14 Testing · Module 03 JWT (03.05 Authentication API) · Module 12 Account Protection · Module 15 CSRF · Module 29 Auditing

## 20. Next Tutorial

### 01.08 AuthenticationProvider

In this tutorial every manager had exactly one provider, Spring's `DaoAuthenticationProvider`, and we changed what it does only from the outside: by giving it a different user store. The real decisions, "is this password right?", "is this account allowed?", happen inside the provider.

Tutorial 01.08 writes an `AuthenticationProvider` of our own: its `supports(...)` and `authenticate(...)` methods, how it returns `null` to let the next provider try, and how a `ProviderManager` combines it with `DaoAuthenticationProvider`.

```mermaid
flowchart TB
    A["01.01 Default Security"] --> B["01.02 Authentication vs Authorization"] --> C["01.03 InMemoryUserDetailsManager"] --> D["01.04 PasswordEncoder"] --> E["01.05 HTTP Basic"] --> F["01.06 SecurityFilterChain"] --> G["01.07 AuthenticationManager"] --> H["01.08 AuthenticationProvider"]
    style G fill:#5fa035,color:#fff
    style H fill:#eef3ef,stroke:#5fa035,stroke-width:3px
```

*Figure 20.1 - The road ahead in module 01.*

> **A problem this project cannot handle yet**
>
> The partner's script should not need a user name and a password at all, but a single API key in a header of its own. Neither `DaoAuthenticationProvider` nor any other provider of the application understands such a key. 01.08 builds one that does.

## Appendix A: Annotation Reference

#### @PostMapping

- **Purpose:** Maps HTTP `POST` and a path to a controller method.
- **Lifecycle:** Read at startup by Spring MVC; used for every matching request.
- **Example:** `@PostMapping("/login")` on `LoginController.login`.
- **Common mistake:** Forgetting that a `POST` goes through the `CsrfFilter`: 403 before the method runs.
- **Related:** `@GetMapping`, `@RequestMapping`.

#### @RequestBody

- **Purpose:** Reads the request body (here JSON) into a parameter object.
- **Lifecycle:** Per request, by an `HttpMessageConverter` (Jackson), before the method is called.
- **Example:** `login(@RequestBody LoginRequest request)`.
- **Common mistake:** Expecting a missing body to reach the method as `null`: it is a 400 by default (row 9).
- **Related:** `@RequestParam` (form fields), `@PathVariable`.

#### @ExceptionHandler

- **Purpose:** Handles exceptions thrown by the methods of the same controller.
- **Lifecycle:** Called by Spring MVC when a handler method throws a matching exception, before the exception leaves the `DispatcherServlet`.
- **Example:** `@ExceptionHandler(AuthenticationException.class) ProblemDetail loginFailed(...)`.
- **Common mistake:** Putting it in a global `@RestControllerAdvice`, which changes the answer of every endpoint that lets an `AuthenticationException` through.
- **Related:** `@RestControllerAdvice`, `ProblemDetail`.

#### @SecurityRequirements

- **Purpose:** OpenAPI: overrides the security requirement of one operation; empty means "no security".
- **Lifecycle:** Read by springdoc when `/v3/api-docs` is generated.
- **Example:** On `LoginController.login`: no lock icon, no Basic header from Swagger UI.
- **Common mistake:** Thinking it changes security. It only changes the documentation; the chain's rules decide.
- **Related:** `@SecurityRequirement`, `@SecurityScheme`.

#### @Configuration, @Bean

- **Purpose:** Contribute beans: `AuthenticationConfig` publishes the `AuthenticationManager` bean.
- **Lifecycle:** At startup; parameters of a `@Bean` method are resolved from other beans.
- **Example:** `@Bean AuthenticationManager authenticationManager(UserDetailsService ..., PasswordEncoder ..., ...)`.
- **Common mistake:** Making a second manager a `@Bean` as well (Chapter 14, mistake 6).
- **Related:** `@Order`, `@Primary`.

#### @Order

- **Purpose:** Orders the two `SecurityFilterChain` beans (01.06).
- **Lifecycle:** Read when `FilterChainProxy` is built and when the chains are injected as a list.
- **Example:** `@Order(1)` on the API chain, `@Order(2)` on the web chain.
- **Common mistake:** Thinking it orders the providers of a `ProviderManager`: that order is the order of the list you pass.
- **Related:** `Ordered`.

#### @Component, @EventListener

- **Purpose:** `AuthenticationManagerInspector` and `SecurityEventLogger` are found by component scanning; the logger's methods receive the authentication events.
- **Lifecycle:** Beans at startup; listeners called synchronously when a manager publishes.
- **Example:** `@EventListener void onAuthenticationFailure(AbstractAuthenticationFailureEvent event)`.
- **Common mistake:** Expecting events from a manager that has no publisher.
- **Related:** `ApplicationEventPublisher`.

#### @SpringBootTest, @AutoConfigureMockMvc, @RecordApplicationEvents, @ParameterizedTest, @CsvSource

- **Purpose:** Start the application in tests, call it through the real filters, record its events, and run one test with many rows.
- **Lifecycle:** Per test class (context cached), per test method (events), per row (parameterized).
- **Example:** `everyFailureGivesTheSame401` in `LoginEndpointTests`.
- **Common mistake:** Asserting only the status code in a security test.
- **Related:** `@ExtendWith(OutputCaptureExtension.class)`; `spring-security-test` from 01.14.

## Appendix B: Class Reference

#### AuthenticationManager

- **Purpose:** Decides whether an authentication request is valid.
- **Methods:** `authenticate(Authentication)`.
- **Relationships:** Implemented by `ProviderManager`; called by the login filters and by `LoginController`.
- **Usage:** `authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(name, password))`

#### ProviderManager

- **Purpose:** The standard `AuthenticationManager`: delegates to a list of providers and an optional parent.
- **Methods:** `authenticate`, `getProviders`, `setAuthenticationEventPublisher`, `setEraseCredentialsAfterAuthentication`; constructors with providers and a parent.
- **Relationships:** Holds `AuthenticationProvider`s, an `AuthenticationEventPublisher`, a parent `AuthenticationManager`.
- **Usage:** `new ProviderManager(provider)`, `new ProviderManager(List.of(a, b), parent)`.

#### AuthenticationProvider

- **Purpose:** One way to authenticate one kind of token.
- **Methods:** `authenticate(Authentication)`, `supports(Class)`.
- **Relationships:** Asked by `ProviderManager`. Written by hand in 01.08.
- **Usage:** `DaoAuthenticationProvider`, `AnonymousAuthenticationProvider`.

#### DaoAuthenticationProvider

- **Purpose:** User name and password against a `UserDetailsService`.
- **Methods:** Constructor with a `UserDetailsService`; `setPasswordEncoder`, `setUserDetailsPasswordService`, `setCompromisedPasswordChecker`, `setHideUserNotFoundExceptions`.
- **Relationships:** Extends `AbstractUserDetailsAuthenticationProvider` (the order of checks); supports `UsernamePasswordAuthenticationToken`.
- **Usage:** See `AuthenticationConfig.providerManager(...)`.

#### UsernamePasswordAuthenticationToken

- **Purpose:** The `Authentication` for a user name and a password, before and after the check.
- **Methods:** `unauthenticated(principal, credentials)`, `authenticated(principal, credentials, authorities)`, `getName`, `getCredentials`, `eraseCredentials`.
- **Relationships:** Created by the login filters, by `LoginController` and by `DaoAuthenticationProvider`.
- **Usage:** Always through the two factory methods.

#### AuthenticationException and subclasses

- **Purpose:** Why a login failed.
- **Methods:** `getMessage`, `getAuthenticationRequest`.
- **Relationships:** `BadCredentialsException`, `UsernameNotFoundException`, `ProviderNotFoundException`; `AccountStatusException` with `DisabledException`, `LockedException`, `AccountExpiredException`, `CredentialsExpiredException`.
- **Usage:** Catch the parent class; log the subclass, never return it.

#### AuthenticationEventPublisher and DefaultAuthenticationEventPublisher

- **Purpose:** Turn the outcome of `authenticate` into application events.
- **Methods:** `publishAuthenticationSuccess`, `publishAuthenticationFailure`.
- **Relationships:** Registered as a bean by Spring Boot; set on each `ProviderManager`.
- **Usage:** `manager.setAuthenticationEventPublisher(authenticationEventPublisher)`.

#### AuthenticationConfiguration

- **Purpose:** Builds the global `AuthenticationManager`.
- **Methods:** `getAuthenticationManager()`.
- **Relationships:** Used by `HttpSecurity` as the parent of each chain's local manager.
- **Usage:** The alternative to building your own bean: inject `AuthenticationConfiguration` and call `getAuthenticationManager()`.

#### HttpSecurity.authenticationManager(...)

- **Purpose:** Gives one chain the manager its login filters use.
- **Methods:** `authenticationManager(AuthenticationManager)`.
- **Relationships:** Replaces the chain's local `ProviderManager`; the global manager is then not its parent.
- **Usage:** Both chains in `SecurityConfig`.

#### PeopleOnlyUserDetailsService (project)

- **Purpose:** The user store without technical accounts.
- **Methods:** `loadUserByUsername`.
- **Relationships:** Wraps the `InMemoryUserDetailsManager`; read by the web chain's `DaoAuthenticationProvider`.
- **Usage:** `new PeopleOnlyUserDetailsService(userDetailsService)`.

#### LoginController, AuthenticationManagerInspector (project)

- **Purpose:** The JSON login endpoint; the view into the managers.
- **Methods:** `login`, `loginFailed`; `bean`, `chains`, `describe`.
- **Relationships:** Both use the `AuthenticationManager` bean.
- **Usage:** `POST /api/auth/login`; `GET /api/admin/authentication-manager`.

#### ProblemDetail

- **Purpose:** Spring's RFC 9457 error body.
- **Methods:** `forStatusAndDetail`, `setTitle`.
- **Relationships:** Written as `application/problem+json` by Spring MVC.
- **Usage:** The 401 answer of the login endpoint.
