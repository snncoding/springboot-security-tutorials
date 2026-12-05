# 01.05 - HTTP Basic

**Spring Security From Beginner To Architect** · Module 01 Basic Authentication · Step 5 of 15

One header, every request. What HTTP Basic sends, how the server challenges a client with a realm, why scripts get no login dialog, and why an API that uses Basic needs no session but always needs HTTPS.

| Material | Where |
|---|---|
| Full guide (PDF, English) | [pdf/tutorial-01-05-guide.pdf](pdf/tutorial-01-05-guide.pdf) |
| Full guide (PDF, Turkish) | [pdf/tutorial-01-05-guide-tr.pdf](pdf/tutorial-01-05-guide-tr.pdf) |
| Postman | [postman/collection.json](postman/collection.json), [postman/environment.json](postman/environment.json) |
| Extra docs | [docs/](docs/) |

Quick start (users `alice` / `alice-password`, `bob` / `bob-password`, `carol` / `carol-password` (disabled), `erin` / `bücher:2026` (colon and umlaut in the password)):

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

### The partner who only has curl

The bookshop's passwords are hashed now, and the team moves on to the next request. A partner company wants to read the sales report every night, from a script. There is no browser, no person, no login page. The partner's developer writes back after the first try: "Your server sent me an HTML login form. What am I supposed to do with it?"

At the same time the front-end team builds a small JavaScript page that calls the API. Every time a call fails, the browser opens its own grey login dialog in the middle of their page. They want a plain 401 they can handle themselves.

And the operations team has a third question. Their load balancer shows that every API call creates a session on the server and sends back a `JSESSIONID` cookie. The partner's script ignores cookies, so it creates a new session every night, for nothing.

All three problems have the same cause: the application still behaves like a web site for people. The bookshop now needs an **API for programs**: one simple, standard way to send credentials, a clear answer when they are missing, and no state on the server.

### Why the problem exists

Since tutorial 01.01 the application has offered two login mechanisms side by side: **form login** for browsers and **HTTP Basic** for everything else. Spring Security decides per request which one answers a missing login. A request that looks like it comes from a browser gets a redirect to `/login`; others get a 401. That is a good default for a web site, and confusing for an API.

HTTP Basic itself is part of the HTTP standard (RFC 7617). The client sends the user name and the password in one request header, `Authorization: Basic ...`, with *every* request. When the header is missing or wrong, the server answers 401 with a `WWW-Authenticate` header: the **challenge**. That is all. There is no login page, no logout and nothing to remember between requests.

> **An everyday analogy**
>
> HTTP Basic is a guard who checks your ID card at every single door of a building, and never remembers your face. Annoying for people walking around all day, but perfect for a delivery robot that only ever goes through one door.

### What happens if we ignore it

- **Scripts get HTML.** A client that does not look like an API client may receive a login page or a redirect instead of a clear 401.
- **Browser dialogs break web pages.** A 401 with a challenge makes the browser open its own login window, which a JavaScript application cannot style or control.
- **Sessions pile up.** Every anonymous request that ends in a 401 creates a session, only to remember a request that nobody will ever repeat.
- **Passwords travel in clear.** Basic only *encodes* the password with Base64. Without HTTPS, anybody on the network reads it from every request.

### Real-world examples

- **Package registries and build servers.** Maven repositories, Docker registries and CI servers accept HTTP Basic with a user name and a token, because every build tool can send it.
- **Monitoring endpoints.** Prometheus scrapes metrics with Basic credentials; many admin endpoints of databases and message brokers do the same.
- **Internal APIs between services.** Simple service accounts often start with Basic over HTTPS before an organisation moves to tokens (module 03) or OAuth 2 client credentials.
- **Webhooks.** Payment and shipping providers call back into shops with Basic credentials the shop chose.

### Common use cases

- Machine-to-machine calls with a technical account.
- Command-line tools and scripts: `curl -u user:password`.
- Protecting a small internal API or an admin endpoint quickly.
- Development and tests, where a full token setup would be overkill.

### When NOT to use what we build here

> **HTTP Basic is not a login for people**
>
> Browsers cache Basic credentials until they are closed, there is no logout, no "remember me", no multi-factor step, and the login dialog cannot be styled. For web sites used by people, form login with a session is the better choice (module 02 and module 11). For public APIs used by many clients, tokens are better (module 03), because a token can expire and be revoked without changing a password.

HTTP Basic also sends the real password with every request. Every request therefore costs a full BCrypt check (about 80 to 90 ms in this project), and every log, proxy or debugging tool that records headers can record the password. HTTPS is not optional.

> **Teaser**
>
> The server in this tutorial sets no cookie and keeps no session. So how does it know who you are on your second request?

## 2. What We Are Building

### Learning objectives

After this tutorial you will be able to:

1. Build, read and decode an HTTP Basic `Authorization` header, and explain why Base64 is not encryption.
2. Explain the challenge: the 401 status, the `WWW-Authenticate` header, the realm and the charset parameter.
3. Configure an API that uses HTTP Basic only, with its own realm, through `httpBasic(...)`.
4. Explain why Spring Security sends no challenge to JavaScript callers, and how it decides.
5. Predict how the server reacts to unusual headers: a colon in the password, non-ASCII characters, invalid Base64, another scheme.
6. Make the API stateless with `SessionCreationPolicy.STATELESS`, and prove that no session and no cookie is created.
7. Name the classes behind HTTP Basic: `BasicAuthenticationFilter`, `BasicAuthenticationConverter`, `BasicAuthenticationEntryPoint`.

### Actors

| User | Password | Roles | Purpose |
| --- | --- | --- | --- |
| `alice` | `alice-password` | USER | the normal user |
| `bob` | `bob-password` | USER, ADMIN | the administrator, and the partner's nightly report script |
| `carol` | `carol-password` | USER, disabled | a switched-off account, as before |
| `erin` | `bücher:2026` | USER | **new:** a German customer whose password contains a colon and an umlaut |

| Other caller | Credentials | In the story |
| --- | --- | --- |
| Anonymous client | none | A script that forgot the header. |
| JavaScript page | none, header `X-Requested-With: XMLHttpRequest` | The front-end team's page. |
| Token client | `Authorization: Bearer ...` | A client that speaks another scheme. |

All passwords are stored as BCrypt hashes, exactly as in 01.04. dave and the hash tool are gone; this tutorial is about the wire, not the storage.

### Endpoints

| Method | Path | Who may call it | Returns |
| --- | --- | --- | --- |
| GET | `/api/public/whoami` | Everybody, even without a login | Who the application thinks you are |
| GET | `/api/hello` | Anybody who is logged in | A greeting |
| GET | `/api/user/profile` | Role `USER` | A profile message |
| GET | `/api/admin/report` | Role `ADMIN` | The sales report |
| GET | `/api/admin/users/{username}` | Role `ADMIN` | A user's roles, flags and password format |

The endpoints and the access rules are those of 01.04. What changes is how a client proves who it is, and what it gets back when it does not.

### Expected behaviour, in plain words

- Every protected endpoint answers a missing or wrong login with 401 and the challenge `Basic realm="Bookshop API", charset="UTF-8"`. Nobody is ever redirected to a login page.
- A JavaScript call marked with `X-Requested-With: XMLHttpRequest` gets the 401 without the challenge, so the browser opens no dialog.
- erin logs in with a password that contains a colon and an umlaut.
- No request, successful or not, creates a session or sets a cookie. Each request is checked on its own.
- A logged-in caller without the right role still gets 403, and a 403 has no challenge.

### Where this tutorial sits

|  | Tutorial | What it adds |
| --- | --- | --- |
| Previous | 01.04 PasswordEncoder | BCrypt hashes, DelegatingPasswordEncoder, password upgrade at login. |
| **This** | **01.05 HTTP Basic** | **The header, the challenge and realm, script callers, a stateless API.** |
| Next | 01.06 SecurityFilterChain | The filter chain itself: several chains, their order, and what `HttpSecurity` builds. |

### The reader's view

```mermaid
flowchart TB
    A["Client sends<br/>GET /api/hello<br/>Authorization: Basic Ym9i..."] --> H{"Basic header<br/>present?"}
    H -- "yes" --> D["Decode Base64,<br/>split at the first colon"] --> C{"User and password<br/>correct?"}
    H -- "no" --> R{"Role allowed?"}
    C -- "no" --> R401["401 + WWW-Authenticate<br/>Basic realm: Bookshop API"]
    C -- "yes" --> R
    R -- "anonymous, not allowed" --> R401
    R -- "logged in, not allowed" --> R403["403"]
    R -- "allowed" --> R200["200"]
```

*Figure 2.1 - Reader perspective. Each request is checked on its own; nothing is remembered.*

A request without the header is not rejected at once: it continues as an anonymous request, and only the access rule decides. That is why `/api/public/whoami` works without credentials, and why the 401 comes from the rule, not from HTTP Basic.

### High-level architecture

```mermaid
flowchart TB
    Client["Client<br/>curl, script, Postman, browser"] -->|"HTTPS in production"| FCP["FilterChainProxy"]
    FCP --> BAF["BasicAuthenticationFilter<br/>reads Authorization: Basic"]
    BAF -. "authenticate" .-> AM["AuthenticationManager<br/>DaoAuthenticationProvider"]
    AM -. "loadUserByUsername, matches" .-> IM["InMemoryUserDetailsManager<br/>BCrypt hashes"]
    BAF --> ETF["ExceptionTranslationFilter"]
    ETF --> AUTHZ["AuthorizationFilter<br/>rules of SecurityConfig"]
    AUTHZ --> API["AccessController<br/>AdminUserController"]
    ETF -. "not logged in" .-> EP["BasicAuthenticationEntryPoint<br/>401 + challenge"]
    SC["SecurityConfig<br/>httpBasic, realm, STATELESS"] -. "configures" .-> FCP
```

*Figure 2.2 - Architecture. HTTP Basic is now the only login mechanism; the entry point that writes the challenge is the new piece to watch.*

The user store and the password encoder are those of 01.04. Form login, its login page and its redirect are gone, so the filter chain is shorter, and every missing login ends at the same entry point.

## 3. See the Final Result First

This is what the finished application does. You will run the same commands in Chapter 5; for now, read the answers.

### What succeeds

```bash
# erin logs in: colon and umlaut in the password
curl -u 'erin:bücher:2026' http://localhost:8080/api/public/whoami
{"name":"erin","authenticated":true,
 "authorities":["FACTOR_PASSWORD","ROLE_USER"],"type":"UsernamePasswordAuthenticationToken"}

# bob, the partner's script, reads the report: no cookie in the answer
curl -i -u bob:bob-password http://localhost:8080/api/admin/report
HTTP/1.1 200
Content-Type: application/json
{"message":"Admin report: 42 new orders today."}

# the same, with the header written by hand
curl -H "Authorization: Basic Ym9iOmJvYi1wYXNzd29yZA==" http://localhost:8080/api/admin/report
```

### What is rejected

```bash
# No credentials: 401 and the challenge with our realm
curl -i http://localhost:8080/api/hello
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
{"timestamp":"...","status":401,"error":"Unauthorized","path":"/api/hello"}

# A JavaScript call: 401, but no challenge and no body
curl -i -H "X-Requested-With: XMLHttpRequest" http://localhost:8080/api/hello
HTTP/1.1 401
Content-Length: 0

# Logged in, wrong role: 403 and no challenge
curl -i -u alice:alice-password http://localhost:8080/api/admin/report
HTTP/1.1 403
```

### What the log says

```text
AUTHENTICATION success: user=erin authorities=[ROLE_USER, FactorGrantedAuthority [authority=FACTOR_PASSWORD, ...]]
AUTHENTICATION success: user=bob authorities=[ROLE_ADMIN, ROLE_USER, FactorGrantedAuthority [...]]
AUTHENTICATION success: user=alice authorities=[ROLE_USER, FactorGrantedAuthority [...]]
AUTHORIZATION denied: user=alice target=GET /api/admin/report
AUTHENTICATION failure: user=carol reason=DisabledException
AUTHORIZATION denied: user=anonymousUser target=GET /api/hello
```

Run the bob request twice and you see two `AUTHENTICATION success` lines. With HTTP Basic and no session, every request is a full login, including the BCrypt check.

### The whole picture

| Endpoint | Rule | Anonymous | alice | bob | carol | erin | Wrong password |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `GET /api/public/whoami` | `permitAll()` | 200 | 200 | 200 | 401 | 200 | 401 |
| `GET /api/hello` | `authenticated()` | 401 | 200 | 200 | 401 | 200 | 401 |
| `GET /api/user/profile` | `hasRole("USER")` | 401 | 200 | 200 | 401 | 200 | 401 |
| `GET /api/admin/report` | `hasRole("ADMIN")` | 401 | 403 | 200 | 401 | 403 | 401 |
| `GET /api/admin/users/{name}` | `hasRole("ADMIN")` | 401 | 403 | 200 | 401 | 403 | 401 |

The status codes are those of 01.04: the rules did not change. What changed is everything around the status code: every 401 now carries our realm, no answer carries a cookie, and no client is ever sent to a login page.

> **Checkpoint #1**
>
> **Question.** carol sends the right password and gets 401 on `/api/public/whoami`, a page that everybody may see. Why not 200 as an anonymous visitor?
>
> **Answer.** Because she sent credentials, and they failed. `BasicAuthenticationFilter` does not quietly fall back to "anonymous" when a login fails; it answers 401 with the challenge at once, before any access rule is evaluated. Only a request *without* a Basic header continues as anonymous.

## Part 2 · Build

Build the application in ten small steps, see progress after each one, and check every row of the behaviour matrix.

## 4. Project Setup

The project starts from the end state of 01.04 and adds no dependency. HTTP Basic is part of `spring-security-web`, which the security starter already brings.

### Technology stack

| Technology | Version | Role in this tutorial |
| --- | --- | --- |
| Java | 21 | Language. |
| Spring Boot | 4.2 | Application, auto-configuration, error page. |
| Spring Security | 7.2 (managed by Boot) | `BasicAuthenticationFilter`, `BasicAuthenticationEntryPoint`, `SessionCreationPolicy`. |
| springdoc-openapi | 3.2.1 | Swagger UI with an HTTP Basic security scheme. |
| Maven wrapper | 3.9 | Build. |

### Dependencies

| Dependency | What it adds | Why we need it |
| --- | --- | --- |
| `spring-boot-starter-webmvc` | Spring MVC, Tomcat, Jackson | The REST endpoints. |
| `spring-boot-starter-security` | Spring Security web, config and crypto | HTTP Basic, the rules and the BCrypt hashes. |
| `springdoc-openapi-starter-webmvc-ui` | Swagger UI | Trying the API with the *Authorize* button (Chapter 10). |
| `spring-boot-starter-webmvc-test` | JUnit 5, AssertJ, MockMvc | Integration and security tests (Chapter 13). |

### Configuration

```properties
spring.application.name=tutorial-01-05-http-basic
# USERS: defined in code, in config/UserConfig.java, with BCrypt hashes.
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.api-docs.path=/v3/api-docs
logging.level.com.snncoding.security.httpbasic.events=INFO
#logging.level.org.springframework.security=TRACE
```

The commented line is useful in this tutorial: with `TRACE`, Spring Security logs every filter a request passes, including the decision of `BasicAuthenticationFilter`.

### Folder structure

```text
tutorial-01-05-HttpBasic/
├── README.md                       this guide in Markdown (same chapters)
├── pom.xml                         same dependencies as 01.04
├── mvnw, mvnw.cmd, .mvn/           Maven wrapper
├── Dockerfile                      runtime image for the packaged jar
├── docker-compose.yml              runs the image on port 8080
├── postman/
│   ├── collection.json             10 requests: challenge, script call, edge cases
│   └── environment.json            baseUrl and the four users
├── docs/
│   ├── architecture.md             filters, entry point, stateless design
│   ├── request-flow.md             sequence diagrams of the challenge and a login
│   ├── annotations.md              annotations and HttpSecurity methods used
│   └── interview-questions.md      questions with answers
├── database/schema/README.md       no database in this step
├── pdf/
│   ├── tutorial-01-05-guide.pdf    this guide
│   └── tutorial-01-05-guide-tr.pdf this guide in Turkish
└── src/
    ├── main/java/com/snncoding/security/httpbasic/
    │   ├── HttpBasicApplication.java
    │   ├── config/
    │   │   ├── SecurityConfig.java          CHANGED: Basic only, realm, STATELESS
    │   │   ├── UserConfig.java              CHANGED: erin instead of dave
    │   │   ├── PasswordConfig.java          the PasswordEncoder bean of 01.04
    │   │   └── OpenApiConfig.java           lists the four users and the realm
    │   ├── events/                          SecurityEventsConfig, SecurityEventLogger
    │   └── web/
    │       ├── AccessController.java        four endpoints, unchanged
    │       ├── AdminUserController.java     roles, flags and password format
    │       └── dto/                         CallerResponse, MessageResponse,
    │                                        UserSummaryResponse
    └── test/java/com/snncoding/security/httpbasic/
        ├── BasicAuth.java                   builds the header by hand, + erin()
        ├── StoredUsersTests.java
        ├── SpringBootBacksOffTests.java
        └── web/
            ├── HttpBasicHeaderTests.java    NEW: challenge, realm, parsing, no session
            ├── AccessMatrixTests.java
            ├── SecurityEventsTests.java     + one login per request
            └── RealServerStatusCodeTests.java  + challenge and no cookie
```

## 5. Step-by-Step Implementation

We build the project in ten small steps. Steps 1 and 2 start the project and take the header apart, steps 3 to 6 turn the application into an API that answers with a clear challenge, steps 7 and 8 look at the details of the header and at sessions, and steps 9 and 10 add documentation and tests.

### Step 1 · Create the project

- **Goal:** A Spring Boot 4.2 project with web, security and Swagger: the end state of 01.04 under a new name.
- **Why it matters:** The users, the hashes and the rules stay the same, so every difference you see in this tutorial comes from HTTP Basic.
- **Files created:** `pom.xml`, Maven wrapper, `HttpBasicApplication.java`, and copies of the `config`, `events` and `web` packages of 01.04.
- **Files changed:** `UserConfig.java`: dave removed, erin added (Step 7).

#### Code

Generate the project at [start.spring.io](https://start.spring.io): Maven, Java 21, Spring Boot 4.2.0, group `com.snncoding.security`, artifact `tutorial-01-05-http-basic`, package `com.snncoding.security.httpbasic`, dependencies *Spring Web* and *Spring Security*, then add springdoc. Copy the classes of 01.04 into the new package, without the `tools` package; the hash tool is not needed here.

```xml
<artifactId>tutorial-01-05-http-basic</artifactId>
<description>Tutorial 01.05 - HTTP Basic: the header, the challenge, the realm and a stateless API</description>
```

#### Explanation

At this point the application still has both login mechanisms of the earlier tutorials: form login and HTTP Basic. That is the starting point we change in Step 3.

#### Expected result

The application starts and behaves like 01.04 for alice, bob and carol.

#### Verification

```bash
./mvnw spring-boot:run
curl -i -u bob:bob-password http://localhost:8080/api/admin/report   # 200
```

#### Common mistakes

- Keeping the old package name `passwordencoder` in some classes; component scanning then misses them.
- Forgetting to remove the `encode-password` profile from your run configuration; the application then exits after printing a hash.

### Step 2 · Read the header

- **Goal:** See exactly what `curl -u` puts on the wire.
- **Why it matters:** Everything HTTP Basic does follows from this one header. Once you have decoded it by hand, you know why it needs HTTPS.
- **Files created:** none
- **Files changed:** none

#### Code

```bash
curl -v -u bob:bob-password http://localhost:8080/api/public/whoami 2>&1 | grep Authorization
> Authorization: Basic Ym9iOmJvYi1wYXNzd29yZA==

echo Ym9iOmJvYi1wYXNzd29yZA== | base64 -d
bob:bob-password

printf 'bob:bob-password' | base64
Ym9iOmJvYi1wYXNzd29yZA==
```

#### Explanation

The header has two parts, separated by a space:

| Part | Example | Meaning |
| --- | --- | --- |
| Scheme | `Basic` | Which authentication scheme follows. Other schemes are `Bearer` (module 03) and `Digest`. |
| Credentials | `Ym9iOmJvYi1wYXNzd29yZA==` | Base64 of `user-name:password`, the bytes taken as UTF-8. |

Base64 is an **encoding**: it turns any bytes into letters, digits, `+`, `/` and `=`, so they can travel in a header. It has no key and no secret. Anyone can reverse it, as you just did.

#### Expected result

The decoded text is the user name and the password, joined by a colon.

#### Verification

Send the header you built yourself: `curl -H "Authorization: Basic Ym9iOmJvYi1wYXNzd29yZA==" http://localhost:8080/api/public/whoami` answers with `"name":"bob"`, exactly like `-u`.

#### Common mistakes

- Calling Base64 "encryption" or "hashing". It hides nothing.
- Encoding with `echo` instead of `printf` or `echo -n`: `echo` adds a line break, which becomes part of the password.

> **Checkpoint #2**
>
> **Question.** 01.04 stored the passwords as BCrypt hashes. Does that protect bob's password in this header?
>
> **Answer.** No. BCrypt protects the stored copy on the server. The header carries the real password, because the server needs it to compute the hash and compare. Only the transport can protect it: HTTPS encrypts the whole request, headers included.

### Step 3 · Remove form login

- **Goal:** Make HTTP Basic the only way to log in.
- **Why it matters:** With two mechanisms, Spring Security chooses per request how to answer a missing login: a redirect to a login page or a 401. An API should always answer the same way.
- **Files created:** none
- **Files changed:** `config/SecurityConfig.java`

#### Code

```java
@Bean
SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/error").permitAll()
            .requestMatchers("/api/public/**").permitAll()
            .requestMatchers("/api/admin/**").hasRole("ADMIN")
            .requestMatchers("/api/user/**").hasRole("USER")
            .anyRequest().authenticated())
        .httpBasic(Customizer.withDefaults());      // formLogin(...) is gone
    return http.build();
}
```

#### Explanation

1. The line `.formLogin(Customizer.withDefaults())` of the earlier tutorials is removed. With it go the login page, the logout page and `UsernamePasswordAuthenticationFilter`.
2. `.httpBasic(...)` adds `BasicAuthenticationFilter` and registers `BasicAuthenticationEntryPoint`: the component that answers "you are not logged in" with 401 and the challenge.
3. With one mechanism there is one entry point, so the answer no longer depends on the `Accept` header of the request.

#### Expected result

A request that looks like it comes from a browser now gets the same 401 as curl, instead of a redirect.

#### Verification

```bash
# before this step: 302 Location: http://localhost:8080/login
# after this step:
curl -i -H "Accept: text/html" http://localhost:8080/api/hello
HTTP/1.1 401
WWW-Authenticate: Basic realm="Realm", charset="UTF-8"
```

#### Common mistakes

- Removing `formLogin` but keeping a custom `loginPage("/login")` somewhere else; the link then points to a page that no longer exists.
- Removing `httpBasic` too. Without any login mechanism, every protected endpoint answers 403, because nobody can ever become authenticated.

### Step 4 · Name the realm

- **Goal:** Give the protected area a name of its own.
- **Why it matters:** The realm tells the client *what* asks for a password. Browsers show it in their login dialog; password managers and tools use it to pick the right credentials.
- **Files created:** none
- **Files changed:** `config/SecurityConfig.java`

#### Code

```java
public static final String REALM = "Bookshop API";
...
    .httpBasic(basic -> basic.realmName(REALM))
```

#### Explanation

Without `realmName`, Spring Security uses the realm `Realm`. The configurer passes the name to the `BasicAuthenticationEntryPoint`, which writes it into every challenge. The `charset="UTF-8"` parameter is added by Spring Security on its own: it tells the client that the server decodes the credentials as UTF-8 (RFC 7617).

#### Expected result

```text
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
```

#### Verification

`curl -i http://localhost:8080/api/hello` shows the new realm. Open `http://localhost:8080/api/hello` in a private browser window: the dialog names "Bookshop API" (Chrome and Firefox show it as part of the message).

#### Common mistakes

- Putting secrets or internal names into the realm, for example a host name. The realm is sent to everybody who asks.
- Using a quote character in the realm. It would end the quoted value in the header early.

### Step 5 · Watch the challenge

- **Goal:** See when the server sends the challenge and when it does not.
- **Why it matters:** 401 means "who are you?", 403 means "I know who you are, and no". Only the first one asks the client to try credentials.
- **Files created:** none
- **Files changed:** none

#### Code

```bash
# 1. No header on a protected endpoint
curl -i http://localhost:8080/api/hello
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"

# 2. Wrong password: the same answer
curl -i -u bob:wrong http://localhost:8080/api/hello
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"

# 3. Right password, wrong role: no challenge
curl -i -u alice:alice-password http://localhost:8080/api/admin/report
HTTP/1.1 403

# 4. No header on a public endpoint: no challenge at all
curl -i http://localhost:8080/api/public/whoami
HTTP/1.1 200
```

#### Explanation

The challenge comes from two places, and both end in the same entry point:

- **Case 1:** no header, so the request continues as `anonymousUser`. The rule `authenticated()` denies it, and `ExceptionTranslationFilter` sees that the caller is anonymous: it calls the entry point.
- **Case 2:** the header is there but the login fails. `BasicAuthenticationFilter` calls the entry point itself and stops the request; the rules are never evaluated.
- **Case 3:** the caller is logged in. A denial is an *authorization* failure; `ExceptionTranslationFilter` sends 403 through the access-denied handler, and repeating the login would not help.

#### Expected result

Cases 1 and 2 look exactly alike; the client cannot tell a missing login from a wrong one.

#### Verification

The log shows `AUTHORIZATION denied: user=anonymousUser` for case 1, `AUTHENTICATION failure: user=bob reason=BadCredentialsException` for case 2 and `AUTHORIZATION denied: user=alice` for case 3.

#### Common mistakes

- Answering an authorization failure with 401. The client would ask the user for another password, which cannot help.
- Reading the body of a 401 to find out why it failed. The body is the generic error page on purpose.

> **Checkpoint #3**
>
> **Question.** Why is a missing header (case 1) answered later than a wrong password (case 2)?
>
> **Answer.** A missing header is not an error: the request may go to a public endpoint, so it continues as anonymous and only an access rule can reject it. A wrong password is an error the moment it is checked, and Spring Security does not let a failed login continue as an anonymous request. Otherwise a typo on a public endpoint would silently work as anonymous, and the client would never notice its credentials are wrong.

### Step 6 · Scripts without a login dialog

- **Goal:** Give the front-end team a 401 without the browser's login dialog.
- **Why it matters:** A browser that receives a challenge opens its own dialog, which a JavaScript page cannot control.
- **Files created:** none
- **Files changed:** none: Spring Security already does it

#### Code

```bash
curl -i -H "X-Requested-With: XMLHttpRequest" http://localhost:8080/api/hello
HTTP/1.1 401
Content-Length: 0
```

In the browser, the front-end team sends the same header:

```text
const response = await fetch("/api/hello", {
    headers: { "X-Requested-With": "XMLHttpRequest" }
});
if (response.status === 401) {
    showOwnLoginForm();      // no browser dialog appeared
}
```

#### Explanation

When `httpBasic()` registers its entry point, it registers it for most requests, but not for requests with `X-Requested-With: XMLHttpRequest`. Those get a plain 401 from an `HttpStatusEntryPoint`: the status and nothing else. Without the `WWW-Authenticate` header, the browser has nothing to show a dialog for, and the script handles the 401. Chapter 9 shows the decision in `DelegatingAuthenticationEntryPoint`.

#### Expected result

401, no `WWW-Authenticate`, empty body.

#### Verification

`HttpBasicHeaderTests.javaScriptCallersGet401WithoutAChallenge`; Postman request 2.

#### Common mistakes

- Expecting `fetch` to add `X-Requested-With` by itself. It does not; jQuery's `$.ajax` did, which is where the convention comes from.
- Sending credentials with `credentials: "include"` to a different origin without a CORS setup (module 16).

### Step 7 · Edge cases of the header

- **Goal:** Know exactly how the server reads unusual headers.
- **Why it matters:** Clients in other languages, passwords with special characters and broken headers all happen in real life. Each case has a defined answer.
- **Files created:** none
- **Files changed:** `config/UserConfig.java`: erin with the password `bücher:2026`

#### Code

```java
// bücher:2026
static final String ERIN_HASH = "{bcrypt}$2a$10$7HYsdvHVh039bw1ZUzjwnu2T6A3swECtY3xypAXJuIzNBYD4Pf5Ra";
...
UserDetails erin = User.withUsername("erin").password(ERIN_HASH).roles("USER").build();
```

```bash
# a colon and an umlaut in the password: 200
curl -u 'erin:bücher:2026' http://localhost:8080/api/public/whoami
# the same bytes in ISO-8859-1 instead of UTF-8: 401
curl -i -H "Authorization: Basic ZXJpbjpi/GNoZXI6MjAyNg==" http://localhost:8080/api/public/whoami
# the scheme in lower case: 200
curl -H "Authorization: basic Ym9iOmJvYi1wYXNzd29yZA==" http://localhost:8080/api/public/whoami
# not Base64: 401
curl -i -H "Authorization: Basic !!!" http://localhost:8080/api/public/whoami
# another scheme: ignored, the caller stays anonymous: 200 as anonymousUser
curl -H "Authorization: Bearer abc.def.ghi" http://localhost:8080/api/public/whoami
```

#### Explanation

| Header | Result | Why |
| --- | --- | --- |
| `erin:bücher:2026` | 200 | The decoded text is split at the *first* colon. A user name cannot contain a colon; a password can. |
| ü encoded as ISO-8859-1 | 401 | The server decodes the bytes as UTF-8, the charset it announces in the challenge. One byte `0xFC` is not a valid UTF-8 ü, so the password differs. |
| `basic` in lower case | 200 | The scheme name is case-insensitive in HTTP. |
| `Basic !!!` | 401 | Invalid Base64. The filter rejects it before any login attempt: no authentication event, no BCrypt work. |
| `Basic` without a colon inside | 401 | "Invalid basic authentication token", also before any login attempt. |
| `Bearer ...` | 200 on a public page, 401 elsewhere | `BasicAuthenticationFilter` only reacts to `Basic`; it does not look at other schemes. |

#### Expected result

erin logs in; every malformed header ends in the same 401 with the challenge.

#### Verification

`HttpBasicHeaderTests`: `theCredentialsAreSplitAtTheFirstColon`, `theCredentialsAreDecodedAsUtf8`, `theSchemeNameIsCaseInsensitive`, `invalidBase64Is401`, `credentialsWithoutAColonAre401`, `otherSchemesAreIgnoredByHttpBasic`. `SecurityEventsTests.aMalformedHeaderFailsBeforeAnyLoginAttempt` checks that `Basic !!!` publishes no event.

#### Common mistakes

- Allowing a colon in user names. Such a user can never log in with HTTP Basic.
- Old clients that encode the credentials as ISO-8859-1. Users with umlauts or accents then fail while everybody else works. Ask the client to send UTF-8, as the challenge says.

> **Checkpoint #4**
>
> **Question.** A client sends `Authorization: Bearer xyz` to `/api/hello` and receives a 401 with `WWW-Authenticate: Basic ...`. Is that a bug?
>
> **Answer.** No. The application understands only Basic, so a Bearer token is ignored and the request is anonymous. The rule `authenticated()` denies it, and the entry point tells the client which scheme the server *does* accept: Basic. Module 03 adds a filter for Bearer tokens.

### Step 8 · Make the API stateless

- **Goal:** No session and no cookie, for any request.
- **Why it matters:** A Basic client sends its credentials with every request, so the server never needs to remember a login. Sessions would only cost memory and create cookies nobody uses.
- **Files created:** none
- **Files changed:** `config/SecurityConfig.java`

#### Code

```text
    .httpBasic(basic -> basic.realmName(REALM))
    .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
```

#### Explanation

Before this step, a successful Basic login already created no session. A *rejected* anonymous request did:

```bash
# before this step
curl -i http://localhost:8080/api/hello
HTTP/1.1 401
Set-Cookie: JSESSIONID=4F0C...; Path=/; HttpOnly
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
```

The cookie comes from the **request cache**. Before it calls the entry point, `ExceptionTranslationFilter` saves the request in the session, so that a login page could send the user back to it later. An API client never comes back that way. `STATELESS` tells Spring Security never to create a session: the request cache is replaced by one that saves nothing, and the security context is kept only for the duration of the request.

#### Expected result

No `Set-Cookie` header in any answer.

#### Verification

```bash
curl -si http://localhost:8080/api/hello | grep -i set-cookie                      # nothing
curl -si -u bob:bob-password http://localhost:8080/api/hello | grep -i set-cookie  # nothing
```

Tests: `aSuccessfulLoginCreatesNoSession`, `aRejectedRequestCreatesNoSessionEither`, `withoutTheHeaderTheNextRequestIsAnonymousAgain` and `RealServerStatusCodeTests.anonymousCallerGetsTheChallengeAndNoCookie`.

#### Common mistakes

- Expecting `STATELESS` to stop *your own code* from creating sessions. It only controls Spring Security; `request.getSession()` in a controller still creates one.
- Making an application with form login stateless. The login page would work and the next request would forget the user at once.

> **Checkpoint #5**
>
> **Question.** The teaser asked how the server knows who you are on your second request. What is the answer?
>
> **Answer.** It does not know. The second request carries the `Authorization` header again, and the server checks it again from scratch, including BCrypt. A request without the header is anonymous, even one second after a successful login. That is what "stateless" means, and it is why every request is logged as its own authentication.

### Step 9 · Document the API with Swagger

- **Goal:** Swagger UI that can call every endpoint with Basic credentials.
- **Why it matters:** Testers and partners try the API in the browser, without writing headers by hand.
- **Files created:** none
- **Files changed:** `config/OpenApiConfig.java`: title and user list

#### Code

```java
@OpenAPIDefinition(
    info = @Info(title = "Tutorial 01.05 - HTTP Basic", version = "1.0",
        description = "HTTP Basic only. Users: alice / alice-password (USER), bob / bob-password (USER, ADMIN), "
            + "carol / carol-password (disabled), erin / bücher:2026 (USER; colon and umlaut in the password). "
            + "The browser shows its own login dialog for the realm \"Bookshop API\"."),
    security = @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH))
@SecurityScheme(name = OpenApiConfig.BASIC_AUTH, type = SecuritySchemeType.HTTP, scheme = "basic")
```

#### Explanation

The security scheme of type `HTTP` with scheme `basic` is the OpenAPI description of exactly the header from Step 2. Swagger UI builds the header from the user name and password entered under *Authorize*.

#### Expected result

Swagger UI itself is protected by `anyRequest().authenticated()`. Opening it in the browser triggers the browser's Basic dialog first; after that, Swagger UI loads.

#### Verification

```bash
curl -i -H "Accept: text/html" http://localhost:8080/swagger-ui.html
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
```

#### Common mistakes

- Expecting a login page for Swagger UI. There is none any more; the browser's dialog takes its place.
- Logging in with different users in the browser dialog and in *Authorize*. Swagger UI then sends its own header, which wins.

### Step 10 · Prove it with tests

- **Goal:** Every statement of this chapter as an automated test.
- **Why it matters:** Headers are easy to break without noticing: a new filter, a second entry point or a session policy changes them silently.
- **Files created:** `web/HttpBasicHeaderTests.java`
- **Files changed:** `BasicAuth.java`, `SecurityEventsTests.java`, `RealServerStatusCodeTests.java`, `StoredUsersTests.java`

#### Code

```java
@Test
void anonymousCallerGetsTheChallengeWithOurRealm() throws Exception {
    mockMvc.perform(get("/api/hello"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE,
                    "Basic realm=\"Bookshop API\", charset=\"UTF-8\""));
}

@Test
void aSuccessfulLoginCreatesNoSession() throws Exception {
    MvcResult result = mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, bob()))
            .andExpect(status().isOk())
            .andReturn();

    assertThat(result.getRequest().getSession(false)).isNull();
}
```

#### Explanation

`BasicAuth` builds the header by hand, with a second method that takes a `Charset`: that is how the ISO-8859-1 test sends other bytes for the same password. `getSession(false)` returns the session only if one was created, so `null` proves that nothing was stored.

#### Expected result

```bash
./mvnw test
Tests run: 45, Failures: 0, Errors: 0, Skipped: 0
```

#### Verification

Remove the `sessionManagement` line and run the tests again: `aRejectedRequestCreatesNoSessionEither` and `anonymousCallerGetsTheChallengeAndNoCookie` fail. Put it back.

#### Common mistakes

- Using `httpBasic()` from `spring-security-test` and never seeing the real header. It is convenient (01.14), but here the header itself is the subject.
- Checking for the session with `getSession()`. Without `false`, the test creates the session it wants to prove absent.

## 6. Verify the Behaviour

01.05 is an *authentication* topic: the matrix has a row for each kind of header a client can send, the challenge and its absence, and the session behaviour. Each row is an automated test (Chapter 13).

### Behaviour matrix

| # | Scenario | Request | Expected | Evidence |
| --- | --- | --- | --- | --- |
| 1 | No header, public page | `GET /api/public/whoami` | 200 | `anonymousUser`, no challenge |
| 2 | No header, protected page | `GET /api/hello` | 401 | Challenge with `realm="Bookshop API"` |
| 3 | No header, browser request | `Accept: text/html` | 401 | Challenge, no redirect to `/login` |
| 4 | Script call | `X-Requested-With: XMLHttpRequest` | 401 | No challenge, empty body |
| 5 | bob, right password | `-u bob:bob-password` `/api/admin/report` | 200 | No `Set-Cookie` |
| 6 | bob, wrong password | `-u bob:wrong` | 401 | Same challenge as row 2 |
| 7 | Disabled carol | `-u carol:carol-password` | 401 | Log: `DisabledException`, also on the public page |
| 8 | alice, wrong role | `-u alice:alice-password` `/api/admin/report` | 403 | No challenge |
| 9 | erin, colon and umlaut | `-u 'erin:bücher:2026'` | 200 | `"name":"erin"` |
| 10 | erin, ISO-8859-1 bytes | `Basic ZXJpbjpi/GNoZXI6MjAyNg==` | 401 | Log: `BadCredentialsException` |
| 11 | Scheme in lower case | `basic Ym9i...` | 200 | `"name":"bob"` |
| 12 | Invalid Base64 | `Basic !!!` | 401 | No authentication event |
| 13 | No colon in the credentials | `Basic` + Base64 of `bobbob-password` | 401 | No authentication event |
| 14 | Other scheme | `Bearer abc.def.ghi` | 200 / 401 | Anonymous: public page 200, `/api/hello` 401 |
| 15 | Two requests, header only on the first | `/api/hello` twice | 200, then 401 | Nothing remembered |
| 16 | Two requests with the header | `-u bob:bob-password` twice | 200, 200 | Two `AUTHENTICATION success` events |

### Why did this happen?

#### Rows 1 to 4: when the challenge is sent

Without a header, the request is anonymous. A public page answers it; a protected page makes `ExceptionTranslationFilter` call the entry point. Because form login is gone, the browser request of row 3 gets the same challenge as curl. Only the script call of row 4 is answered by the plain 401 entry point.

#### Rows 5 to 8: a login per request

The header is checked like any password login of 01.04. A wrong password and a disabled account both end in the entry point, straight from `BasicAuthenticationFilter`. A successful login with the wrong role ends in 403, which never carries a challenge.

#### Rows 9 to 14: reading the header

`BasicAuthenticationConverter` checks the scheme case-insensitively, decodes Base64, decodes the bytes as UTF-8 and splits at the first colon. Rows 12 and 13 fail inside the converter, before the `AuthenticationManager` is called, so there is no event. Row 14 never reaches the converter: the scheme is not Basic.

#### Rows 15 and 16: stateless

The security context lives only as long as one request. With `STATELESS` nothing is saved, so each request must prove itself again, and each proof is a full authentication.

Chapter 9 shows the internal path behind rows 2, 4 and 12.

### Request flow

```mermaid
flowchart TB
    R["Request"] --> H{"Authorization<br/>starts with Basic?"}
    H -- "no" --> AN["continue as anonymousUser"]
    H -- "yes" --> CV{"valid Base64<br/>with a colon?"}
    CV -- "no" --> EP{"entry point:<br/>X-Requested-With:<br/>XMLHttpRequest?"}
    CV -- "yes" --> AM{"AuthenticationManager<br/>user, flags, BCrypt"}
    AM -- "fails" --> EP
    AM -- "succeeds" --> OK["authenticated<br/>for this request only"]
    AN --> RULE{"access rule"}
    OK --> RULE
    RULE -- "allowed" --> R200["200"]
    RULE -- "denied, logged in" --> R403["403"]
    RULE -- "denied, anonymous" --> EP
    EP -- "no" --> CH["401 + challenge"]
    EP -- "yes" --> P401["401, no challenge"]
```

*Figure 6.1 - Request flow. Two roads lead to the entry point: a failed login and an anonymous denial. The entry point then decides between the challenge and a plain 401.*

Rows 6, 7, 10, 12 and 13 reach the entry point straight from the top half, rows 2, 3 and 4 from the access rule. Row 4 ends in the plain 401, row 8 in the 403, and rows 1, 5, 9, 11 and 16 in the 200.

> **Checkpoint #6**
>
> **Question.** A script call with `X-Requested-With: XMLHttpRequest` sends a *wrong* password. Does it get the challenge?
>
> **Answer.** No. A failed login is answered by `BasicAuthenticationFilter`, but the filter uses the same entry point as `ExceptionTranslationFilter`: the delegating one that `httpBasic()` builds. It sees the header and sends the plain 401. Both roads in Figure 6.1 meet in one decision, so a script never triggers the browser dialog, whatever went wrong.

## Part 3 · Understand

What happened in Part 2, and why: the concepts behind HTTP Basic, the code line by line, and the classes inside Spring Security that do the work.

## 7. Core Concepts

Every concept below points back to a row of the behaviour matrix in Chapter 6.

**Reused from 01.02 to 01.04:** authentication and authorization, 401 versus 403, `UserDetailsService`, the account flags, `DaoAuthenticationProvider`, `PasswordEncoder` and BCrypt. See 01.04, Chapter 7.

**Met here, taught later:** the filter chain and `HttpSecurity` in depth (01.06), `AuthenticationManager` (01.07), custom entry points (01.12) and access-denied handlers (01.13), sessions (module 11), tokens (module 03), CORS (module 16), TLS and security headers (module 23).

#### The Authorization header

- **You see:** `Authorization: Basic Ym9iOmJvYi1wYXNzd29yZA==` in `curl -v` (Step 2).
- **Spring stores:** Nothing. The header is read again on every request.
- **Why it matters:** It is the only thing that tells the server who the caller is. Whoever can read it can log in as that user.
- **Mistakes:** Logging request headers in a proxy, an API gateway or a debugging filter. The log then contains every password.

#### Base64

- **You see:** `Ym9iOmJvYi1wYXNzd29yZA==` becomes `bob:bob-password` with `base64 -d`.
- **Spring stores:** Nothing; `BasicAuthenticationConverter` decodes it for each request.
- **Why it matters:** Base64 makes bytes safe for a header. It has no key, so it protects nothing (rows 12 and 13 show what happens when it is broken).
- **Mistakes:** Treating a Base64 value in a config file or a header as "encrypted".

|  | Encoding (Base64) | Encryption (TLS) | Hashing (BCrypt) |
| --- | --- | --- | --- |
| Reversible | by anyone | only with the key | no |
| Purpose | transport bytes as text | keep data secret on the way | check a secret without storing it |
| In this tutorial | the credentials in the header | HTTPS in front of the application (Chapter 15) | the stored passwords (01.04) |

#### The challenge: 401 and WWW-Authenticate

- **You see:** `WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"` on rows 2, 3, 6, 7 and 10 to 13.
- **Spring stores:** Nothing. `BasicAuthenticationEntryPoint` writes the header and calls `response.sendError(401)`.
- **Why it matters:** The HTTP standard says a 401 must carry a challenge. It tells the client which scheme to use and makes browsers ask the user for credentials.
- **Mistakes:** Sending 401 for "logged in, but not allowed". That is 403 (row 8).

#### Realm

- **You see:** `realm="Bookshop API"`, set with `realmName(REALM)` (Step 4). The default is `Realm`.
- **Spring stores:** A string in `BasicAuthenticationEntryPoint`.
- **Why it matters:** It names the protected area. Browsers cache credentials per server and realm and show it in their dialog.
- **Mistakes:** Assuming the realm separates users or permissions. It is only a label; the rules decide access.

#### The charset parameter

- **You see:** `charset="UTF-8"` at the end of the challenge; erin's login works in UTF-8 and fails in ISO-8859-1 (rows 9 and 10).
- **Spring stores:** The charset of `BasicAuthenticationConverter`, UTF-8 by default.
- **Why it matters:** The original Basic standard did not say which character set to use. RFC 7617 added the parameter so that client and server agree.
- **Mistakes:** Testing only with ASCII passwords and finding out in production that users with accents cannot log in.

#### Authentication entry point

- **You see:** Every 401 of this tutorial, with or without the challenge.
- **Spring stores:** One `AuthenticationEntryPoint`, built by `httpBasic()`: a `DelegatingAuthenticationEntryPoint` around `BasicAuthenticationEntryPoint` and `HttpStatusEntryPoint`.
- **Why it matters:** It is the single place that decides how the application says "please log in". With form login it was a redirect; now it is a challenge.
- **Mistakes:** Writing 401 responses by hand in controllers. They would bypass the entry point and look different from all other 401s.

#### X-Requested-With

- **You see:** Row 4: 401 without challenge and with an empty body.
- **Spring stores:** A `RequestHeaderRequestMatcher("X-Requested-With", "XMLHttpRequest")` inside the delegating entry point.
- **Why it matters:** It is the convention for "a script is calling". Without a challenge, the browser shows no dialog, and the script decides what to do.
- **Mistakes:** Relying on it for security. Anybody can send or omit the header; it only changes the answer's form.

#### Stateless

- **You see:** No `Set-Cookie` anywhere; two successful requests give two authentication events (rows 15 and 16).
- **Spring stores:** The security context only in the current request; no `HttpSession`.
- **Why it matters:** Stateless services scale out without sticky sessions or a shared session store. Each request can go to any instance.
- **Mistakes:** Forgetting the cost: every request pays for the password check again.

#### Request cache

- **You see:** Without `STATELESS`, an anonymous 401 sets `JSESSIONID` (Step 8).
- **Spring stores:** With sessions: the rejected request in the session, as `SPRING_SECURITY_SAVED_REQUEST`. With `STATELESS`: nothing, through a `NullRequestCache`.
- **Why it matters:** It exists for login pages: after logging in, the user lands on the page they first asked for. An API has no use for it.
- **Mistakes:** Blaming HTTP Basic for the session. Basic logins themselves never create one; the request cache does.

> **Basic and the browser**
>
> A browser that has received a challenge remembers the credentials the user typed and sends them with every later request to the same server and realm, until it is closed. That is why there is no logout for Basic: the server cannot tell the browser to forget. Tricks such as sending a 401 on purpose are unreliable. This is the main reason Basic is a poor login for people.

> **Checkpoint #7**
>
> **Question.** The partner's script runs every night and sends 2 000 requests in a row with the same Basic header. What does each of them cost the server, and how could that be reduced?
>
> **Answer.** Each request is a full login: a user lookup and a BCrypt comparison of about 80 to 90 ms of CPU time, plus the request itself. 2 000 requests cost about three minutes of CPU for password checks alone. Options: let the partner use a token that is cheap to verify (module 03), give the technical account a long random secret checked with a fast algorithm (an API key, module 28), or, for people, a session. Lowering the BCrypt cost would weaken every stored password, so it is the wrong lever.

## 8. Source Code Deep Dive

### Component diagram

```mermaid
flowchart TB
    SC["SecurityConfig<br/>httpBasic, realmName, STATELESS"]:::ours --> HBC["HttpBasicConfigurer"]:::sec
    SC --> SMC["SessionManagementConfigurer"]:::sec
    HBC --> BAF["BasicAuthenticationFilter"]:::sec
    HBC --> DEP["DelegatingAuthenticationEntryPoint"]:::sec
    DEP --> BEP["BasicAuthenticationEntryPoint<br/>realm Bookshop API"]:::sec
    DEP --> HSE["HttpStatusEntryPoint 401<br/>for X-Requested-With"]:::sec
    BAF --> CONV["BasicAuthenticationConverter<br/>Base64, UTF-8, first colon"]:::sec
    BAF --> PM["ProviderManager<br/>DaoAuthenticationProvider"]:::sec
    PM --> UC["UserConfig<br/>InMemoryUserDetailsManager"]:::ours
    PM --> PC["PasswordConfig<br/>DelegatingPasswordEncoder"]:::ours
    BAF -. "on failure" .-> DEP
    ETF["ExceptionTranslationFilter"]:::sec -. "anonymous denied" .-> DEP
    SMC -. "NullRequestCache, request-only context" .-> ETF
    classDef sec fill:#eef3ef,stroke:#5fa035
    classDef ours fill:#fbeee3,stroke:#d9822b
```

*Figure 8.1 - Components. Green: Spring Security. Orange: our code. Three lines of configuration produce everything in green.*

Our code still never writes a header. `SecurityConfig` describes what it wants, and the configurers build the filter, the converter and the entry points from that description.

### SecurityConfig.java

- **Purpose:** Defines the one `SecurityFilterChain`: the rules, HTTP Basic as the only login, the realm and the session policy.
- **Responsibilities:** Authorization rules (unchanged since 01.02); `.httpBasic(basic -> basic.realmName(REALM))`; `.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))`.
- **Lifecycle:** `securityFilterChain(HttpSecurity)` runs once at startup; the built chain serves every request.
- **Relationships:** Uses the `UserDetailsService` and `PasswordEncoder` beans through Spring Security's auto-detection.
- **Fields:** `public static final String REALM = "Bookshop API"`: public so that tests and documentation can use the same value.

```text
.httpBasic(basic -> basic.realmName(REALM))
.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
```

Both calls take a *customizer*: a lambda that receives the configurer and changes it. `Customizer.withDefaults()` is the lambda that changes nothing. This style replaced the old `.and()` chains, which were removed in Spring Security 7.

### UserConfig.java

- **Purpose:** The users, with BCrypt hashes.
- **Responsibilities:** alice, bob and carol as in 01.04, and erin, whose password `bücher:2026` tests the colon and UTF-8 rules.
- **Lifecycle:** Built once at startup.
- **Relationships:** Read by `DaoAuthenticationProvider` and by `AdminUserController`.
- **Fields:** `ALICE_HASH`, `BOB_HASH`, `CAROL_HASH`, `ERIN_HASH`: package-private so that `StoredUsersTests` can compare them.

dave and the upgrade of 01.04 are gone. The store is still an `InMemoryUserDetailsManager`, which means a user name is matched case-insensitively: `BOB` logs in as `bob`.

### OpenApiConfig.java

- **Purpose:** Describes the API and its security scheme for Swagger UI.
- **Responsibilities:** `@SecurityScheme(type = HTTP, scheme = "basic")` and a global `@SecurityRequirement`; the description lists the four users and the realm.
- **Lifecycle:** Read by springdoc when `/v3/api-docs` is first requested.
- **Relationships:** None with Spring Security: it documents, it does not protect.

### AccessController.java, AdminUserController.java, events

Unchanged from 01.04. `SecurityEventLogger` writes one line per authentication result and per authorization denial. In this tutorial it is the easiest way to see that every request authenticates again, and that a malformed header never reaches the login (no line at all).

### application.properties

```properties
spring.application.name=tutorial-01-05-http-basic
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.api-docs.path=/v3/api-docs
logging.level.com.snncoding.security.httpbasic.events=INFO
#logging.level.org.springframework.security=TRACE
```

No security setting lives here. The realm and the session policy are code, next to the rules they belong to.

### Important design decisions

- **One login mechanism.** An API answers every missing login the same way; two mechanisms make the answer depend on the client's headers.
- **A named realm.** Clients and people see which system asks for credentials.
- **Stateless.** Basic clients send credentials anyway; a session would only add memory, cookies and, for browsers, CSRF exposure.
- **Defaults kept where they are right.** The UTF-8 charset and the plain 401 for scripts come from Spring Security unchanged.
- **Headers built by hand in tests.** The subject of the tutorial is the header, so the tests show it byte for byte.

## 9. Spring Security Internals

### From the header to the security context

In 01.04 we followed the password into `DaoAuthenticationProvider`. This chapter stays in front of it: how the header becomes an `Authentication`, and how a missing or failed login becomes a 401.

### Filter chain diagram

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
| 12 | **`ExceptionTranslationFilter`** |
| 13 | `AuthorizationFilter` |

*Read left to right, top to bottom. Green: the two filters that call the entry point, BasicAuthenticationFilter (7) after a failed login and ExceptionTranslationFilter (12) after an anonymous denial. Bold: the filters used in this tutorial.*

*Figure 9.1 - 13 filters instead of the 16 of 01.04. Form login, its login page and its logout page are gone.*

Turn on `logging.level.org.springframework.security=TRACE` and send one request: the log lists exactly these filters, with a line such as `Invoking BasicAuthenticationFilter (7/13)`.

> **Where are CsrfFilter and LogoutFilter from?**
>
> They are added by `HttpSecurity` by default, whatever login you choose. `CsrfFilter` only checks state-changing requests (POST, PUT, DELETE), and all endpoints here are GET. A stateless API with Basic is not open to CSRF in the usual way, because the browser has no session cookie to abuse, but browsers do resend cached Basic credentials. Module 15 and tutorial 03.10 cover CSRF for APIs.

### Inside BasicAuthenticationFilter

```java
// simplified from the Spring Security source
protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) {
    try {
        Authentication authRequest = authenticationConverter.convert(request);   // null if no "Basic"
        if (authRequest == null) {
            chain.doFilter(request, response);                                    // stays anonymous
            return;
        }
        if (authenticationIsRequired(authRequest.getName())) {
            Authentication result = authenticationManager.authenticate(authRequest);  // BCrypt, flags
            SecurityContext context = securityContextHolderStrategy.createEmptyContext();
            context.setAuthentication(result);
            securityContextHolderStrategy.setContext(context);
            securityContextRepository.saveContext(context, request, response);
        }
    } catch (AuthenticationException ex) {
        securityContextHolderStrategy.clearContext();
        authenticationEntryPoint.commence(request, response, ex);                 // 401, chain stops
        return;
    }
    chain.doFilter(request, response);
}
```

Three facts from this code explain most of the matrix. A request without a Basic header passes untouched (rows 1, 2, 14). A converter error, such as invalid Base64, is an `AuthenticationException` too, thrown *before* `authenticate`, so no authentication event is published (rows 12, 13). And a failure calls the entry point and stops: the rules are never asked (rows 6, 7, 10).

### Inside BasicAuthenticationConverter

```java
// simplified
public UsernamePasswordAuthenticationToken convert(HttpServletRequest request) {
    String header = request.getHeader("Authorization");
    if (header == null) return null;
    header = header.trim();
    if (!StringUtils.startsWithIgnoreCase(header, "Basic")) return null;          // row 11, row 14
    if (header.equalsIgnoreCase("Basic")) throw new BadCredentialsException("Empty basic authentication token");
    byte[] decoded = decode(header.substring(6).getBytes(StandardCharsets.UTF_8));  // row 12
    String token = new String(decoded, credentialsCharset);                        // UTF-8: rows 9, 10
    int delim = token.indexOf(":");
    if (delim == -1) throw new BadCredentialsException("Invalid basic authentication token");  // row 13
    return UsernamePasswordAuthenticationToken.unauthenticated(
            token.substring(0, delim), token.substring(delim + 1));                // first colon: row 9
}
```

### How the entry point is chosen

```mermaid
flowchart TB
    HB["httpBasic(...)"] --> B["BasicAuthenticationEntryPoint<br/>realm from realmName"]
    HB --> D["DelegatingAuthenticationEntryPoint"]
    D -- "X-Requested-With: XMLHttpRequest" --> S["HttpStatusEntryPoint<br/>401, nothing else"]
    D -- "any other request" --> B
    D -. "given to" .-> F["BasicAuthenticationFilter<br/>failed login"]
    D -. "registered as default with" .-> E["ExceptionHandlingConfigurer<br/>used by ExceptionTranslationFilter"]
```

*Figure 9.2 - One delegating entry point, two users of it. That is why a script never sees the challenge, whether it sent no credentials or wrong ones.*

In 01.04, form login had registered its own entry point (a redirect to `/login`) for requests that accept HTML, and Spring Security picked one of the two by the request's `Accept` header. Now `httpBasic()` registers the only one, so it serves every request.

### Sequence: an anonymous request and the challenge

```mermaid
sequenceDiagram
    participant C as Client
    participant BAF as BasicAuthFilter
    participant AN as AnonymousFilter
    participant ETF as ExceptionTranslation
    participant AZ as AuthorizationFilter
    participant EP as EntryPoint
    C->>BAF: GET /api/hello (no header)
    BAF->>AN: no Basic header, continue
    AN->>ETF: anonymousUser
    ETF->>AZ: check the rule
    AZ-->>ETF: AuthorizationDeniedException
    ETF->>ETF: anonymous, so authentication needed
    ETF->>EP: commence
    EP-->>C: 401 + WWW-Authenticate
```

*Figure 9.3 - Row 2. With STATELESS, the request cache that ExceptionTranslationFilter calls before commence saves nothing, so no session is created.*

### Sequence: bob's request

```mermaid
sequenceDiagram
    participant C as Client
    participant BAF as BasicAuthFilter
    participant CV as Converter
    participant PM as ProviderManager
    participant AZ as AuthorizationFilter
    participant API as AccessController
    C->>BAF: GET /api/admin/report, Basic Ym9i...
    BAF->>CV: convert(request)
    CV-->>BAF: token(bob, bob-password)
    BAF->>PM: authenticate(token)
    PM-->>BAF: bob, ROLE_ADMIN, ROLE_USER
    BAF->>BAF: context for this request only
    BAF->>AZ: continue
    AZ->>API: hasRole ADMIN: granted
    API-->>C: 200, no Set-Cookie
```

*Figure 9.4 - Row 5. At the end of the request, SecurityContextHolderFilter clears the context; nothing survives into the next request.*

### Internal classes, in execution order

| Class | What it does in this tutorial |
| --- | --- |
| `HttpBasicConfigurer` | At startup: creates the entry points, registers the delegating one as the default, and adds `BasicAuthenticationFilter`. |
| `SessionManagementConfigurer` | At startup: with `STATELESS`, installs a `NullRequestCache` and a security context repository that never touches the session. |
| `SecurityContextHolderFilter` | Starts each request with an empty context and clears it at the end. |
| `BasicAuthenticationFilter` | Calls the converter and the `AuthenticationManager`; on failure, the entry point. |
| `BasicAuthenticationConverter` | Checks the scheme, decodes Base64 and UTF-8, splits at the first colon. |
| `ProviderManager`, `DaoAuthenticationProvider` | The login of 01.04: user, flags, BCrypt. |
| `AnonymousAuthenticationFilter` | Gives a request without credentials the `anonymousUser`. |
| `ExceptionTranslationFilter` | Turns an authorization denial into 401 (anonymous) or 403 (logged in). |
| `DelegatingAuthenticationEntryPoint` | Chooses between the challenge and the plain 401. |
| `BasicAuthenticationEntryPoint` | Writes `WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"` and sends 401. |
| `AuthorizationFilter` | Evaluates the rules of `SecurityConfig`. |

### Why the 401 has a JSON body for curl and none for scripts

`BasicAuthenticationEntryPoint` calls `response.sendError(401)`. The servlet container then forwards to Spring Boot's `/error` endpoint, which writes the JSON body for curl and the Whitelabel page for a browser that accepts HTML. That is why `/error` must be `permitAll()`. `HttpStatusEntryPoint` only sets the status, so there is no forward and no body.

> **Do not hide the error page**
>
> Remove `.requestMatchers("/error").permitAll()` and the forward to `/error` is itself checked against the rules. The client still gets a status code, but the error body is lost and the answer is harder to understand. Keep the rule.

## Part 4 · Run and Test

Run the application in Swagger UI, in Docker and in the test suite, and check every row of the behaviour matrix by hand.

## 10. Swagger/OpenAPI Guide

### How to start Swagger

1. Start the application: `./mvnw spring-boot:run`.
2. Open <http://localhost:8080/swagger-ui.html> in a private browser window.
3. There is no login page any more. The browser receives the challenge and opens its own dialog for the realm "Bookshop API". Enter `bob` / `bob-password`.

> *Screenshot placeholder: the browser's own login dialog for the realm Bookshop API*

### How to authenticate

The browser now sends bob's header with every request to the server, including the requests Swagger UI makes. To call the API as somebody else, click **Authorize**, enter the user in the *basicAuth* dialog and confirm. Swagger UI then sets its own `Authorization` header, which replaces the one the browser would send.

> *Screenshot placeholder: the Swagger UI header with the four users and the realm in the description*

### How to test endpoints

1. Authorize as `erin` / `bücher:2026`. Execute `GET /api/public/whoami`: `"name": "erin"`. The colon and the umlaut are no problem, because Swagger UI encodes the credentials as UTF-8.
2. Look at the *curl* box under the response: it shows the header Swagger UI sent, `-H 'Authorization: Basic ZXJpbjpiw7xjaGVyOjIwMjY='`. Decode it with `base64 -d`.
3. Authorize as `alice` and execute `GET /api/admin/report`: 403, no new login dialog.
4. Authorize as `carol` and execute `GET /api/hello`: 401. Depending on the browser, its own dialog may appear again, because the answer carries the challenge.

> *Screenshot placeholder: GET /api/public/whoami as erin, with the curl box showing the Basic header*

> **Logging out of the browser dialog**
>
> Clicking **Logout** in Swagger UI removes only Swagger's own header. The browser still remembers bob from its dialog and keeps sending him. To really start over, close the private window.

### Endpoint reference

| Endpoint | Security | Request | Response | Errors |
| --- | --- | --- | --- | --- |
| `GET /api/public/whoami` | `permitAll()` | Optional Basic header | `CallerResponse`: name, authenticated, authorities, type | 401 if the header is present and wrong |
| `GET /api/hello` | `authenticated()` | Basic header | `MessageResponse` | 401 with challenge; 401 without challenge for scripts |
| `GET /api/user/profile` | `hasRole("USER")` | Basic header | `MessageResponse` | 401, 403 |
| `GET /api/admin/report` | `hasRole("ADMIN")` | Basic header | `MessageResponse` | 401, 403 |
| `GET /api/admin/users/{username}` | `hasRole("ADMIN")` | Basic header | `UserSummaryResponse` | 401, 403, 404 |

## 11. Database and H2 Guide

### Database design

This tutorial has **no database**, and HTTP Basic does not need one: it only transports the credentials. The users are still the four entries of `InMemoryUserDetailsManager`.

The same holds for later tutorials. When users move into a database (02.07), `BasicAuthenticationFilter` does not change at all; only the `UserDetailsService` behind the `AuthenticationManager` does.

```mermaid
erDiagram
    USERS ||--o{ AUTHORITIES : has
    USERS {
        varchar username PK "erin"
        varchar password "{bcrypt}$2a$10$7HYs..."
        boolean enabled "true"
    }
    AUTHORITIES {
        varchar username FK
        varchar authority "ROLE_USER"
    }
```

*Figure 11.1 - Preview (02.07): the same users in tables. HTTP Basic reads the header; the database answers the lookup.*

> **Security considerations for the future tables**
>
> A user name with a colon can never log in with HTTP Basic (Step 7). Reject colons when users register (02.09). Store user names in a form that does not depend on the client's character set, and test logins with non-ASCII characters.

### H2 file database

The series uses an H2 file database (`jdbc:h2:file:./database/securitydb`) from the first tutorial that stores data. Tutorial 01.05 stores nothing on disk.

### Configuration (preview)

```properties
spring.datasource.url=jdbc:h2:file:./database/securitydb
spring.datasource.username=sa
spring.datasource.password=
spring.h2.console.enabled=true
spring.h2.console.path=/h2-console
```

### H2 Console

From 02.07 on, the console is a web page served by the application. With HTTP Basic and no form login, the browser shows the Basic dialog before the console's own login page. Protect it with an admin rule:

```java
.requestMatchers("/h2-console/**").hasRole("ADMIN")
```

> *Screenshot placeholder: H2 console with the USERS table (from tutorial 02.07 on)*

### Useful queries (from 02.07 on)

```text
-- User names that HTTP Basic can never log in
SELECT username FROM users WHERE username LIKE '%:%';
```

### Inspecting data

In this tutorial, inspect the store through `GET /api/admin/users/{username}` as bob.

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
    image: tutorial-01-05-http-basic
    container_name: tutorial-01-05-http-basic
    ports:
      - "8080:8080"
    # No environment variables for the users: they are defined in code (UserConfig), as BCrypt hashes.
    # HTTP Basic sends passwords readable in every request: in production, put TLS in front (Chapter 15).
```

### Environment variables

None. `SPRING_SECURITY_USER_NAME` and `SPRING_SECURITY_USER_PASSWORD` would be ignored, because the application declares its own `UserDetailsService` (`SpringBootBacksOffTests`).

### Running locally

```bash
./mvnw package               # Windows: mvnw.cmd package
docker compose up --build
curl -i http://localhost:8080/api/hello                          # 401 + challenge
curl -u 'erin:bücher:2026' http://localhost:8080/api/public/whoami  # erin
docker compose down
```

### Health checks and Basic

Container platforms check whether an application is alive by calling an HTTP endpoint. Such a probe usually sends no credentials. Point it at a public endpoint, here `/api/public/whoami`, or at the Spring Boot Actuator health endpoint, made public on purpose. A probe against a protected endpoint gets 401 and the platform restarts a healthy container.

### Verify the container

```bash
curl -si http://localhost:8080/api/hello | grep -iE "www-authenticate|set-cookie"
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
```

One line: the challenge, and no cookie.

## 13. Testing Guide

45 tests in six classes. Run them with `./mvnw test`.

### Security tests: HttpBasicHeaderTests

The new class, 13 tests about the protocol itself.

| Test | What it proves |
| --- | --- |
| `anonymousCallerGetsTheChallengeWithOurRealm` | 401 with `Basic realm="Bookshop API", charset="UTF-8"`. |
| `wrongCredentialsGetTheSameChallenge` | A wrong password looks exactly like a missing one. |
| `javaScriptCallersGet401WithoutAChallenge` | No `WWW-Authenticate` for `X-Requested-With: XMLHttpRequest`. |
| `theHeaderIsOnlyBase64` | Decoding the header gives `bob:bob-password`. |
| `theSchemeNameIsCaseInsensitive` | `basic` works like `Basic`. |
| `theCredentialsAreSplitAtTheFirstColon` | erin logs in with `bücher:2026`. |
| `theCredentialsAreDecodedAsUtf8` | The same password in ISO-8859-1 is rejected. |
| `invalidBase64Is401`, `credentialsWithoutAColonAre401` | Broken headers get the challenge. |
| `otherSchemesAreIgnoredByHttpBasic` | A Bearer token leaves the caller anonymous. |
| `aSuccessfulLoginCreatesNoSession`, `aRejectedRequestCreatesNoSessionEither` | `getSession(false)` is `null` in both cases. |
| `withoutTheHeaderTheNextRequestIsAnonymousAgain` | Nothing is remembered between requests. |

### Security tests: SecurityEventsTests and RealServerStatusCodeTests

`SecurityEventsTests` records the events Spring Security publishes. Two tests are new: `everyRequestIsAFullLogin` sends bob's header twice and counts two `AuthenticationSuccessEvent`s, and `aMalformedHeaderFailsBeforeAnyLoginAttempt` sends `Basic !!!` and finds no authentication event at all.

```java
@Test
void aMalformedHeaderFailsBeforeAnyLoginAttempt() throws Exception {
    mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, "Basic !!!"))
            .andExpect(status().isUnauthorized());

    assertThat(events.stream(AuthenticationFailureBadCredentialsEvent.class)).isEmpty();
    assertThat(events.stream(AuthenticationSuccessEvent.class)).isEmpty();
}
```

`RealServerStatusCodeTests` starts the application on a random port and calls it with Java's `HttpClient`, so the real Tomcat and the real error page are involved. The new test `anonymousCallerGetsTheChallengeAndNoCookie` checks the challenge and the absence of `Set-Cookie` on a real HTTP answer.

### Integration tests: AccessMatrixTests, StoredUsersTests, SpringBootBacksOffTests

The access matrix of 01.04 with 16 tests; the stored users, now with erin, with 4; and 2 tests that Spring Boot's default user is not created. They prove that HTTP Basic changed nothing in the rules.

### Behaviour matrix coverage

| Row | Test |
| --- | --- |
| 1 | `anonymousCallerIsAnonymousUser` |
| 2 | `anonymousCallerGetsTheChallengeWithOurRealm`, `anonymousCallerGetsTheChallengeAndNoCookie` |
| 3 | Manual: `curl -i -H "Accept: text/html" .../api/hello` (Exercise 3 turns it into a test) |
| 4 | `javaScriptCallersGet401WithoutAChallenge` |
| 5 | `bobOnAdminEndpointGets200`, `aSuccessfulLoginCreatesNoSession` |
| 6 | `wrongCredentialsGetTheSameChallenge`, `bobWithWrongPasswordGets401` |
| 7 | `disabledCarolGets401EvenWithTheCorrectPassword`, `disabledCarolGets401EvenOnThePublicEndpoint` |
| 8 | `aliceOnAdminEndpointGets403` |
| 9 | `theCredentialsAreSplitAtTheFirstColon` |
| 10 | `theCredentialsAreDecodedAsUtf8` |
| 11 | `theSchemeNameIsCaseInsensitive` |
| 12 | `invalidBase64Is401`, `aMalformedHeaderFailsBeforeAnyLoginAttempt` |
| 13 | `credentialsWithoutAColonAre401` |
| 14 | `otherSchemesAreIgnoredByHttpBasic` |
| 15 | `withoutTheHeaderTheNextRequestIsAnonymousAgain` |
| 16 | `everyRequestIsAFullLogin` |

### Manual tests with curl and Swagger

The curl commands of Chapter 3 and Step 7 cover the most important rows. Add `-v` to any of them to see the request header as well as the answer.

### Manual tests with Postman

Import `postman/collection.json` and `postman/environment.json` and select *Tutorial 01.05 - Local*. The environment holds the four users. Every request has tests for the status and the headers, so the Collection Runner shows at once if a challenge or a cookie appears where it should not.

| # | Request | Expected |
| --- | --- | --- |
| 1 | `GET /api/hello` without credentials | 401, challenge with our realm, no cookie |
| 2 | `GET /api/hello` with `X-Requested-With` | 401, no challenge |
| 3 | `GET /api/hello` as alice | 200, no cookie |
| 4 | `GET /api/public/whoami` as erin | 200, `erin` |
| 5 | `GET /api/public/whoami` with `Basic !!!` | 401 |
| 6 | `GET /api/public/whoami` with a Bearer token | 200, `anonymousUser` |
| 7 | `GET /api/hello` as carol | 401 |
| 8 | `GET /api/admin/report` as alice | 403, no challenge |
| 9 | `GET /api/admin/report` as bob | 200 |
| 10 | `GET /api/admin/users/erin` as bob | 200, `bcrypt` |

> **Postman and cookies**
>
> Postman keeps cookies per domain, like a browser. In 01.04 its cookie jar filled with `JSESSIONID` values. Open the **Cookies** dialog after a run of this collection: it stays empty.

## Part 5 · Produce

From a working tutorial to a production service: the mistakes teams make with HTTP Basic, what to watch in production, and how to explain it in an interview.

## 14. Common Mistakes

### 1 · HTTP Basic over plain HTTP

> **❌ Wrong approach**
>
> ```bash
curl -u bob:bob-password http://api.bookshop.example/api/admin/report
```

**Why it happens.** It works locally, so it is deployed the same way. **Risk.** Every request carries the real password, readable by anyone on the network path: public Wi-Fi, a proxy, a mirrored port. One captured request is enough.

> **✅ Correct approach**
>
> Terminate TLS in front of the application and redirect or refuse plain HTTP. Send `Strict-Transport-Security` so browsers never try HTTP again (module 23).

**Verification.** `curl -v http://...` must not reach the API; `curl -v https://...` shows the TLS handshake before any header.

### 2 · Two login mechanisms on an API

> **❌ Wrong approach**
>
> ```java
http.formLogin(Customizer.withDefaults())
    .httpBasic(Customizer.withDefaults());   // "just in case"
```

**Why it happens.** It is the default of many examples. **Risk.** The answer to a missing login depends on the client's `Accept` header: some clients get a 302 to an HTML page, others a 401. Scripts break in confusing ways.

> **✅ Correct approach**
>
> ```java
http.httpBasic(basic -> basic.realmName("Bookshop API"));
```

**Verification.** Row 3: `Accept: text/html` also gets the 401 with the challenge.

### 3 · Sessions on a Basic API

> **❌ Wrong approach**
>
> Leaving the default session policy on an API used only by scripts.

**Why it happens.** Nobody notices: the API works. **Risk.** Every rejected anonymous request creates a session through the request cache; a scanner sending thousands of requests fills the server's memory with sessions nobody uses.

> **✅ Correct approach**
>
> ```text
.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
```

**Verification.** `aRejectedRequestCreatesNoSessionEither`; no `Set-Cookie` in any answer.

### 4 · Logging the Authorization header

> **❌ Wrong approach**
>
> ```text
log.debug("Request {} headers {}", request.getRequestURI(), Collections.list(request.getHeaderNames())
        .stream().map(h -> h + "=" + request.getHeader(h)).toList());
```

**Why it happens.** Debugging a client problem. **Risk.** The log now contains `Authorization=Basic Ym9i...`: every user's password, readable by anyone with log access and kept for months.

> **✅ Correct approach**
>
> Mask the header (`Authorization=Basic ***`) in every request logger, access log and API gateway, and check the defaults of your tracing tools.

**Verification.** Search the logs for `Basic ` followed by Base64 after a test run: nothing.

### 5 · Using Basic as a login for people

> **❌ Wrong approach**
>
> A web shop where customers log in through the browser's Basic dialog.

**Why it happens.** It needs no login page. **Risk.** No logout (the browser keeps the credentials until it is closed), no lockout feedback, no multi-factor step, no "forgot password" link, and a dialog that phishing pages can imitate.

> **✅ Correct approach**
>
> Form login with a session for people (module 02, module 11); Basic only for scripts and technical accounts.

**Verification.** The security configuration of a web front-end contains `formLogin` or `oauth2Login`, not `httpBasic` alone.

### 6 · Writing the header with the wrong character set

> **❌ Wrong approach**
>
> ```text
String header = "Basic " + Base64.getEncoder().encodeToString((user + ":" + password).getBytes());
```

**Why it happens.** `getBytes()` without a charset looks harmless. **Risk.** It uses the platform's default charset. On a system with a non-UTF-8 default, users with ü, é or ç cannot log in, and only they.

> **✅ Correct approach**
>
> ```text
(user + ":" + password).getBytes(StandardCharsets.UTF_8)
```

**Verification.** `theCredentialsAreDecodedAsUtf8`; erin's login works from every client.

### 7 · A 401 for "not allowed"

> **❌ Wrong approach**
>
> ```text
if (!user.isAdmin()) {
    response.sendError(401);    // "unauthorized"
}
```

**Why it happens.** The name of the status, *Unauthorized*, suggests it. **Risk.** Clients ask for new credentials, browsers show the login dialog again, and scripts retry with the same password in a loop.

> **✅ Correct approach**
>
> Let the access rules deny the request; `ExceptionTranslationFilter` sends 403 for a logged-in caller and the challenge only for an anonymous one.

**Verification.** Row 8: 403 without `WWW-Authenticate`.

## 15. Production Considerations

### Scalability

A stateless API is easy to scale out: any instance can answer any request, without sticky sessions or a shared session store. The price is CPU. With Basic, every request is a BCrypt check of about 80 to 90 ms; one core handles roughly ten to fifteen requests per second for password checks alone. For heavy machine traffic, use tokens (module 03) or API keys (module 28) instead of a password per request.

### Performance

Do not lower the BCrypt cost to make Basic faster; that weakens every stored hash. Do not cache "successful logins" by header either: the cache becomes a table of passwords. If the cost per request is too high, Basic is the wrong mechanism for that client.

### Monitoring

Count 401 answers per client address and per user name. A steady stream of 401s for one user means a broken script with an old password; a burst across many users means guessing (12.07 rate limiting, 12.06 lockout).

### Logging

Log the user name, the outcome and the reason, as `SecurityEventLogger` does. Never log the `Authorization` header, not even at DEBUG level, and check what your access log, reverse proxy and tracing library record by default.

### Observability

Spring Security's observations show how much of each request is spent in authentication (module 29). With Basic this is usually the largest part of a fast endpoint's latency, which is useful evidence when moving to tokens.

### Security risks

- **Credentials on every request.** More requests mean more chances to leak them: logs, proxies, browser extensions, crash reports.
- **No expiry.** A captured header works until the password changes. Tokens expire on their own.
- **Brute force.** Every request is a login attempt. Combine Basic with rate limiting (12.07) and lockout (12.06).
- **Browser credential cache.** If browsers use the API, the cached credentials are sent automatically, which makes cross-site requests possible (module 15).

### Best practices

- HTTPS only, with HSTS.
- One login mechanism per API, with a named realm.
- `SessionCreationPolicy.STATELESS`.
- Technical accounts with long random passwords, one per client, so one can be revoked without affecting others.
- Rotate those passwords regularly; Basic has no expiry of its own.
- Prefer tokens for public APIs and many clients.

### Containerization and cloud deployment

TLS usually ends at a load balancer or ingress in front of the container. Make sure the hop from there to the container is inside a trusted network or encrypted as well, and that the load balancer does not log the `Authorization` header. Point health checks at a public endpoint (Chapter 12).

### Configuration and secrets

Clients need the password in their configuration. Store it in a secret store or in environment variables provided by the platform, never in the client's repository (module 30). On the server side, nothing changes: the hashes of 01.04.

### Maintenance and upgrades

Moving a client from Basic to tokens can be done step by step: run both mechanisms on the same API for a while, as separate filters, and remove Basic when the last client has moved. Tutorial 01.06 shows how several security filter chains can serve different paths, for example Basic for `/api/partner/**` and tokens for the rest.

## 16. Interview Preparation

### Beginner questions

**1. What does an HTTP Basic request contain?**

**Short answer:** The header `Authorization: Basic` followed by the Base64 encoding of `user-name:password`.

**Detailed explanation:** The client sends it with every request. The server decodes it, splits it at the first colon and checks the password like any password login.

**Real-world context:** `curl -u`, Maven, Docker and most HTTP libraries build this header for you.

**2. Is HTTP Basic secure?**

**Short answer:** Only over HTTPS. Base64 is an encoding, not encryption.

**Detailed explanation:** Anyone who sees one request can decode the password. Over TLS the header is encrypted with everything else; the remaining risks are leaks in logs and clients, and the lack of expiry.

**Real-world context:** Many internal tools still use Basic, always behind TLS.

**3. What is the realm?**

**Short answer:** The name of the protected area, sent in the `WWW-Authenticate` challenge.

**Detailed explanation:** Browsers show it in their login dialog and remember credentials per server and realm. It does not affect permissions. Spring Security's default is `Realm`; `realmName(...)` changes it.

**Real-world context:** A clear realm helps people and password managers choose the right account.

### Intermediate questions

**4. When does Spring Security send a WWW-Authenticate header?**

**Short answer:** When the entry point is called for a request that is not marked as a script call.

**Detailed explanation:** The entry point is called after a failed Basic login and after an access rule denies an anonymous request. For `X-Requested-With: XMLHttpRequest` a plain 401 is sent. A 403 never carries a challenge.

**Real-world context:** Single-page applications send the header to avoid the browser dialog.

**5. Why can a password contain a colon, but a user name cannot?**

**Short answer:** The decoded credentials are split at the first colon.

**Detailed explanation:** Everything before the first colon is the user name, everything after it the password. A colon in the user name would move part of it into the password.

**Real-world context:** Registration forms of systems that offer Basic reject colons in user names.

**6. Why does a Basic API create sessions, and how do you stop it?**

**Short answer:** The request cache saves rejected requests in a session; `SessionCreationPolicy.STATELESS` stops it.

**Detailed explanation:** The Basic login itself keeps the context in the request only. But before calling the entry point, `ExceptionTranslationFilter` saves the request for a later redirect, and that creates the session. `STATELESS` replaces the request cache with one that saves nothing.

**Real-world context:** Memory problems on API servers under scanner traffic are often traced back to this.

### Senior questions

**7. What does HTTP Basic cost at scale, and what are the alternatives?**

**Short answer:** A full password check per request; tokens or API keys avoid it.

**Detailed explanation:** BCrypt is slow on purpose, so a high request rate means many cores spent on hashing. A signed token is checked with a fast signature verification; an API key with a fast lookup of a high-entropy secret. Both can expire or be revoked without a password change.

**Real-world context:** Teams often start with Basic for partners and move to OAuth 2 client credentials as traffic grows.

**8. Why is there no logout for HTTP Basic?**

**Short answer:** The server keeps no state, and the browser keeps the credentials.

**Detailed explanation:** There is no session to end. The browser resends cached credentials until it is closed, and no standard header tells it to forget them. Workarounds with deliberate 401s are browser-specific and unreliable.

**Real-world context:** This is one reason Basic is not used for applications where people share computers.

**9. How does a malformed Basic header differ from a wrong password inside Spring Security?**

**Short answer:** It fails in the converter, before the `AuthenticationManager`, so no authentication event is published.

**Detailed explanation:** `BasicAuthenticationConverter` throws `BadCredentialsException` for invalid Base64 or a missing colon. The filter catches it and calls the entry point. The client sees the same 401, but listeners for failure events never hear about it.

**Real-world context:** Monitoring that only counts failure events misses broken clients; count 401 answers too.

### Architect questions

**10. When would you choose HTTP Basic for a new system today?**

**Short answer:** For a small number of trusted technical clients, over TLS, where simplicity matters more than expiry and delegation.

**Detailed explanation:** Basic is universal and needs no infrastructure. It lacks expiry, scopes and revocation without a password change, and it costs a hash per request. For many clients, third parties or people, tokens, OAuth 2 or sessions fit better.

**Real-world context:** Internal build tools, metrics scraping and webhooks are typical remaining uses.

**11. How would you migrate partners from Basic to tokens without downtime?**

**Short answer:** Accept both for a transition period, measure who still uses Basic, then remove it.

**Detailed explanation:** Add a token filter next to `BasicAuthenticationFilter`, or a separate filter chain per path (01.06). Log which mechanism authenticated each request, contact the remaining Basic clients, and switch Basic off when the count reaches zero.

**Real-world context:** Large API providers announced such deprecations months ahead and published per-client usage.

## Part 6 · Practice

Change, break and extend the application, then look back at what was learned and ahead to the next tutorial.

## 17. Hands-On Exercises

Each exercise starts from the finished project. Run `./mvnw test` before and after; undo the changes of an exercise before starting the next one.

#### Exercise 1 · Bring back the cookie (Break)

**Goal.** See the request cache create a session.

**Hints.** Remove the `sessionManagement` line. Call `curl -i http://localhost:8080/api/hello` and `curl -i -u bob:bob-password http://localhost:8080/api/hello`, and compare the headers. Run the tests.

**Expected result.** The anonymous 401 carries `Set-Cookie: JSESSIONID=...`; bob's 200 does not. Two tests fail: `aRejectedRequestCreatesNoSessionEither` and `anonymousCallerGetsTheChallengeAndNoCookie`.

#### Exercise 2 · The default realm (Modify)

**Goal.** Find out what `realmName` really changes.

**Hints.** Replace `basic -> basic.realmName(REALM)` with `Customizer.withDefaults()`. Look at the challenge with curl and at the browser dialog in a private window.

**Expected result.** `WWW-Authenticate: Basic realm="Realm", charset="UTF-8"`. Every status code stays the same; only the tests that compare the whole challenge fail.

#### Exercise 3 · Pin row 3 with a test (Extend)

**Goal.** Protect the API against somebody adding form login again.

**Hints.** Write a test that sends `Accept: text/html` to `/api/hello` and expects 401 with the challenge and no `Location` header. Then add `.formLogin(Customizer.withDefaults())` to `SecurityConfig` and run it.

**Expected result.** Green without form login; with form login the test fails with a 302 to `/login`, while curl without `Accept` still gets the 401.

#### Exercise 4 · Read the wire (Explore)

**Goal.** See the exact bytes that travel.

**Hints.** Run `curl --trace-ascii - -u 'erin:bücher:2026' http://localhost:8080/api/public/whoami`. Find the header, copy the Base64 value and decode it. Then repeat against an `https://` site of your choice and look at what `--trace-ascii` shows before the request.

**Expected result.** Over HTTP, the header is in clear text and decodes to `erin:bücher:2026`. Over HTTPS, the trace first shows the TLS handshake; on the network only encrypted bytes travel.

#### Exercise 5 · A client with the wrong charset (Fix)

**Goal.** Find and fix a classic client bug.

**Hints.** Write a small Java client with `java.net.http.HttpClient` that builds the header with `(user + ":" + password).getBytes(StandardCharsets.ISO_8859_1)`. Call `/api/public/whoami` as bob, then as erin. Read the server log.

**Expected result.** bob works, erin gets 401 and the log shows `AUTHENTICATION failure: user=erin reason=BadCredentialsException`. With `UTF_8` both work.

#### Exercise 6 · A JavaScript page without the dialog (Extend)

**Goal.** Build the front-end team's page.

**Hints.** Add `src/main/resources/static/app.html` and permit `/app.html` in the rules. In the page, call `/api/hello` with `fetch`, once without and once with the header `X-Requested-With: XMLHttpRequest`, and show the status in the page.

**Expected result.** Without the header the browser opens its login dialog; with it, the page shows 401 and no dialog appears. Add a small form that builds the `Authorization` header with `btoa` and the page can log in by itself.

#### Exercise 7 · A technical account for the partner (Extend)

**Goal.** Give the partner's script its own account instead of bob's.

**Hints.** Create a long random password (`openssl rand -base64 32`) and its BCrypt hash. Add a user `partner` with the role `PARTNER`, a rule `/api/partner/**` for that role and an endpoint `GET /api/partner/report`. Write tests for 200 as partner and 403 as alice.

**Expected result.** The partner can read only its own report; bob's password no longer appears in any script.

### Solutions

#### Exercise 1

```text
HTTP/1.1 401
Set-Cookie: JSESSIONID=A3C2E7DA9E550A7509166DB4EB689085; Path=/; HttpOnly
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
```

The successful Basic login stores the context only for the request, so bob gets no cookie even now. The anonymous request is saved by the request cache before the challenge is sent, and that needs a session.

#### Exercise 3

```java
@Test
void browsersGetTheChallengeNotALoginPage() throws Exception {
    mockMvc.perform(get("/api/hello").accept(MediaType.TEXT_HTML))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE,
                    "Basic realm=\"Bookshop API\", charset=\"UTF-8\""))
            .andExpect(header().doesNotExist(HttpHeaders.LOCATION));
}
```

#### Exercise 5

```text
String credentials = user + ":" + password;
String header = "Basic " + Base64.getEncoder()
        .encodeToString(credentials.getBytes(StandardCharsets.UTF_8));   // not ISO_8859_1, not getBytes()
HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:8080/api/public/whoami"))
        .header("Authorization", header)
        .build();
```

#### Exercise 6

```xml
<script>
async function call(withHeader) {
    const headers = withHeader ? { "X-Requested-With": "XMLHttpRequest" } : {};
    const response = await fetch("/api/hello", { headers });
    document.getElementById("result").textContent = response.status;
}
</script>
```

```java
.requestMatchers("/app.html").permitAll()
```

Without the `permitAll` rule, the page itself would be answered with the challenge, and the dialog would appear before any script runs.

## 18. Summary

### Back to the bookshop

The partner's script now gets a clear 401 with a challenge that names the "Bookshop API", sends bob's (and soon its own) credentials with every request, and receives no cookie it would have to ignore. The front-end team marks its calls with `X-Requested-With` and handles 401 in its own page, without the grey dialog. Operations sees no more sessions on the API servers. And erin, with a colon and an umlaut in her password, logs in like everybody else.

### What was learned

HTTP Basic sends `user-name:password`, Base64-encoded, in the `Authorization` header of every request. The server answers a missing or failed login with 401 and `WWW-Authenticate: Basic realm="...", charset="UTF-8"`, except for script calls, which get a plain 401. `httpBasic(basic -> basic.realmName(...))` configures the filter, the converter and a delegating entry point. Removing form login makes that entry point the only one. `SessionCreationPolicy.STATELESS` stops the request cache from creating sessions, so the API keeps no state and every request is a full login.

### Key takeaways

- Base64 is not encryption: Basic needs HTTPS, always.
- 401 with a challenge means "log in"; 403 means "not allowed", without a challenge.
- Name the realm; it is what clients and people see.
- One login mechanism per API gives one predictable answer.
- Scripts send `X-Requested-With: XMLHttpRequest` to avoid the browser dialog.
- Credentials are split at the first colon and decoded as UTF-8.
- Make Basic APIs stateless, and remember the cost: one password check per request.
- Never log the `Authorization` header.

### Important classes

`BasicAuthenticationFilter`, `BasicAuthenticationConverter`, `BasicAuthenticationEntryPoint`, `DelegatingAuthenticationEntryPoint`, `HttpStatusEntryPoint`, `HttpBasicConfigurer`, `ExceptionTranslationFilter`, `SessionCreationPolicy`, `NullRequestCache`, `RequestHeaderRequestMatcher`.

### Important annotations

`@Configuration`, `@Bean`, `@SecurityScheme`, `@SecurityRequirement`, `@SpringBootTest`, `@AutoConfigureMockMvc`, `@RecordApplicationEvents`, `@LocalServerPort`.

### Important design patterns

- **Chain of responsibility:** the filters, each deciding whether to act or pass the request on.
- **Strategy:** `AuthenticationEntryPoint`, `AuthenticationConverter`, `RequestCache`: exchangeable behaviour behind small interfaces.
- **Composite / delegation:** `DelegatingAuthenticationEntryPoint` chooses among entry points by request matcher.
- **Builder with customizers:** `HttpSecurity` and its configurers, changed through lambdas.

## 19. Further Reading

### Official Spring documentation

- Basic authentication: [docs.spring.io/spring-security/reference/servlet/authentication/passwords/basic.html](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/basic.html)
- Servlet authentication architecture (entry points, ExceptionTranslationFilter): [docs.spring.io/spring-security/reference/servlet/authentication/architecture.html](https://docs.spring.io/spring-security/reference/servlet/authentication/architecture.html)
- Session management: [docs.spring.io/spring-security/reference/servlet/authentication/session-management.html](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html)
- springdoc-openapi security schemes: [springdoc.org](https://springdoc.org/)

### OWASP references

- OWASP Authentication Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html)
- OWASP REST Security Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/REST_Security_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/REST_Security_Cheat_Sheet.html)
- OWASP Transport Layer Security Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Transport_Layer_Security_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Transport_Layer_Security_Cheat_Sheet.html)

### Standards

- RFC 7617 - The 'Basic' HTTP Authentication Scheme
- RFC 9110 - HTTP Semantics, sections 11 (authentication) and 15.5.2 (401), 15.5.4 (403)
- RFC 4648 - The Base16, Base32, and Base64 Data Encodings
- RFC 6797 - HTTP Strict Transport Security

### In this series

01.04 PasswordEncoder · 01.06 SecurityFilterChain · 01.07 AuthenticationManager · 01.12 AuthenticationEntryPoint · 01.13 AccessDeniedHandler · 01.14 Testing · Module 03 JWT · Module 11 Sessions · Module 15 CSRF · Module 16 CORS · Module 23 Security Headers · Module 28 API Keys

## 20. Next Tutorial

### 01.06 SecurityFilterChain

This tutorial changed three lines of `SecurityConfig`, and the filter chain went from 16 filters to 13. We have used `SecurityFilterChain` since 01.01 without looking at it closely.

Tutorial 01.06 opens it up: what `HttpSecurity` builds, how `FilterChainProxy` picks a chain, how to run several chains side by side, for example HTTP Basic for `/api/partner/**` and something else for the rest, and how to order them with `securityMatcher` and `@Order`.

```mermaid
flowchart TB
    A["01.01 Default Security"] --> B["01.02 Authentication vs Authorization"] --> C["01.03 InMemoryUserDetailsManager"] --> D["01.04 PasswordEncoder"] --> E["01.05 HTTP Basic"] --> F["01.06 SecurityFilterChain"]
    style E fill:#5fa035,color:#fff
    style F fill:#eef3ef,stroke:#5fa035,stroke-width:3px
```

*Figure 20.1 - The road ahead in module 01.*

> **A problem this project cannot handle yet**
>
> The front-end team wants a web page with a real login form and a session, and the partner wants to keep HTTP Basic, stateless, on the same application. One `SecurityFilterChain` cannot be stateful and stateless at once. 01.06 shows how two chains share one application.

## Appendix A: Annotation Reference

Every annotation used in this tutorial. HTTP Basic itself needs no annotation; it is configured in code.

#### @SpringBootApplication

- **Purpose:** Component scanning plus auto-configuration.
- **Lifecycle:** Processed at startup; our `SecurityFilterChain` and `UserDetailsService` beans make Spring Boot's defaults step back.
- **Example:** `HttpBasicApplication`.
- **Common mistake:** Placing it in a sub-package so that `config` is not scanned.
- **Related:** `@EnableAutoConfiguration`.

#### @Configuration

- **Purpose:** Declares a class that contributes beans.
- **Lifecycle:** Parsed at startup; `@Bean` methods are proxied so they return singletons.
- **Example:** `SecurityConfig`, `UserConfig`, `PasswordConfig`, `SecurityEventsConfig`, `OpenApiConfig`.
- **Common mistake:** Two classes that both declare a `SecurityFilterChain` without `securityMatcher`: the application fails to start (01.06).
- **Related:** `@Bean`.

#### @Bean

- **Purpose:** Registers the method's return value as a bean.
- **Lifecycle:** Called once at startup.
- **Example:** `SecurityFilterChain securityFilterChain(HttpSecurity http)`.
- **Common mistake:** Creating an `HttpSecurity` yourself; always let Spring inject the prototype bean.
- **Related:** `@Configuration`.

#### @Component, @EventListener

- **Purpose:** A scanned bean whose methods react to application events.
- **Lifecycle:** Called synchronously when Spring Security publishes an authentication or authorization event.
- **Example:** `SecurityEventLogger`: one log line per login result and per denial.
- **Common mistake:** Logging the whole `Authentication` including credentials; log the name and authorities only.
- **Related:** `AuthenticationEventPublisher`.

#### @RestController, @RequestMapping, @GetMapping, @PathVariable

- **Purpose:** REST endpoints returning JSON.
- **Lifecycle:** Mapped at startup; called only after the filter chain has let the request through.
- **Example:** `AccessController`, `AdminUserController`.
- **Common mistake:** Sending 401 from a controller (Chapter 14, mistake 7).
- **Related:** `@ResponseStatus`.

#### @OpenAPIDefinition, @Info, @SecurityScheme, @SecurityRequirement, @Tag, @Operation, @ApiResponse

- **Purpose:** Describe the API for Swagger UI.
- **Lifecycle:** Read by springdoc when the OpenAPI document is generated.
- **Example:** `@SecurityScheme(type = SecuritySchemeType.HTTP, scheme = "basic")`: the Basic header as an OpenAPI scheme.
- **Common mistake:** Believing these annotations protect anything. Only `SecurityConfig` does.
- **Related:** springdoc-openapi.

#### @SpringBootTest, @AutoConfigureMockMvc, @Autowired

- **Purpose:** Start the whole application context with the real filter chain, and inject `MockMvc`.
- **Lifecycle:** The context is cached and shared between test classes with the same configuration.
- **Example:** `HttpBasicHeaderTests`, `AccessMatrixTests`, `SecurityEventsTests`.
- **Common mistake:** Using `@WebMvcTest` without importing `SecurityConfig`: the tests then run against Spring Boot's default chain.
- **Related:** `@WebMvcTest`.

#### @RecordApplicationEvents, @ExtendWith(OutputCaptureExtension.class), @LocalServerPort

- **Purpose:** Record published events; capture log output; inject the random port of a real server.
- **Lifecycle:** Per test method.
- **Example:** `everyRequestIsAFullLogin` counts two success events; `anonymousCallerGetsTheChallengeAndNoCookie` calls the real server.
- **Common mistake:** Forgetting `webEnvironment = RANDOM_PORT`; `@LocalServerPort` then has nothing to inject.
- **Related:** `ApplicationEvents`, `CapturedOutput`.

#### @Test

- **Purpose:** Marks a JUnit 5 test method.
- **Lifecycle:** Each test method gets a new instance of the test class.
- **Example:** 45 tests in six classes.
- **Common mistake:** Test names that describe the code instead of the behaviour; here every name is a sentence about what the client sees.
- **Related:** `@ParameterizedTest`.

## Appendix B: Class Reference

#### BasicAuthenticationFilter

- **Purpose:** Reads the Basic header and authenticates the request.
- **Methods:** `doFilterInternal`, `setAuthenticationConverter`, `setSecurityContextRepository`, `setCredentialsCharset`.
- **Relationships:** Uses `BasicAuthenticationConverter`, the `AuthenticationManager` and the entry point.
- **Usage:** Added by `httpBasic()`; Chapter 9.

#### BasicAuthenticationConverter

- **Purpose:** Turns the header into an unauthenticated `UsernamePasswordAuthenticationToken`.
- **Methods:** `convert(HttpServletRequest)`, `setCredentialsCharset`.
- **Relationships:** Implements `AuthenticationConverter`; used by `BasicAuthenticationFilter`.
- **Usage:** Rows 9 to 14.

#### BasicAuthenticationEntryPoint

- **Purpose:** Writes the challenge and sends 401.
- **Methods:** `commence`, `setRealmName`.
- **Relationships:** Implements `AuthenticationEntryPoint`; the default of the delegating entry point.
- **Usage:** Every 401 with `WWW-Authenticate`.

#### DelegatingAuthenticationEntryPoint

- **Purpose:** Chooses an entry point by request matcher.
- **Methods:** `builder()`, `addEntryPointFor`, `defaultEntryPoint`, `commence`.
- **Relationships:** Built by `HttpBasicConfigurer` around `HttpStatusEntryPoint` and `BasicAuthenticationEntryPoint`.
- **Usage:** Figure 9.2.

#### HttpStatusEntryPoint

- **Purpose:** Answers with a status code and nothing else.
- **Methods:** `commence`.
- **Relationships:** Used for `X-Requested-With: XMLHttpRequest`.
- **Usage:** Row 4.

#### HttpBasicConfigurer

- **Purpose:** The configurer behind `http.httpBasic(...)`.
- **Methods:** `realmName`, `authenticationEntryPoint`, `authenticationDetailsSource`.
- **Relationships:** Registers the entry point with `ExceptionHandlingConfigurer`; adds the filter.
- **Usage:** `SecurityConfig`.

#### ExceptionTranslationFilter

- **Purpose:** Turns security exceptions from later filters into 401 or 403.
- **Methods:** `doFilter`, `sendStartAuthentication`.
- **Relationships:** Calls the request cache and the entry point for anonymous callers, the access-denied handler otherwise.
- **Usage:** Rows 2 to 4 and 8; Figure 9.3.

#### SessionCreationPolicy

- **Purpose:** Tells Spring Security when it may create a session.
- **Values:** `ALWAYS`, `IF_REQUIRED` (default), `NEVER`, `STATELESS`.
- **Relationships:** Read by `SessionManagementConfigurer`, which configures the request cache and the security context repository.
- **Usage:** Step 8; module 11 compares all four.

#### NullRequestCache

- **Purpose:** A request cache that saves nothing.
- **Methods:** `saveRequest` (does nothing), `getRequest` (returns `null`).
- **Relationships:** Installed with `STATELESS` instead of `HttpSessionRequestCache`.
- **Usage:** Why the anonymous 401 sets no cookie.
