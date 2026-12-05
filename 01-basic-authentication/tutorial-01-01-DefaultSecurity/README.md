# 01.01 - Default Security

**Spring Security From Beginner To Architect** · Module 01 Basic Authentication · Step 1 of 15

What Spring Security does to a Spring Boot application before you write a single line of security code.

| Material | Where |
|---|---|
| Full guide (PDF, English) | [pdf/tutorial-01-01-guide.pdf](pdf/tutorial-01-01-guide.pdf) |
| Full guide (PDF, Turkish) | [pdf/tutorial-01-01-guide-tr.pdf](pdf/tutorial-01-01-guide-tr.pdf) |
| Postman | [postman/collection.json](postman/collection.json), [postman/environment.json](postman/environment.json) |
| Extra docs | [docs/](docs/) |

Quick start:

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

### Friday afternoon at the bookshop

A small online bookshop is building a back-office REST API. Its first version has three endpoints: a greeting, a status check and an echo service that the team uses to try out requests. Nobody has thought about security yet. The API runs on a test server in the office network, "just for now".

On Friday afternoon a contractor connects a laptop to the office Wi-Fi. A script on that laptop scans the network for open web servers, finds the API, and calls every URL it can guess. Every call answers `200 OK`. Nothing bad happens this time, because the API holds no real data yet. But the team lead, Bob, asks the obvious question on Monday morning: *"What would have happened if the order data had already been there?"*

The developer, Alice, adds one dependency to `pom.xml`: `spring-boot-starter-security`. No configuration, no code. She restarts the application, and the same script now gets `401 Unauthorized` on every URL.

One line changed the behaviour of the whole application. This tutorial is about understanding exactly what that line switched on.

### Why the problem exists

Every web application answers requests. Without protection it answers *anybody*: a customer, a competitor, a search engine crawler, or a script that tries thousands of URLs per second. Before an application can decide *what* a caller may do, it must first know *who* the caller is. This is the job of **authentication**.

Writing authentication by hand is surprisingly hard. You need to read credentials from the request, compare passwords safely, remember the user between requests, reject callers who are not logged in, protect forms against forged requests, add the right response headers, and do all of this for every single URL without forgetting one. A single forgotten endpoint is enough for a data leak.

> **An everyday analogy**
>
> An office building without a reception desk lets anybody walk in. Spring Boot's default security is the reception desk that appears the moment you install it: everybody must show a badge. It does not yet know who works on which floor. That comes later.

### What happens if we ignore it

- **Data leaks.** An open endpoint is found by scanners within hours of being reachable. Order data, customer addresses, internal reports: whatever the API returns, the scanner keeps.
- **Unwanted changes.** An open `POST` or `DELETE` endpoint lets anybody change data, not just read it.
- **Forgotten endpoints.** When security is added endpoint by endpoint, the one that is forgotten becomes the vulnerability. Security that is on by default fails safe.
- **Compliance.** Regulations such as GDPR require that personal data is protected against unauthorised access. "We had not switched it on yet" is not a defence.

### Real-world examples

- **Internal admin tool.** A team builds a small Spring Boot tool to view orders. A developer adds Spring Security to "do it later". From that moment the tool is no longer open on the company network, even before anyone writes a login page.
- **Prototype for a client demo.** A startup shows a prototype to an investor over the internet. The generated password gives quick protection for the demo day, while the real user management is still being built.
- **Upgrading a legacy service.** A team adds Spring Security to an existing service and suddenly every integration test fails with 401. Knowing the defaults explains the failures in minutes instead of hours.

### Common use cases

- Learning and experimenting with Spring Security.
- Local development, before real users and roles exist.
- Short-lived prototypes and demos that must not be completely open.
- A starting point from which you replace one default after another.

### When NOT to use what we build here

> **Never in production**
>
> The default setup has one shared user, a password that is printed into the log, stored in plain text and changed on every restart. It has no roles, no public endpoints and both form login and HTTP Basic switched on. Spring Boot itself warns about this at startup: the generated password *"is for development use only"*.

Also avoid it for any service with more than one kind of user, any service behind an API gateway that already authenticates callers, and any stateless token-based API (JWT, OAuth2). All of these need their own configuration, which this series builds step by step.

> **The question for this tutorial**
>
> Alice added one line and wrote no security code at all. So who is allowed into the API now, with which password, and how does a browser get in when it cannot type a password into curl?

## 2. What We Are Building

### Learning objectives

After this tutorial you will be able to:

1. Explain what Spring Boot switches on when `spring-boot-starter-security` is on the classpath, and which auto-configuration classes do it.
2. Find the generated password, explain how it is stored (`{noop}`) and why it changes on every restart.
3. Call a protected API with HTTP Basic and predict whether the answer is `200`, `401` or a redirect to `/login`.
4. Explain why a `POST` with valid credentials is rejected, and why a real server shows `401` where a MockMvc test shows `403`.
5. Name the default security headers and what each one prevents.
6. Read the 16 default filters in order and point to the ones that made each decision.
7. Test all of the above with MockMvc and a hand-built HTTP Basic header.

### Actors

| Actor | Credentials | In the story |
| --- | --- | --- |
| Anonymous API client | none | The contractor's scanning script, or curl without `-u`. |
| Anonymous browser | none | Somebody who types the API address into a browser. |
| The default user | `user` / generated password from the log | Alice, testing the API after the change. |
| Caller with a wrong password | `user` / `wrong` | A typo, or yesterday's password after a restart. |
| Unknown user | `admin` / anything | Somebody guessing user names. |

### Endpoints

| Endpoint | Purpose | Result without credentials | Result with credentials |
| --- | --- | --- | --- |
| `GET /api/hello` | Greeting | 401 (API) / 302 to `/login` (browser) | 200 |
| `GET /api/public/status` | Status, *meant* to be public | 401: still protected | 200 |
| `POST /api/echo` | Echoes posted text | 401 | rejected: no CSRF token |
| `GET /login`, `/logout` | Generated pages | 200 | 200 |
| `/swagger-ui.html`, `/v3/api-docs` | API documentation | 401 / 302 | 200 |

Three endpoints are ours (`/api/**`); the others come from Spring Security (`/login`, `/logout`) and from springdoc (Swagger UI). The second column of the first table already shows the surprise of this tutorial: an endpoint named "public" is not public.

### Expected behaviour, in plain words

- Every URL, whatever its name, now needs a login. Without one, an API client gets **401** and a browser is sent to a login page.
- Exactly one user exists, called `user`. Its password is printed in the log at startup and is different after every restart.
- A wrong password and an unknown user name get the same answer: 401.
- A `POST` is refused even with the right password, because a second protection (CSRF) is switched on as well.
- Every answer carries a set of security headers.

### Where this tutorial sits

|  | Tutorial | What it adds |
| --- | --- | --- |
| Previous | none | This is the first tutorial of the series. |
| **This** | **01.01 Default Security** | **One dependency, everything locked: one generated user, login page, HTTP Basic, CSRF, headers.** |
| Next | 01.02 Authentication vs Authorization | A known user with a role, first access rules, 401 versus 403. |

### The reader's view

```mermaid
flowchart TB
    subgraph YOU ["What you do"]
        A["Call any URL"]
    end
    subgraph APP ["What the application checks"]
        Q1{"Login sent?"}
        Q2{"Login correct?"}
        Q3{"Browser?"}
    end
    subgraph SEE ["What you see"]
        R200["200<br/>the data"]
        R401["401<br/>log in first"]
        R302["302<br/>to the login page"]
    end
    A --> Q1
    Q1 -- "yes" --> Q2
    Q2 -- "yes" --> R200
    Q2 -- "no" --> R401
    Q1 -- "no" --> Q3
    Q3 -- "yes" --> R302
    Q3 -- "no" --> R401
```

*Figure 2.1 - Reader perspective. One question decides everything: is there a correct login?*

Read the diagram from the top. The application does not care which URL you call. It only asks whether you sent a correct login, and, if you did not, whether you are a browser that can be shown a login page.

### High-level architecture

```mermaid
flowchart TB
    Client["Client<br/>browser, curl, Postman"] -->|HTTP| Tomcat["Embedded Tomcat"]
    Tomcat --> DFP["DelegatingFilterProxy"]
    DFP --> FCP["FilterChainProxy<br/>springSecurityFilterChain"]
    FCP --> SFC["Default SecurityFilterChain<br/>16 filters"]
    SFC -->|authenticated| DS["DispatcherServlet"]
    DS --> HC["HelloController"]
    DS --> SD["springdoc<br/>Swagger UI, /v3/api-docs"]
    SFC -. "loads user" .-> UDS["InMemoryUserDetailsManager<br/>user / generated password"]
```

*Figure 2.2 - Architecture. Every request passes the security filters before it reaches Spring MVC.*

Our code is only the controller at the bottom. Everything between Tomcat and the controller was created by Spring Boot when the security starter appeared on the classpath. Chapter 9 opens each box.

## 3. See the Final Result First

This is what the finished application does. You will run the same commands yourself in Chapter 5; for now, read the answers. Each block shows the request, the status code and the important part of the response.

### What the log says at startup

```text
WARN ... UserDetailsServiceAutoConfiguration :

Using generated security password: 8e557245-73e2-4286-969a-ff57fe326336

This generated password is for development use only. Your security configuration
must be updated before running your application in production.
```

Nobody wrote this password. Spring Boot generated it, and it will be different after the next restart.

### What succeeds

```bash
# The default user with the generated password
curl -i -u user:8e557245-73e2-4286-969a-ff57fe326336 http://localhost:8080/api/hello
HTTP/1.1 200
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
{"message":"Hello, you are authenticated!"}

# The generated login page needs no login
curl -i http://localhost:8080/login
HTTP/1.1 200
...<h2 class="form-signin-heading">Please sign in</h2>...
```

Look at the headers of the first answer: nobody asked for them, yet they are there. Chapter 5, step 8 explains each one.

### What is rejected

```bash
# No login at all
curl -i http://localhost:8080/api/hello
HTTP/1.1 401
WWW-Authenticate: Basic realm="Realm", charset="UTF-8"

# Wrong password, or a user that does not exist: the same answer
curl -i -u user:wrong http://localhost:8080/api/hello
HTTP/1.1 401
curl -i -u admin:admin http://localhost:8080/api/hello
HTTP/1.1 401

# An endpoint that is called "public"
curl -i http://localhost:8080/api/public/status
HTTP/1.1 401

# A POST with the correct password
curl -i -u user:8e557245-... -H "Content-Type: application/json" -d '{"text":"hi"}' http://localhost:8080/api/echo
HTTP/1.1 401
```

The last two answers are the surprises of this tutorial. A path name means nothing to Spring Security, and a `POST` fails even with the right password. Both are explained step by step in Chapter 5.

### In a browser

A browser asks for `text/html`, and gets a friendlier answer: instead of a bare 401 it is redirected (`302`) to `/login`, a sign-in page that Spring Security generates itself. After signing in, the browser is sent back to the page it originally asked for.

```bash
curl -i -H "Accept: text/html" http://localhost:8080/api/hello
HTTP/1.1 302
Location: http://localhost:8080/login
```

> *Screenshot placeholder: the generated "Please sign in" page at /login*

### The whole picture

| Request | No login | Browser, no login | Correct login | Wrong password |
| --- | --- | --- | --- | --- |
| `GET /api/hello` | 401 | 302 | 200 | 401 |
| `GET /api/public/status` | 401 | 302 | 200 | 401 |
| `POST /api/echo` | 401 | 401 | **401** | 401 |
| `GET /login` | 200 | 200 | 200 | 200 |
| `GET /v3/api-docs` | 401 | 302 | 200 | 401 |

This table is the target of the tutorial. By the end of Chapter 6 you will be able to explain every cell, including the bold one.

> **Checkpoint #1**
>
> **Question.** The endpoint `/api/public/status` has the word "public" in its path. Why does a call without a login still get 401?
>
> **Answer.** Because the default rule does not look at paths at all. It says: every request must be authenticated. Which paths are open is a decision only you can make, in your own security configuration (01.02 and 01.06). Spring Security never guesses it from a name.

## Part 2 · Build

Build the application in small steps, see progress after each one, and check every row of the behaviour matrix.

## 4. Project Setup

The project is a plain Spring Boot web application. The lesson of this tutorial is a single dependency; everything else is the usual setup of the series.

### Technology stack

| Technology | Version | Role in this tutorial |
| --- | --- | --- |
| Java | 21 | Language; records for the JSON shapes. |
| Spring Boot | 4.2 | Auto-configuration: creates every security default you will observe. |
| Spring Security | 7.x (managed by Boot) | Filters, default user, login page, CSRF, headers. |
| springdoc-openapi | 3.2.1 | Swagger UI and the OpenAPI document. |
| Maven wrapper | 3.9 | Build without a local Maven installation. |

### Dependencies

| Dependency | What it adds | Why we need it |
| --- | --- | --- |
| `spring-boot-starter-webmvc` | Spring MVC, embedded Tomcat, Jackson | The REST endpoints. |
| `spring-boot-starter-security` | Spring Security core, config and web, plus Boot's security auto-configuration | **The lesson.** Added in step 3, so that you see the application before and after. |
| `springdoc-openapi-starter-webmvc-ui` | Swagger UI, `/v3/api-docs` | Trying the API in a browser (Chapter 10). |
| `spring-boot-starter-webmvc-test` | JUnit 5, AssertJ, MockMvc | The tests (Chapter 13). |

> **Not yet: spring-security-test**
>
> The helpers from `spring-security-test` (`@WithMockUser`, `httpBasic()`, `csrf()`) arrive in 01.14. Until then the tests build the `Authorization` header by hand, so you can see exactly what travels over the wire.

### Configuration

```properties
spring.application.name=tutorial-01-01-default-security
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.api-docs.path=/v3/api-docs
#logging.level.org.springframework.security=TRACE
```

There is no `spring.security.*` property, on purpose. Every security behaviour in this tutorial is a default.

### Folder structure

```text
tutorial-01-01-DefaultSecurity/
├── README.md                       this guide in Markdown (same chapters)
├── pom.xml                         dependencies; spring-boot-starter-security is the lesson
├── mvnw, mvnw.cmd, .mvn/           Maven wrapper: no local Maven installation needed
├── Dockerfile                      runs the jar built by ./mvnw package
├── docker-compose.yml              runs the image on port 8080
├── postman/
│   ├── collection.json             7 requests with test scripts
│   └── environment.json            baseUrl, username, password
├── docs/
│   ├── architecture.md             components and the 16 default filters
│   ├── request-flow.md             sequence diagrams per scenario
│   ├── annotations.md              every annotation and property
│   └── interview-questions.md      questions with answers
├── database/schema/README.md       no database in this step
├── docx/tutorial-01-01-guide.docx  this guide (English)
├── docx/tutorial-01-01-guide-tr.docx this guide (Turkish)
└── src/
    ├── main/java/com/snncoding/security/defaultsecurity/
    │   ├── DefaultSecurityApplication.java
    │   ├── config/
    │   │   └── OpenApiConfig.java
    │   └── web/
    │       ├── HelloController.java
    │       └── dto/
    │           ├── GreetingResponse.java
    │           ├── StatusResponse.java
    │           └── EchoRequest.java
    ├── main/resources/
    │   └── application.properties
    └── test/java/com/snncoding/security/defaultsecurity/
        ├── DefaultSecurityApplicationTests.java
        └── web/
            └── HelloControllerSecurityTests.java
```

| Folder / package | Purpose |
| --- | --- |
| `defaultsecurity` (root) | The application class. Spring Boot scans this package and everything below it. |
| `config` | Configuration classes. In this step only Swagger documentation; from 01.06 on the `SecurityConfig` lives here. |
| `web` | REST controllers: the HTTP boundary of the application. |
| `web/dto` | Data transfer objects: the JSON shapes of requests and responses, written as Java records. |
| `src/main/resources` | `application.properties`: all configuration in one place. |
| `src/test/java` | Tests that start the full application and send requests through the real security filters. |
| `docs`, `postman`, `docx` | Learning material. Not part of the application. |

> **Notice what is missing**
>
> There is no `security` package, no `SecurityConfig` class, no `spring.security.*` property and no database. This is deliberate: everything you see in this tutorial is Spring Boot's default.

## 5. Step-by-Step Implementation

We build the project in ten small steps. After each step you can run the application and observe the result. The first two steps produce an *unprotected* application on purpose, so that you can see the difference that step 3 makes.

### Step 1 · Create the project

- **Goal:** A runnable, empty Spring Boot 4.2 project with the Maven wrapper.
- **Why it matters:** Every later step changes this project; it has to start from a state that runs.
- **Files created:** `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`, `DefaultSecurityApplication.java`, `application.properties`.
- **Files changed:** none

#### Code

Generate the project at [start.spring.io](https://start.spring.io) with: Maven, Java 21, Spring Boot 4.2.0, group `com.snncoding.security`, artifact `tutorial-01-01-default-security`, package `com.snncoding.security.defaultsecurity`, dependency *Spring Web*. Then add the springdoc dependency. At this point the `pom.xml` must **not** contain Spring Security yet.

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.0</version>
</parent>

<properties>
    <java.version>21</java.version>
    <springdoc.version>3.2.1</springdoc.version>
</properties>

<dependencies>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-webmvc</artifactId>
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

```java
@SpringBootApplication
public class DefaultSecurityApplication {
    public static void main(String[] args) {
        SpringApplication.run(DefaultSecurityApplication.class, args);
    }
}
```

#### Explanation

The parent POM manages the versions of every Spring dependency, so we never write a version for a Spring Boot starter. In Spring Boot 4 the web starter is called `spring-boot-starter-webmvc` and each starter has a matching `-test` starter. The Maven wrapper downloads the right Maven version on first use, so learners do not need Maven installed.

#### Expected result

`./mvnw spring-boot:run` starts Tomcat on port 8080.

#### Verification

```bash
./mvnw spring-boot:run
...Tomcat started on port 8080 (http)
```

#### Common mistakes

- Choosing Java 17 in the generator: Spring Boot 4 still runs on 17, but this series uses Java 21 language features.
- Adding a `<version>` to Spring Boot starters. It overrides the managed version and can cause incompatible combinations.

### Step 2 · Write a controller without security

- **Goal:** Three endpoints that we will later watch Spring Security protect.
- **Why it matters:** You can only see what security changes if you have seen the application without it.
- **Files created:** `web/HelloController.java`, `web/dto/GreetingResponse.java`, `web/dto/StatusResponse.java`, `web/dto/EchoRequest.java`.
- **Files changed:** none

#### Code

```java
@RestController
@RequestMapping("/api")
public class HelloController {

    @GetMapping("/hello")
    public GreetingResponse hello() {
        return new GreetingResponse("Hello, you are authenticated!");
    }

    @GetMapping("/public/status")
    public StatusResponse status() {
        return new StatusResponse("UP");
    }

    @PostMapping("/echo")
    public GreetingResponse echo(@RequestBody EchoRequest request) {
        return new GreetingResponse("You said: " + request.text());
    }
}

public record GreetingResponse(String message) { }
public record StatusResponse(String status) { }
public record EchoRequest(String text) { }
```

#### Explanation

Each endpoint demonstrates one behaviour of the default security: `/api/hello` shows authentication, `/api/public/status` shows that a path name does not make an endpoint public, and `POST /api/echo` shows CSRF protection.

Run it now and confirm that everything answers `200`. Remember this moment: it is the last time the application is open.

```bash
curl -i http://localhost:8080/api/hello
HTTP/1.1 200
{"message":"Hello, you are authenticated!"}
```

#### Expected result

`curl localhost:8080/api/hello` answers `200` without any credentials. The application is completely open.

#### Verification

```bash
curl -i http://localhost:8080/api/public/status   # 200 {"status":"UP"}
curl -i -H "Content-Type: application/json" -d '{"text":"hi"}' http://localhost:8080/api/echo   # 200
```

#### Common mistakes

- Using `@Controller` instead of `@RestController`: the return value is then treated as a view name, not as JSON.

### Step 3 · Add spring-boot-starter-security

- **Goal:** Secure the whole application with one dependency.
- **Why it matters:** This one dependency is the whole lesson: it locks every endpoint without any code.
- **Files created:** none
- **Files changed:** `pom.xml`

#### Code

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
```

#### What the dependency provides

- `spring-security-core`: `Authentication`, `AuthenticationManager`, `UserDetails`, `UserDetailsService`, `PasswordEncoder`, `SecurityContextHolder`.
- `spring-security-config`: the `HttpSecurity` DSL and `@EnableWebSecurity`.
- `spring-security-web`: all servlet filters, `FilterChainProxy`, `SecurityFilterChain`, entry points, CSRF and header support.
- `spring-boot-security`: Spring Boot's security auto-configuration, including `SecurityProperties` (in Boot 4 in the package `org.springframework.boot.security.autoconfigure`).

#### Auto-configuration effects

| Auto-configuration | Effect |
| --- | --- |
| `SecurityAutoConfiguration` | Enables web security and publishes authentication events. |
| `SpringBootWebSecurityConfiguration` | Registers the default `SecurityFilterChain` (only when you have not defined one). |
| `UserDetailsServiceAutoConfiguration` | Creates an `InMemoryUserDetailsManager` with one user and logs the password (only when you have not defined a user source). |
| `SecurityFilterAutoConfiguration` | Registers `DelegatingFilterProxy` in Tomcat under the name `springSecurityFilterChain`. |

The default chain is equivalent to this code, which you will write yourself in 01.06:

```java
http
    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
    .formLogin(Customizer.withDefaults())
    .httpBasic(Customizer.withDefaults());
```

#### Expected result

Every endpoint now requires authentication. The call that answered 200 in step 2 answers 401.

#### Verification

```bash
./mvnw spring-boot:run
curl -i http://localhost:8080/api/hello   # 401: the same call as in step 2
```

#### Common mistakes

- Adding the dependency to an existing application and being surprised that every call, including health checks and integration tests, now returns `401`.
- Adding `spring-security-core` alone: without the starter there is no auto-configuration and nothing is protected.

### Step 4 · Start the application and read the log

- **Goal:** Find the generated password.
- **Why it matters:** Without the password nobody, not even you, can call the API.
- **Files created:** none
- **Files changed:** none

#### Code

```bash
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run

WARN ... UserDetailsServiceAutoConfiguration :

Using generated security password: 8e557245-73e2-4286-969a-ff57fe326336

This generated password is for development use only. Your security configuration
must be updated before running your application in production.

INFO ... Global AuthenticationManager configured with UserDetailsService bean
         with name inMemoryUserDetailsManager
```

#### Explanation

`SecurityProperties.User` holds the name `user` and a password created with `UUID.randomUUID()`. Because the password was generated (not set by you), `UserDetailsServiceAutoConfiguration` logs it at `WARN` level and stores it as `{noop}<uuid>` in the in-memory user store.

The `application.properties` file sets only the application name and the Swagger paths. It contains no `spring.security.*` property on purpose:

```properties
spring.application.name=tutorial-01-01-default-security
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.api-docs.path=/v3/api-docs
#logging.level.org.springframework.security=TRACE
```

#### Expected result

A log line with a random UUID password.

#### Verification

Restart the application and compare: the password in the log is different. Search the log for the word `generated`, not at `INFO` level only.

#### Common mistakes

- Reusing yesterday's password: a new one is generated on every start.
- Searching the log at `INFO` filters: the line is logged at `WARN`.

### Step 5 · Call the API with and without credentials

- **Goal:** See authentication succeed and fail.
- **Why it matters:** This is authentication in its simplest form: the same URL answers 200 or 401 depending on the login.
- **Files created:** none
- **Files changed:** none

#### Code

```bash
# 1. No credentials
curl -i http://localhost:8080/api/hello
HTTP/1.1 401
WWW-Authenticate: Basic realm="Realm", charset="UTF-8"

# 2. Correct credentials (curl builds the Basic header for us)
curl -i -u user:8e557245-73e2-4286-969a-ff57fe326336 http://localhost:8080/api/hello
HTTP/1.1 200
{"message":"Hello, you are authenticated!"}

# 3. Wrong password
curl -i -u user:wrong http://localhost:8080/api/hello
HTTP/1.1 401

# 4. The "public" endpoint
curl -i http://localhost:8080/api/public/status
HTTP/1.1 401
```

#### Explanation

1. `curl -u` sends `Authorization: Basic dXNlcjo4ZTU1...`, the Base64 of `user:password`.
2. `BasicAuthenticationFilter` decodes it and asks the `AuthenticationManager` to authenticate.
3. The manager loads the user from `InMemoryUserDetailsManager` and compares passwords with the `{noop}` encoder.
4. On success the `Authentication` is stored in the `SecurityContextHolder` and the request continues to the controller.
5. Without the header, `AnonymousAuthenticationFilter` sets an anonymous identity, `AuthorizationFilter` denies it, and `ExceptionTranslationFilter` calls the HTTP Basic entry point, which answers `401`.

> **Why is /api/public/status protected?**
>
> Spring Security does not read path names. The default rule is `anyRequest().authenticated()`: every request, whatever its path. Opening specific paths is a decision you make in your own `SecurityFilterChain` (tutorial 01.06).

#### Expected result

200 with the generated password; 401 without a login, with a wrong password, and on the endpoint named "public".

#### Verification

Each of the four commands above is its own verification. Compare the status codes with rows 1 to 5 of the behaviour matrix in Chapter 6.

> **Checkpoint #2**
>
> **Question.** A wrong password and a user name that does not exist both get 401 with the same body. Why does the application not say "unknown user"?
>
> **Answer.** Because that message would help an attacker: by trying names, they could learn which user names exist and then concentrate on guessing their passwords. Spring Security hides the difference on purpose. 01.03 shows where this happens inside the login logic.

### Step 6 · Open the API in a browser

- **Goal:** See the generated login page.
- **Why it matters:** Browsers cannot send a password with `-u`; they need a page to type it into.
- **Files created:** none
- **Files changed:** none

#### Code

```bash
curl -i -H "Accept: text/html" http://localhost:8080/api/hello
HTTP/1.1 302
Location: http://localhost:8080/login
```

> *Screenshot placeholder: the generated "Please sign in" page at /login*

#### Explanation

1. The browser sends `Accept: text/html`.
2. `ExceptionTranslationFilter` stores the original request in the session (`HttpSessionRequestCache`) and calls the entry point.
3. The entry point is a `DelegatingAuthenticationEntryPoint`. For requests that accept HTML it uses the form login entry point and redirects to `/login`.
4. `DefaultLoginPageGeneratingFilter` answers `GET /login` with a generated HTML page that already contains a hidden CSRF token field.
5. The form posts to `/login`; `UsernamePasswordAuthenticationFilter` authenticates, saves the result in the HTTP session and redirects back to the saved request.
6. `GET /logout` shows a generated confirmation page (`DefaultLogoutPageGeneratingFilter`); `POST /logout` logs out (`LogoutFilter`).

#### Expected result

Opening `http://localhost:8080/api/hello` in a browser redirects to `/login`. After signing in you are sent back to `/api/hello`.

#### Verification

Open `http://localhost:8080/api/hello` in a private browser window. You land on `/login`; after signing in you see the greeting JSON. Then open `/logout` and confirm.

### Step 7 · Send a POST request

- **Goal:** Meet CSRF protection.
- **Why it matters:** State-changing requests need a second protection besides the login: the CSRF token.
- **Files created:** none
- **Files changed:** none

#### Code

```bash
curl -i -u user:<password> -H "Content-Type: application/json" \
     -d '{"text":"hi"}' http://localhost:8080/api/echo
HTTP/1.1 401
```

#### Explanation

`CsrfFilter` runs *before* `BasicAuthenticationFilter`. It sees a state-changing request without a CSRF token and calls the `AccessDeniedHandler`, which sends `403 Forbidden`. The credentials are never checked.

Why does curl show `401` then? The `403` is an error, so Tomcat forwards the request to Spring Boot's `/error` page. Since Spring Security 6, error dispatches pass through the security filters as well, and `/error` is protected like everything else. The forwarded request carries no authentication (the Basic credentials were never processed), so the client finally receives `401`. A MockMvc test does not perform the error forward and shows the original `403`.

```mermaid
sequenceDiagram
    participant C as curl
    participant X as CsrfFilter
    participant T as Tomcat
    participant E as /error (protected)
    C->>X: POST /api/echo, Basic credentials, no CSRF token
    X-->>T: sendError(403)
    T->>E: ERROR dispatch to /error
    E-->>C: 401 (anonymous request to a protected path)
```

*Figure 5.1 - Why a CSRF rejection reaches the client as 401.*

#### Expected result

The `POST` is rejected even with the correct password: 401 on a real server.

#### Verification

Send the same request with `-X GET` to `/api/hello`: 200. Only the unsafe method is refused. The test `postWithoutCsrfTokenIsRejectedWith403EvenWithValidCredentials` shows the original 403.

#### Common mistakes

- Calling `csrf().disable()` just to make a POST work. For browser applications that use cookies this removes a real protection. Learn when it is safe first (03.10, module 15).

> **Checkpoint #3**
>
> **Question.** The CSRF filter rejected the `POST` with 403. Why does curl show 401?
>
> **Answer.** The 403 is an error, so Tomcat forwards the request to `/error`. That forward passes through the security filters again, `/error` is protected like every other URL, and the forwarded request carries no authentication because the Basic header was never processed. So the client sees the answer for an anonymous call: 401. A MockMvc test does no error forward and shows the 403.

### Step 8 · Inspect the security headers

- **Goal:** Recognise the default response headers.
- **Why it matters:** Some attacks are stopped by the browser, but only if the server sends the right headers.
- **Files created:** none
- **Files changed:** none

#### Code

```bash
curl -I -u user:<password> http://localhost:8080/api/hello
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
```

| Header | What it prevents |
| --- | --- |
| `X-Content-Type-Options: nosniff` | The browser guessing a different content type (MIME sniffing), which can turn an upload into executable script. |
| `X-Frame-Options: DENY` | Showing the page inside a frame on another site (clickjacking). |
| `Cache-Control`, `Pragma`, `Expires` | Browsers and proxies caching responses that may contain personal data. |
| `X-XSS-Protection: 0` | Switches off the old browser XSS filter, which caused more problems than it solved. |
| `Strict-Transport-Security` | Downgrades from HTTPS to HTTP. Only sent over HTTPS, so not visible on localhost. |

All of them are written by `HeaderWriterFilter`, one of the first filters in the chain.

#### Expected result

Every response carries `X-Content-Type-Options`, `X-Frame-Options` and cache-control headers.

#### Verification

Run the command against `/login` and against a 401 answer: the headers are there too. They are written for every response, successful or not.

### Step 9 · Document the API with Swagger

- **Goal:** Make Swagger UI able to call the protected API.
- **Why it matters:** Swagger UI is the easiest way to try a protected API without typing curl commands.
- **Files created:** `config/OpenApiConfig.java`; Swagger annotations on `HelloController`.
- **Files changed:** none

#### Code

```java
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Tutorial 01.01 - Default Security", version = "1.0",
                description = "Every endpoint is protected by Spring Boot's default security. ..."),
        security = @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH))
@SecurityScheme(name = OpenApiConfig.BASIC_AUTH, type = SecuritySchemeType.HTTP, scheme = "basic")
public class OpenApiConfig {
    public static final String BASIC_AUTH = "basicAuth";
}
```

#### Explanation

Swagger UI does not know that the API uses HTTP Basic. `@SecurityScheme` declares the scheme, and the global `@SecurityRequirement` tells Swagger UI to send it with every request. This adds the **Authorize** button.

> **Documentation only**
>
> These annotations describe security to Swagger. They do not secure, open or change anything in Spring Security.

#### Expected result

Swagger UI shows an **Authorize** button and can call the protected endpoints.

#### Verification

Open `http://localhost:8080/swagger-ui.html`, sign in, click **Authorize**, enter `user` and the generated password, and execute `GET /api/hello`: 200. Chapter 10 has the details.

### Step 10 · Prove everything with tests

- **Goal:** Turn every observation of this chapter into an automated test.
- **Why it matters:** A behaviour that is not tested can silently change with the next upgrade.
- **Files created:** `DefaultSecurityApplicationTests.java`, `web/HelloControllerSecurityTests.java`.
- **Files changed:** none

#### Code

```bash
./mvnw test

Tests run: 4,  Failures: 0 -- in DefaultSecurityApplicationTests
Tests run: 10, Failures: 0 -- in HelloControllerSecurityTests
```

Chapter 13 explains each test. The tests deliberately build the `Authorization` header by hand instead of using the helpers from `spring-security-test`, so that you see exactly what travels over the wire. Those helpers are introduced in tutorial 01.14.

#### Expected result

All tests pass.

#### Verification

The Maven output above is the verification: 14 tests, no failures. Every row of the behaviour matrix (Chapter 6) has a test; Chapter 13 shows which.

## 6. Verify the Behaviour

01.01 is an *authentication* topic. The matrix therefore has one row per kind of caller (anonymous, valid credentials, wrong password, unknown user, browser) plus the two protections that come with the defaults: CSRF and headers. Run every request yourself; each row is also an automated test (Chapter 13).

### Behaviour matrix

| # | Scenario | Request | Expected | Evidence |
| --- | --- | --- | --- | --- |
| 1 | Anonymous API client | `GET /api/hello` | 401 | `WWW-Authenticate: Basic realm="Realm"` |
| 2 | Default user, generated password | `-u user:<password>` `/api/hello` | 200 | `Hello, you are authenticated!` |
| 3 | Wrong password | `-u user:wrong` `/api/hello` | 401 | Same answer as row 1 |
| 4 | Unknown user | `-u admin:admin` `/api/hello` | 401 | Same answer as row 3: no hint that `admin` does not exist |
| 5 | Anonymous, path named "public" | `GET /api/public/status` | 401 | Path names do not open anything |
| 6 | Anonymous browser | `-H "Accept: text/html"` `/api/hello` | 302 | `Location: /login` |
| 7 | Anybody, login page | `GET /login` | 200 | Generated page "Please sign in" with a hidden `_csrf` field |
| 8 | Default user, POST without CSRF token | `-u user:<password>` `POST /api/echo` | 401 (403 in MockMvc) | The controller is never reached |
| 9 | Default user, any response | `curl -I -u user:<password>` `/api/hello` | 200 | `nosniff`, `DENY`, `no-store` |
| 10 | API documentation | `GET /v3/api-docs` without / with login | 401 / 200 | Swagger is protected like everything else |

### Why did this happen?

#### Rows 1, 3 and 4: no correct login, no access

The default rule says every request must come from an authenticated caller. Without a login header the caller is anonymous and is refused. With a wrong password, or a user name that does not exist, the login fails. In all three cases the API client is told how to log in: the `WWW-Authenticate` header names the Basic scheme. Rows 3 and 4 look identical on purpose, so that nobody can test which user names exist.

#### Row 2: the only way in

Exactly one user exists, created by Spring Boot with the generated password. The login succeeds, the request reaches the controller, and the controller's answer is returned unchanged.

#### Row 5: names are not rules

The default rule is "every request". It does not read the path. An endpoint becomes open only when you write a rule for it (01.02).

#### Rows 6 and 7: a browser gets a login page

Two login mechanisms are switched on: HTTP Basic for programs and form login for browsers. A request that asks for HTML is sent to `/login`, a page that the login filters themselves generate. That page must of course be reachable without a login.

#### Row 8: the second protection

The CSRF protection checks every `POST`, `PUT`, `PATCH` and `DELETE` for a secret token *before* the login is even looked at. curl sends no token, so the request is refused. On a real server the refusal travels through `/error` and arrives as 401 (step 7).

#### Row 9: headers for free

One of the first filters writes the security headers on every response, before anything else can go wrong.

#### Row 10: no exceptions

Swagger UI and the OpenAPI document are URLs like any other, so they need a login too.

Chapter 9 shows which filter produced each of these answers.

### Request flow

```mermaid
flowchart TB
    R["Incoming request"] --> CSRF{"POST/PUT/PATCH/DELETE<br/>without CSRF token?"}
    CSRF -- yes --> D403["403 from CsrfFilter<br/>(client sees 401 after /error forward)"]
    CSRF -- no --> BASIC{"Authorization: Basic<br/>header present?"}
    BASIC -- "yes, valid" --> OK["Authenticated"]
    BASIC -- "yes, invalid" --> D401["401"]
    BASIC -- no --> ANON["Anonymous user"]
    ANON --> EP{"Accepts text/html?"}
    EP -- yes --> LOGIN["302 redirect to /login"]
    EP -- no --> B401["401 + WWW-Authenticate: Basic"]
    OK --> CTRL["HelloController"] --> R200["200 JSON"]
```

*Figure 6.1 - Request flow. The same URL produces four different outcomes.*

Every row of the matrix ends in one of the boxes at the bottom of the diagram. Rows 1, 3, 4 and 5 end in the 401 boxes, row 6 in the redirect, row 8 in the CSRF box, and row 2 in the controller.

> **Checkpoint #4**
>
> **Question.** You add `spring.security.user.password=secret` to `application.properties` and restart. Which rows of the matrix change?
>
> **Answer.** None of the status codes change. Row 2 now works with `user:secret` instead of a generated password, and the startup log no longer prints a password, because Spring Boot only logs passwords that it generated itself. The rules, the login page, CSRF and the headers stay exactly the same.

## Part 3 · Understand

You have seen the behaviour. Now name the concepts, read the code as architecture, and look inside Spring Security.

## 7. Core Concepts

You have seen every behaviour of this tutorial from the outside. Now each one gets its name. Every concept below points back to something you observed in Chapters 3 to 6.

**Met here, taught later:** authentication versus authorization (01.02), users defined in code (01.03), password encoders (01.04), HTTP Basic in depth (01.05), your own `SecurityFilterChain` (01.06), the `SecurityContext` (01.09), entry points (01.12), CSRF (02.12, module 15), headers (module 23).

#### Secure by default and auto-configuration

- **You see:** Every endpoint locked after adding one dependency (step 3).
- **Spring stores:** Beans created by auto-configuration classes: a `SecurityFilterChain`, an `InMemoryUserDetailsManager`, a `DelegatingFilterProxy` registration.
- **Why it matters:** You never opt in to security; you opt out of specific defaults by declaring your own beans. Each auto-configuration *backs off* when it finds your bean.
- **Mistakes:** Adding `spring-security-core` alone: without the starter there is no auto-configuration and nothing is protected.

#### Authentication

- **You see:** The `-u user:password` part of every curl call; 200 when it is right (row 2), 401 when it is wrong (rows 3, 4).
- **Spring stores:** An `Authentication` object: the principal (who), the credentials (the proof, erased after the login) and the authorities.
- **Why it matters:** Nothing else can be decided before the caller's identity is known.
- **Mistakes:** Believing that a successful login means the caller may do anything. The default rule happens to say so; 01.02 changes it.

#### The default user

- **You see:** `Using generated security password: ...` in the log (step 4).
- **Spring stores:** One `UserDetails` named `user` with the password `{noop}<uuid>` and no authorities, in an `InMemoryUserDetailsManager`.
- **Why it matters:** Gives you a working login without any code, so you can see security before you configure it.
- **Mistakes:** Hard-coding the generated password in scripts or tests: it changes on every restart.

#### Password storage format

- **You see:** Nothing in the response; the prefix `{noop}` in the stored password (test `defaultUserIsStoredInTheUserDetailsService`).
- **Spring stores:** `{id}encodedPassword`. The id names the algorithm; `noop` means plain text.
- **Why it matters:** The prefix lets one application hold passwords in different formats and migrate them (01.04).
- **Mistakes:** Copying `{noop}` for real users: one leak exposes every password.

#### The anonymous caller

- **You see:** A request without a login is refused with 401, not with a crash (row 1).
- **Spring stores:** An `AnonymousAuthenticationToken` when no login was sent, so there is always *somebody* to make a decision about.
- **Why it matters:** Code and rules never need to handle `null`. 01.02 shows the anonymous user in a response.
- **Mistakes:** Assuming "no login" means "no authentication object".

#### HTTP Basic

- **You see:** `curl -u`, the `Authorization: Basic ...` header, and `WWW-Authenticate: Basic` on a 401 (rows 1 to 4).
- **Spring stores:** Nothing between requests: the password is sent and checked with every single request.
- **Why it matters:** The simplest scheme for programs and scripts (RFC 7617).
- **Mistakes:** Thinking Base64 is encryption. Anybody who sees the header can decode the password, so Basic needs HTTPS.

#### Form login and the generated pages

- **You see:** The redirect to `/login` and the "Please sign in" page (rows 6, 7).
- **Spring stores:** After a successful form login, the `Authentication` in the HTTP session; the browser keeps a `JSESSIONID` cookie.
- **Why it matters:** Browsers need a page to type a password into. Spring Security generates one until you write your own (module 02).
- **Mistakes:** Looking for an HTML file in the project: the page is produced by a filter.

#### Authentication entry point

- **You see:** 401 for curl, 302 to `/login` for a browser, for the same URL (rows 1 and 6).
- **Spring stores:** Nothing. It is a strategy that *starts* a login when an anonymous caller is refused; one per login mechanism, chosen per request.
- **Why it matters:** The right way to ask for a login depends on the client.
- **Mistakes:** Expecting a browser to receive a 401, or an API client to follow a redirect to an HTML page.

#### CSRF protection

- **You see:** A `POST` with the correct password refused (row 8).
- **Spring stores:** A secret token per session; every unsafe method must send it back.
- **Why it matters:** Without it, a malicious page could make a logged-in browser send requests the user never intended. The browser adds the session cookie automatically, so the server cannot tell the difference.
- **Mistakes:** Disabling CSRF just to make a `POST` work in curl.

#### Security headers

- **You see:** `X-Content-Type-Options`, `X-Frame-Options`, `Cache-Control` on every response (row 9).
- **Spring stores:** Nothing; the headers are written per response.
- **Why it matters:** They make the browser block content sniffing, clickjacking and caching of personal data.
- **Mistakes:** Removing them because "an API does not need headers". Browsers still call APIs.

#### The security filter chain

- **You see:** Every decision above happened before the controller was reached.
- **Spring stores:** An ordered list of 16 filters, each with one job, held by the `FilterChainProxy` bean.
- **Why it matters:** The order is part of the security: CSRF is checked before the login, headers are written first, the access decision comes last.
- **Mistakes:** Trying to secure a controller from the inside. By the time it runs, the decision has been made.

> **Checkpoint #5**
>
> **Question.** Row 1 shows that an anonymous call to `/api/hello` is refused. Which concept turns the refusal into a 401 for curl and into a redirect for a browser?
>
> **Answer.** The authentication entry point. The refusal itself is the same for both clients; the entry point decides *how to ask for a login*: with `WWW-Authenticate: Basic` for programs, with a redirect to the login page for browsers.

## 8. Source Code Deep Dive

### Component diagram

```mermaid
flowchart TB
    SP["SecurityProperties"]:::boot --> UDSAC["UserDetailsService-<br/>AutoConfiguration"]:::boot
    UDSAC --> IMUDM["InMemoryUserDetailsManager"]:::sec
    AM["AuthenticationManager"]:::sec --> IMUDM
    SFAC["SecurityFilter-<br/>AutoConfiguration"]:::boot --> DFP["DelegatingFilterProxy"]:::sec
    DFP --> FCP["FilterChainProxy"]:::sec
    SAC["Security-<br/>AutoConfiguration"]:::boot --> FCP
    SWSC["SpringBootWeb-<br/>SecurityConfiguration"]:::boot --> CHAIN["SecurityFilterChain"]:::sec
    FCP --> CHAIN
    CHAIN -. "uses" .-> AM
    CHAIN -->|"allowed requests"| HC["HelloController"]:::ours
    HC --> DTO["DTO records"]:::ours
    OAC["OpenApiConfig"]:::ours
    classDef boot fill:#e3edf2,stroke:#2e6e8e
    classDef sec fill:#eef3ef,stroke:#5fa035
    classDef ours fill:#fbeee3,stroke:#d9822b
```

*Figure 8.1 - Components. Blue: Spring Boot auto-configuration. Green: Spring Security beans it creates. Orange: the only code we wrote.*

The diagram makes the point of this tutorial visible: almost every box is blue or green. Our code is the controller, its records and the Swagger description. None of it is security code.

### DefaultSecurityApplication.java

- **Purpose:** Entry point of the application.
- **Responsibilities:** Starts Spring Boot, which scans the package `com.snncoding.security.defaultsecurity` and runs all auto-configurations.
- **Lifecycle:** `main` runs once. `SpringApplication.run` creates the application context, starts Tomcat and returns when the application is ready.
- **Relationships:** Indirectly causes the creation of every security bean through `@SpringBootApplication` → `@EnableAutoConfiguration`.
- **Methods:** `main(String[] args)`: delegates to `SpringApplication.run`.

### HelloController.java

- **Purpose:** The REST API used to observe the default security.
- **Responsibilities:** Maps three HTTP endpoints to methods and returns JSON records. Contains no security code.
- **Lifecycle:** Singleton bean created at startup, shared by all requests. It is stateless, so concurrent requests are safe.
- **Relationships:** Called by `DispatcherServlet`, *after* the security filters have allowed the request. Uses the three DTO records.

| Method | Mapping | Explanation |
| --- | --- | --- |
| `hello()` | `GET /api/hello` | Returns a fixed greeting. Reaching this method proves the caller is authenticated. |
| `status()` | `GET /api/public/status` | Returns `{"status":"UP"}`. Demonstrates that "public" in a path means nothing to Spring Security. |
| `echo(EchoRequest)` | `POST /api/echo` | Echoes the posted text. Never reached without a CSRF token. |

### OpenApiConfig.java

- **Purpose:** Describes the API and its HTTP Basic scheme for springdoc.
- **Responsibilities:** Provides title, version and description; declares the `basicAuth` scheme; makes it a global requirement.
- **Lifecycle:** Read once by springdoc when the OpenAPI document is first built.
- **Relationships:** Used only by springdoc. No relationship with Spring Security.
- **Members:** `BASIC_AUTH`: the scheme name, shared by `@SecurityScheme` and `@SecurityRequirement` so the two cannot drift apart.

### GreetingResponse, StatusResponse, EchoRequest

- **Purpose:** Immutable JSON shapes. Java records generate the constructor, accessors, `equals`, `hashCode` and `toString`; Jackson 3 (used by Spring Boot 4) maps them to and from JSON without annotations.

### application.properties

| Property | Explanation |
| --- | --- |
| `spring.application.name` | Name shown in every log line. |
| `springdoc.swagger-ui.path` | Address of Swagger UI. `/swagger-ui.html` redirects to `/swagger-ui/index.html`. |
| `springdoc.api-docs.path` | Address of the OpenAPI JSON document. |
| `logging.level.org.springframework.security` | Commented out. Set to `TRACE` to see every filter decision for every request. |

### The classes Spring creates for us

The most interesting code of this tutorial is the code we did *not* write. Open these classes in your IDE (Ctrl+N / Cmd+O):

- `SpringBootWebSecurityConfiguration`: the default `SecurityFilterChain` bean, guarded by `@ConditionalOnDefaultWebSecurity`.
- `UserDetailsServiceAutoConfiguration`: the in-memory user and the password log line.
- `SecurityProperties`: the `spring.security.user.*` properties and the UUID generation.
- `FilterChainProxy`: the bean that actually runs the filters.

### Important design decisions

- **No security code at all.** Every behaviour in this tutorial must come from Spring Boot, so the project contains no `SecurityConfig`, no user and no `spring.security.*` property.
- **Three endpoints, three lessons.** One for authentication, one for the meaning of path names, one for CSRF.
- **Records for JSON.** Immutable, no boilerplate, no annotations needed with Jackson 3.

## 9. Spring Security Internals

This chapter follows a request from Tomcat to the controller and names the component behind every row of the behaviour matrix. It covers only what 01.01 touches; the internals of your own chain come in 01.06 and module 20.

### From Tomcat to the controller

```text
HTTP request
   ↓
Tomcat
   ↓
DelegatingFilterProxy            (servlet filter, registered by Spring Boot)
   ↓
FilterChainProxy                 (Spring bean "springSecurityFilterChain")
   ↓
SecurityFilterChain              (the default chain, 16 filters)
   ↓
BasicAuthenticationFilter        (reads the Authorization header)
   ↓
AuthenticationManager            (ProviderManager)
   ↓
AuthenticationProvider           (DaoAuthenticationProvider)
   ↓
UserDetailsService               (InMemoryUserDetailsManager)
   ↓
SecurityContext                  (SecurityContextHolder, ThreadLocal)
   ↓
AuthorizationFilter              (anyRequest().authenticated())
   ↓
DispatcherServlet → HelloController
```

### Filter chain diagram

| # | Filter |
|---|---|
| 1 | `DisableEncodeUrlFilter` |
| 2 | `WebAsyncManagerIntegrationFilter` |
| 3 | `SecurityContextHolderFilter` |
| 4 | **`HeaderWriterFilter`** |
| 5 | **`CsrfFilter`** |
| 6 | `LogoutFilter` |
| 7 | **`UsernamePasswordAuthenticationFilter`** |
| 8 | `DefaultResourcesFilter` |
| 9 | **`DefaultLoginPageGeneratingFilter`** |
| 10 | `DefaultLogoutPageGeneratingFilter` |
| 11 | **`BasicAuthenticationFilter`** |
| 12 | `RequestCacheAwareFilter` |
| 13 | `SecurityContextHolderAwareRequestFilter` |
| 14 | `AnonymousAuthenticationFilter` |
| 15 | **`ExceptionTranslationFilter`** |
| 16 | **`AuthorizationFilter`** |

*Read left to right, top to bottom: every request passes filter 1 first and filter 16 last, then reaches the DispatcherServlet. Green: the filters used in this tutorial. Bold: the filters used in this tutorial.*

*Figure 9.1 - The 16 filters of the default chain, in execution order. Highlighted: the filters this tutorial uses.*

You can print this list at startup with `logging.level.org.springframework.security.web.DefaultSecurityFilterChain=DEBUG`:

```text
DEBUG o.s.s.web.DefaultSecurityFilterChain : Will secure any request with filters:
DisableEncodeUrlFilter, WebAsyncManagerIntegrationFilter, SecurityContextHolderFilter,
HeaderWriterFilter, CsrfFilter, LogoutFilter, UsernamePasswordAuthenticationFilter,
DefaultResourcesFilter, DefaultLoginPageGeneratingFilter, DefaultLogoutPageGeneratingFilter,
BasicAuthenticationFilter, RequestCacheAwareFilter, SecurityContextHolderAwareRequestFilter,
AnonymousAuthenticationFilter, ExceptionTranslationFilter, AuthorizationFilter
```

### Security flow

```mermaid
flowchart TB
    A["HeaderWriterFilter<br/>adds headers"] --> B["CsrfFilter<br/>checks token"]
    B --> C["UsernamePasswordAuthenticationFilter<br/>POST /login"]
    C --> D["BasicAuthenticationFilter<br/>Authorization header"]
    D --> E["AnonymousAuthenticationFilter<br/>fallback identity"]
    E --> F["ExceptionTranslationFilter<br/>401 / 302 / 403"]
    F --> G["AuthorizationFilter<br/>authenticated?"]
    G --> H["Controller"]
```

*Figure 9.2 - Security flow through the filters that matter in this tutorial.*

### Sequence of a successful request

```mermaid
sequenceDiagram
    participant C as curl
    participant B as BasicAuthenticationFilter
    participant M as AuthenticationManager
    participant U as InMemoryUserDetailsManager
    participant A as AuthorizationFilter
    participant H as HelloController
    C->>B: GET /api/hello + Basic header
    B->>M: authenticate(user, password)
    M->>U: loadUserByUsername("user")
    U-->>M: UserDetails(user, {noop}uuid)
    M-->>B: authenticated token
    B->>B: SecurityContextHolder.setContext(...)
    B->>A: next filter
    A->>H: access granted
    H-->>C: 200 + greeting JSON
```

*Figure 9.3 - Successful HTTP Basic request.*

### Internal classes, in execution order

| # | Filter | Responsibility |
| --- | --- | --- |
| 1 | `DisableEncodeUrlFilter` | Prevents the session id from being written into URLs (`;jsessionid=...`), where it would leak into logs and referrers. |
| 2 | `WebAsyncManagerIntegrationFilter` | Makes the security context available to asynchronous request processing (`Callable`). |
| 3 | `SecurityContextHolderFilter` | Loads the `SecurityContext` from the session (form login) into the `SecurityContextHolder` and clears it after the request. |
| 4 | `HeaderWriterFilter` | Writes the security headers. |
| 5 | `CsrfFilter` | Creates CSRF tokens and rejects unsafe methods without a valid token. |
| 6 | `LogoutFilter` | Handles `POST /logout`: clears the context, invalidates the session. |
| 7 | `UsernamePasswordAuthenticationFilter` | Handles `POST /login` from the login form. |
| 8 | `DefaultResourcesFilter` | Serves the CSS used by the generated pages. |
| 9 | `DefaultLoginPageGeneratingFilter` | Renders `GET /login`. |
| 10 | `DefaultLogoutPageGeneratingFilter` | Renders `GET /logout`. |
| 11 | `BasicAuthenticationFilter` | Authenticates requests that carry an `Authorization: Basic` header. |
| 12 | `RequestCacheAwareFilter` | After login, replays the request that was saved before the redirect. |
| 13 | `SecurityContextHolderAwareRequestFilter` | Implements servlet API methods such as `request.getUserPrincipal()` and `isUserInRole()`. |
| 14 | `AnonymousAuthenticationFilter` | If nobody authenticated, sets an `AnonymousAuthenticationToken` so later code never sees `null`. |
| 15 | `ExceptionTranslationFilter` | Catches `AuthenticationException` / `AccessDeniedException` thrown further down and turns them into 401, 302 or 403. |
| 16 | `AuthorizationFilter` | Asks the `AuthorizationManager` whether the current `Authentication` may access the request. Default: authenticated only. |

### How authentication is delegated

```mermaid
flowchart TB
    BAF["BasicAuthenticationFilter"] -->|"UsernamePasswordAuthenticationToken<br/>(unauthenticated)"| PM["ProviderManager<br/>(AuthenticationManager)"]
    PM --> DAP["DaoAuthenticationProvider"]
    DAP -->|"loadUserByUsername"| UDS["InMemoryUserDetailsManager"]
    DAP -->|"matches(raw, {noop}...)"| PE["DelegatingPasswordEncoder"]
    DAP -->|"authenticated token"| PM
    PM --> BAF
    BAF --> SCH["SecurityContextHolder"]
```

*Figure 9.4 - The authentication delegation used by both HTTP Basic and form login.*

The `ProviderManager` holds a list of `AuthenticationProvider`s and asks each one in turn. Here there is one: `DaoAuthenticationProvider`, which loads the user, checks the account flags, and compares the password through a `DelegatingPasswordEncoder`. The encoder reads the `{noop}` prefix and selects the plain-text comparison. Tutorials 01.07 and 01.08 take this delegation apart.

### How the entry point is chosen

Both form login and HTTP Basic register an entry point together with a `RequestMatcher`. `ExceptionTranslationFilter` uses a `DelegatingAuthenticationEntryPoint` that asks the matchers in order: requests whose `Accept` header prefers `text/html` get the form login entry point (redirect), requests sent with `X-Requested-With: XMLHttpRequest` or that do not ask for HTML get the HTTP Basic entry point (`401`). A request without an `Accept` header, like plain `curl`, is treated as an API call.

### Why error dispatches are secured

Spring Security 6 changed the default so that every dispatcher type, including `ERROR` and `FORWARD`, passes through `AuthorizationFilter`. This closes a class of bugs where an error page leaked information to anonymous callers. The side effect is the `401` after a CSRF rejection, explained in step 7. You will permit `/error` explicitly once you write your own chain.

### Back-off: how the defaults disappear

| You define… | …and Spring Boot stops creating |
| --- | --- |
| a `SecurityFilterChain` bean | the default filter chain |
| a `UserDetailsService`, `AuthenticationManager` or `AuthenticationProvider` bean | the in-memory user and the generated password |
| `spring.security.user.name/password/roles` | nothing; the default user just gets your values (01.03) |

### Which component decided each row

| Rows | Decided by | Response written by |
| --- | --- | --- |
| 1, 5, 10 | `AuthorizationFilter` (anonymous caller, rule `authenticated()`) | `ExceptionTranslationFilter` → Basic entry point |
| 3, 4 | `BasicAuthenticationFilter` → `ProviderManager` | Basic entry point, directly from the filter |
| 2 | `AuthorizationFilter` grants | the controller |
| 6 | `AuthorizationFilter` | `ExceptionTranslationFilter` → form login entry point (redirect) |
| 7 | `DefaultLoginPageGeneratingFilter` | the same filter |
| 8 | `CsrfFilter` | `AccessDeniedHandler` (403), then `/error` → 401 |
| 9 | `HeaderWriterFilter` | every response |

> **Checkpoint #6**
>
> **Question.** `ExceptionTranslationFilter` is number 15 and `AuthorizationFilter` number 16. What would break if their order were reversed?
>
> **Answer.** `ExceptionTranslationFilter` works by catching exceptions thrown *further down* the chain. If it ran after `AuthorizationFilter`, the access-denied exception would not pass through it, nobody would turn it into a 401 or a redirect, and the client would see a 500 error instead.

## Part 4 · Run and Test

Run the application through Swagger UI and Docker, and prove its behaviour with tests.

## 10. Swagger/OpenAPI Guide

### How to start Swagger

1. Start the application: `./mvnw spring-boot:run`.
2. Copy the generated password from the log.
3. Open <http://localhost:8080/swagger-ui.html>.

Swagger UI is itself protected by the default security, so the browser is first redirected to the generated login page.

> *Screenshot placeholder: browser redirected from /swagger-ui.html to the login page*

### How to authenticate

1. Sign in on the login page with `user` and the generated password. The browser now has a session and can load Swagger UI.
2. Click **Authorize**, enter the same user name and password in the *basicAuth (http, Basic)* dialog and confirm. Swagger UI now sends an `Authorization: Basic` header with every request.

> *Screenshot placeholder: Swagger UI "Available authorizations" dialog with basicAuth*

### How to test endpoints

Expand an endpoint, click **Try it out**, then **Execute**. The response code and headers appear below the request.

> *Screenshot placeholder: GET /api/hello executed in Swagger UI with response 200*

### Endpoint reference

| Endpoint | Request | Responses | Notes |
| --- | --- | --- | --- |
| `GET /api/hello` | none | 200 `{"message":"Hello, you are authenticated!"}`; 401 | Requires an authenticated user. |
| `GET /api/public/status` | none | 200 `{"status":"UP"}`; 401 | Named public, still protected. Opened in 01.06. |
| `POST /api/echo` | `{"text":"hi"}` | 200 `{"message":"You said: hi"}`; 401; 403 | Swagger UI sends no CSRF token, so the call is rejected. |

The OpenAPI document is available at [/v3/api-docs](http://localhost:8080/v3/api-docs) (also protected).

## 11. Database and H2 Guide

### Database design

This tutorial has **no database**. The single user lives in memory, inside `InMemoryUserDetailsManager`, and disappears together with its password when the application stops. Therefore there is no ER diagram, no tables, no relationships and no indexes in this step.

That is not an omission; it is one of the reasons the default setup is unsuitable for production. Real applications store users permanently. In this series users move to a database in tutorial 02.07 (JPA Users), where this chapter contains the full ER diagram of `users` and `authorities`.

> **Security considerations for the future user table**
>
> - Store only password *hashes* (BCrypt, Argon2), never plain text. See 01.04.
> - Put a unique index on the user name; user names are looked up on every login.
> - Keep account flags (enabled, locked, expired) next to the user. Module 12 uses them for lockout.

### H2 file database

The series uses an H2 *file* database by default, configured with the URL `jdbc:h2:file:./database/securitydb`. Tutorial 01.01 does **not** use it yet, because there is nothing to store: the only user is held in memory by Spring Boot. This chapter shows how the database will be set up from the first tutorial that persists data, so you recognise it when it appears.

### Configuration (preview)

```properties
# pom.xml: com.h2database:h2 (runtime), spring-boot-starter-data-jpa, flyway-core
spring.datasource.url=jdbc:h2:file:./database/securitydb
spring.datasource.username=sa
spring.datasource.password=
spring.h2.console.enabled=true
spring.h2.console.path=/h2-console
```

### H2 Console

The console is a web UI at `/h2-console`. Under the default security it does not work out of the box, and the reasons are exactly what you learned in this tutorial:

- it is protected, so you must sign in first;
- its forms post without a Spring CSRF token, so `CsrfFilter` rejects them;
- it uses HTML frames, which `X-Frame-Options: DENY` blocks.

Later tutorials open it deliberately for local development only: permit the path, ignore CSRF for it, and allow same-origin frames.

> *Screenshot placeholder: H2 console login screen (from tutorial 02.07 on)*

### Useful queries (from 02.07 on)

```sql
SELECT * FROM users;
SELECT u.username, a.authority FROM users u JOIN authorities a ON a.username = u.username;
SELECT * FROM "flyway_schema_history";
```

### Inspecting data

Because the database is a file under `./database/`, its content survives restarts. Stop the application before opening the file with another tool; H2 allows only one process at a time in file mode.

## 12. Docker Guide

### Dockerfile

```dockerfile
# Build the jar first on your machine:  ./mvnw package
# This image only runs that jar: a JRE, the jar and a non-root user.
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 spring
COPY target/*.jar app.jar
USER spring
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

- **Build first, then the image.** `./mvnw package` compiles, runs the tests and writes the jar to `target/`. The Dockerfile only copies that jar. No Maven wrapper, `pom.xml` or source code goes into the image, and Docker never downloads dependencies.
- **Only the jar in the build context.** `.dockerignore` excludes everything (`*`) and lets one pattern back in (`!target/*.jar`), so sources, docs and the guide never reach Docker.
- **Small runtime image.** The image holds only the JRE and the jar, no JDK or build tools. It is smaller and gives attackers fewer tools.
- **Non-root user.** If the application is ever compromised, the attacker does not get root inside the container.

### .dockerignore

```text
*
!target/*.jar
```

Everything is excluded, then the jar is allowed back in. The build context that Docker receives is a single file.

### docker-compose.yml

```yaml
services:
  app:
    build: .
    image: tutorial-01-01-default-security
    container_name: tutorial-01-01-default-security
    ports:
      - "8080:8080"
```

### Environment variables

This step needs none. Any Spring property can be set as an environment variable using relaxed binding, for example `SPRING_SECURITY_USER_PASSWORD` for `spring.security.user.password`; tutorial 01.03 and module 30 (secrets) use this.

### Running locally

```bash
./mvnw package
docker compose up --build
docker compose logs app | grep "generated security password"
curl -u user:<password> http://localhost:8080/api/hello
docker compose down
```

> **Production note**
>
> The generated password ends up in container logs, which are often shipped to central logging systems and readable by many people. Another reason to replace the default user.

### Verify the container

```bash
curl -i http://localhost:8080/api/hello   # 401: the same answer as row 1 of the matrix
```

## 13. Testing Guide

The project has 14 tests in two classes. Run them with `./mvnw test` (Windows: `mvnw.cmd test`). Each test answers two questions: what are we verifying, and why does it matter.

### Unit tests

This step has no business logic that would deserve an isolated unit test with Mockito: the controller returns constants. Unit tests appear as soon as services contain logic. What matters here is the behaviour of the security filters, which only exists when the application context runs, so all tests are integration tests.

### Integration tests: DefaultSecurityApplicationTests

`@SpringBootTest` starts the complete application context. The tests inspect the beans that Spring Boot created.

```java
@SpringBootTest
class DefaultSecurityApplicationTests {

    @Autowired SecurityProperties securityProperties;
    @Autowired UserDetailsService userDetailsService;

    @Test
    void defaultUserIsStoredInTheUserDetailsService() {
        UserDetails user = userDetailsService.loadUserByUsername("user");
        assertThat(user.getPassword())
            .isEqualTo("{noop}" + securityProperties.getUser().getPassword());
        assertThat(user.getAuthorities()).isEmpty();
    }
}
```

| Test | What it verifies |
| --- | --- |
| `defaultUserIsNamedUser` | The default user name is `user`. |
| `defaultPasswordIsARandomUuid` | The password was generated and is a valid UUID. |
| `defaultUserIsStoredInTheUserDetailsService` | The user is stored with the `{noop}` prefix and has no authorities. |
| `defaultSecurityFilterChainIsCreated` | A `SecurityFilterChain` bean exists and contains filters. |

### Security tests: HelloControllerSecurityTests

`@AutoConfigureMockMvc` creates a `MockMvc` that sends requests through the *real* security filter chain without starting a network server. The generated password is read from the `SecurityProperties` bean, so the tests work with any random password.

```java
@SpringBootTest
@AutoConfigureMockMvc
class HelloControllerSecurityTests {

    @Autowired MockMvc mockMvc;
    @Autowired SecurityProperties securityProperties;

    @Test
    void requestWithGeneratedPasswordSucceeds() throws Exception {
        mockMvc.perform(get("/api/hello")
                .header(HttpHeaders.AUTHORIZATION, basic("user", generatedPassword())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("Hello, you are authenticated!"));
    }

    private static String basic(String username, String password) {
        String credentials = username + ":" + password;
        return "Basic " + Base64.getEncoder()
            .encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }
}
```

| Test | What it verifies |
| --- | --- |
| `requestWithoutCredentialsIsRejectedWith401` | 401 and a `WWW-Authenticate: Basic` header. |
| `requestWithGeneratedPasswordSucceeds` | 200 and the greeting JSON. |
| `requestWithWrongPasswordIsRejectedWith401` | Wrong password → 401. |
| `requestWithUnknownUserIsRejectedWith401` | Unknown user → 401 (same answer as a wrong password: no user enumeration). |
| `endpointNamedPublicIsStillProtected` | `/api/public/status` → 401. |
| `browserRequestIsRedirectedToTheDefaultLoginPage` | `Accept: text/html` → 302 to `/login`. |
| `defaultLoginPageIsGenerated` | `GET /login` → 200 with "Please sign in". |
| `postWithoutCsrfTokenIsRejectedWith403EvenWithValidCredentials` | CSRF rejection → 403 (MockMvc does not perform the `/error` forward). |
| `securityHeadersAreAddedToEveryResponse` | `nosniff`, `DENY` and `no-store` headers. |
| `swaggerUiAndApiDocsAreProtectedToo` | `/v3/api-docs` → 401 without, 200 with credentials. |

### Behaviour matrix coverage

| Row | Test |
| --- | --- |
| 1 | `requestWithoutCredentialsIsRejectedWith401` |
| 2 | `requestWithGeneratedPasswordSucceeds` |
| 3 | `requestWithWrongPasswordIsRejectedWith401` |
| 4 | `requestWithUnknownUserIsRejectedWith401` |
| 5 | `endpointNamedPublicIsStillProtected` |
| 6 | `browserRequestIsRedirectedToTheDefaultLoginPage` |
| 7 | `defaultLoginPageIsGenerated` |
| 8 | `postWithoutCsrfTokenIsRejectedWith403EvenWithValidCredentials` |
| 9 | `securityHeadersAreAddedToEveryResponse` |
| 10 | `swaggerUiAndApiDocsAreProtectedToo` |

Every row of the matrix has exactly one test. The four tests in `DefaultSecurityApplicationTests` check the beans behind the rows: the user, its password and the chain.

### Manual tests with curl and Swagger

The curl commands of Chapter 3 cover every row. Chapter 10 shows the same checks in Swagger UI.

### Manual tests with Postman

Import `postman/collection.json` and `postman/environment.json`, select the environment *Tutorial 01.01 - Local* and paste the generated password into the `password` variable. Every request has test scripts, so the Collection Runner checks all of them in one go.

| # | Request | Expected |
| --- | --- | --- |
| 1 | `GET /api/hello` without credentials | 401 + `WWW-Authenticate: Basic` |
| 2 | `GET /api/hello` with `user` / generated password | 200 + security headers |
| 3 | `GET /api/hello` with a wrong password | 401 |
| 4 | `GET /api/public/status` without credentials | 401 |
| 5 | `POST /api/echo` with credentials, no CSRF token | rejected (401 after the `/error` forward) |
| 6 | `GET /login` | 200, generated login page |
| 7 | `GET /v3/api-docs` with credentials | 200 |

> **Spring Boot 4 imports**
>
> `SecurityProperties` is in `org.springframework.boot.security.autoconfigure` and `AutoConfigureMockMvc` in `org.springframework.boot.webmvc.test.autoconfigure`. Examples written for Spring Boot 3 use older packages and do not compile.

## Part 5 · Produce

What goes wrong in real projects, what changes in production, and how to talk about it in an interview.

## 14. Common Mistakes

### 1 · Running the default configuration in production

> **❌ Wrong approach**
>
> ```bash
# application.properties in production: no security settings at all
```

**Why it happens.** The application "works": everything asks for a login, so it feels secure. **Risk.** One shared user, a plain-text password printed into the log, no roles. Anybody with log access can log in, and nobody can tell who did what.

> **✅ Correct approach**
>
> Define your own users (01.03), hash passwords (01.04) and write your own `SecurityFilterChain` (01.06) before the first deployment.

**Verification.** The startup log contains no `generated security password` line, and a test such as `SpringBootBacksOffTests` (01.03) proves the default user is gone.

### 2 · Storing plain-text passwords

> **❌ Wrong approach**
>
> ```text
User.withUsername("alice").password("{noop}secret")   // copied from the default user
```

**Why it happens.** The default user is stored with `{noop}`, and it is tempting to copy that style. **Risk.** A single leak of the user store, a backup or a memory dump exposes every password, and users reuse passwords elsewhere.

> **✅ Correct approach**
>
> ```text
PasswordEncoderFactories.createDelegatingPasswordEncoder()   // BCrypt by default (01.04)
```

**Verification.** Stored passwords start with `{bcrypt}`; a test asserts that the stored value differs from the raw password.

### 3 · Disabling CSRF to make a POST work

> **❌ Wrong approach**
>
> ```java
http.csrf(csrf -> csrf.disable());
```

**Why it happens.** Row 8 of the matrix is confusing, and disabling CSRF makes the `POST` work at once. **Risk.** Every browser form that uses the session cookie becomes open to cross-site request forgery.

> **✅ Correct approach**
>
> Send the token from browser clients; disable CSRF only for truly stateless APIs that do not use cookies (03.10, module 15).

**Verification.** Row 8 still fails without a token, and succeeds when the token from the login form is sent (Exercise 4).

### 4 · Trusting path names

> **❌ Wrong approach**
>
> ```java
@GetMapping("/public/status")   // "public", so it must be open
```

**Why it happens.** The name says what the team intends, and it is easy to believe the framework reads it. **Risk.** Endpoints meant to be open are closed (health checks fail), or, worse, a rule is later written from the name and opens more than intended.

> **✅ Correct approach**
>
> ```java
.requestMatchers("/api/public/**").permitAll()   // explicit rule, 01.02 and 01.06
```

**Verification.** A test calls the endpoint without a login and expects 200; row 5 of this tutorial's matrix expects 401.

### 5 · HTTP Basic over plain HTTP

> **❌ Wrong approach**
>
> ```bash
curl -u user:secret http://api.example.com/api/hello
```

**Why it happens.** It works locally, and Base64 looks like encryption. **Risk.** The password travels with every request and can be decoded by anybody who sees the traffic (Exercise 3).

> **✅ Correct approach**
>
> Terminate TLS in front of the application and enable HSTS; use Basic only over HTTPS (01.05).

**Verification.** `curl -v` against the production URL shows a TLS handshake, and the response carries `Strict-Transport-Security`.

### 6 · Hard-coding the generated password

> **❌ Wrong approach**
>
> ```text
.header(AUTHORIZATION, basic("user", "8e557245-73e2-4286-969a-ff57fe326336"))
```

**Why it happens.** The password from the log works once, so it is pasted into a test or a script. **Risk.** It changes on every start: the tests fail at random and the script breaks after every deployment.

> **✅ Correct approach**
>
> Read it from the `SecurityProperties` bean, as our tests do, or set a fixed test user with `spring.security.user.*` in test properties.

**Verification.** Run `./mvnw test` twice: the tests pass both times with two different passwords.

### 7 · Thinking Swagger annotations secure the API

> **❌ Wrong approach**
>
> ```java
@SecurityScheme(name = "basicAuth", type = SecuritySchemeType.HTTP, scheme = "basic")
```

**Why it happens.** The annotation has "Security" in its name and adds a lock icon to Swagger UI. **Risk.** Removing the security starter would leave the lock icons in place and the API completely open.

> **✅ Correct approach**
>
> Security is configured in Spring Security; Swagger annotations only describe it.

**Verification.** Remove the starter temporarily: Swagger still shows the locks, but `curl /api/hello` answers 200. Put it back.

## 15. Production Considerations

### Scalability

Form login stores the authentication in the HTTP session, which lives in the memory of one instance. Behind a load balancer, a second instance does not know the session. Options are sticky sessions, Spring Session with JDBC or Redis (module 11), or stateless tokens (modules 03 and 09). HTTP Basic is stateless per request, but the in-memory user store means every instance has a *different* generated password: another reason the default cannot scale.

### Performance

The filter chain itself is cheap. Password checking is the expensive part, and it should be: proper hash functions like BCrypt are slow on purpose. With HTTP Basic the password is verified on every request, so with BCrypt each call pays that cost; this is one reason APIs prefer sessions or tokens.

### Monitoring

Spring Security publishes `AuthenticationSuccessEvent` and `AbstractAuthenticationFailureEvent`s. Count failures per user and per IP to detect brute force attacks (modules 12 and 29). Spring Boot Actuator can expose these as metrics, but actuator endpoints must be secured themselves.

### Logging

Never log passwords, tokens or `Authorization` headers. The default setup breaks this rule by design (the generated password). `TRACE` logging of `org.springframework.security` is a great learning and debugging tool but too verbose and too revealing for production.

### Observability

Spring Security 6+ integrates with Micrometer Observation: filter chain processing, authentication and authorization show up as spans in distributed tracing. Module 29 covers this.

### Security risks of the default setup

- Shared credentials: no accountability, no way to revoke one person's access.
- Secret in logs: anyone with log access can log in.
- No authorization model: every authenticated caller can do everything.
- Swagger and the OpenAPI document are reachable by every authenticated caller.

### Best practices

- Keep the starter, replace every default deliberately and test each replacement.
- Keep CSRF protection for browser sessions; keep the default headers and add a Content Security Policy (module 23).
- Use HTTPS everywhere.
- Disable Swagger in production with `springdoc.api-docs.enabled=false` and `springdoc.swagger-ui.enabled=false`, or protect it with a role.

### Containerization and cloud deployment

The generated password ends up in container logs, which are often shipped to central logging systems and readable by many people. Every new container also gets a new password, so a rolling update changes the password while clients still use the old one. Both are reasons to replace the default user before a container ever leaves a laptop.

### Configuration and secrets

When you set a password with `spring.security.user.password`, inject it from an environment variable (`SPRING_SECURITY_USER_PASSWORD`) or a secret store, never from a committed file. Module 30 covers secrets management.

### Maintenance and upgrades

Defaults change between major versions: Spring Security 6 started securing error dispatches, Spring Security 7 added factor authorities, Spring Boot 4 moved packages. Tests like those of Chapter 13 are what tells you, after an upgrade, which default changed.

## 16. Interview Preparation

### Beginner questions

**1. What happens when you add spring-boot-starter-security to a Spring Boot web application?**

**Short answer:** Every endpoint requires authentication; form login and HTTP Basic are enabled; one user named `user` with a random password is created.

**Detailed explanation:** Spring Boot's auto-configuration registers a default `SecurityFilterChain` and an `InMemoryUserDetailsManager`. Secure by default means you opt out, not in.

**Real-world context:** A legacy service gets the starter during an upgrade; every health check and integration test turns red at once. Knowing this answer saves the afternoon.

**2. Where do you find the default password?**

**Short answer:** In the startup log: "Using generated security password: …".

**Detailed explanation:** `SecurityProperties.User` generates a UUID; `UserDetailsServiceAutoConfiguration` logs it at WARN level because it was generated. It changes on each restart.

**Real-world context:** Support tickets after every restart ("the password stopped working") come from people who copied it from the log.

**3. What is the difference between authentication and authorization?**

**Short answer:** Authentication establishes who you are; authorization decides what you may do.

**Detailed explanation:** In the filter chain, authentication filters (Basic, form login) run before `AuthorizationFilter`. The default authorization rule is simply "must be authenticated".

**Real-world context:** Support triage: a login problem goes to the identity team, a permission problem to whoever owns the roles.

**4. Why does curl get 401 but a browser gets a redirect?**

**Short answer:** Different entry points for different clients.

**Detailed explanation:** A `DelegatingAuthenticationEntryPoint` sends requests that accept HTML to the login page and other requests to the HTTP Basic entry point.

**Real-world context:** A single-page app that receives a 302 to an HTML login page instead of a 401 shows a broken screen. Teams then add `X-Requested-With` or their own entry point.

### Intermediate questions

**5. When does Spring Boot stop creating the default user?**

**Short answer:** When you define a `UserDetailsService`, `AuthenticationManager` or `AuthenticationProvider` bean (or OAuth2/SAML client registrations).

**Detailed explanation:** `UserDetailsServiceAutoConfiguration` is guarded by `@ConditionalOnMissingBean` conditions. Setting `spring.security.user.*` keeps the default user but with your values.

**Real-world context:** A team keeps `spring.security.user.*` in production configuration after adding a user database, and believes a back-door account still exists.

**6. What does {noop} mean in a stored password?**

**Short answer:** No encoding: plain text.

**Detailed explanation:** `DelegatingPasswordEncoder` reads the prefix to pick the algorithm. It allows mixing algorithms and migrating old hashes.

**Real-world context:** Migrating an old system: users with `{sha256}`, `{bcrypt}` and `{noop}` hashes can live side by side while passwords are upgraded at login.

**7. Why is a POST with valid credentials rejected?**

**Short answer:** Missing CSRF token.

**Detailed explanation:** `CsrfFilter` runs before the authentication filters and rejects unsafe methods without a valid token.

**Real-world context:** A team adds a webhook endpoint and is surprised that the partner's `POST` calls fail; the fix is a separate stateless chain, not disabling CSRF everywhere.

**8. Which response headers does Spring Security add by default, and why?**

**Short answer:** `X-Content-Type-Options`, `X-Frame-Options`, cache control headers, `X-XSS-Protection: 0` and HSTS over HTTPS.

**Detailed explanation:** They make the browser block MIME sniffing, clickjacking and caching of sensitive data.

**Real-world context:** Security scanners and penetration tests check these headers first; their absence shows up in every audit report.

### Senior questions

**9. Explain DelegatingFilterProxy and FilterChainProxy.**

**Short answer:** `DelegatingFilterProxy` is a servlet filter that delegates to the Spring bean `springSecurityFilterChain`, a `FilterChainProxy`, which selects the matching `SecurityFilterChain` and runs its filters.

**Detailed explanation:** It bridges the servlet container lifecycle and the Spring container, allows lazy bean lookup, and gives Spring Security one central entry point for clearing the context, firewalling requests and debugging.

**Real-world context:** Debugging "my filter is never called" usually ends in this answer: the filter was registered with Tomcat instead of in the security chain.

**10. Why can a CSRF failure show as 401 on a real server?**

**Short answer:** The 403 is forwarded to `/error`; error dispatches are authorized too, and the forwarded request is anonymous.

**Detailed explanation:** Since Spring Security 6 all dispatcher types are secured. Permit `/error` in your own chain to see the original status.

**Real-world context:** Monitoring shows 401 spikes on a form application. They are CSRF failures on expired sessions, hidden behind the error forward.

**11. In what order do the default filters run, and why does the order matter?**

**Short answer:** Headers → CSRF → logout → form login → login/logout pages → Basic → request cache → anonymous → exception translation → authorization.

**Detailed explanation:** Headers must be written even for rejected requests; CSRF is checked before credentials are processed; anonymous comes after all real authentication; exception translation must wrap authorization to catch its exceptions.

**Real-world context:** A custom filter placed at the wrong position sees no authenticated user, or runs after the request was already refused.

### Architect questions

**12. Is the default configuration fit for production? What would you change first?**

**Short answer:** No. First: a real user store with hashed passwords, an explicit `SecurityFilterChain` with per-endpoint rules, one authentication mechanism per client type, and HTTPS.

**Detailed explanation:** Shared credentials prevent accountability, secrets in logs violate basic hygiene, and the defaults scale badly across instances.

**Real-world context:** Security review before go-live: the reviewer searches the log for "generated security password" first.

**13. How would you secure a system with both a browser UI and machine clients?**

**Short answer:** Two `SecurityFilterChain`s ordered with `@Order` and `securityMatcher`: session + CSRF for the UI, stateless tokens for `/api/**`.

**Detailed explanation:** Each chain has the minimum features its client needs. The default single chain serving both with form login and Basic is a compromise suited only to development. Module 20 covers multiple chains.

**Real-world context:** A company portal with a web UI and a mobile API: two chains, one with sessions and CSRF, one stateless with tokens.

## Part 6 · Practice

Make the knowledge your own: exercises, a summary, where to read more, and what comes next.

## 17. Hands-On Exercises

Each exercise starts from the finished project. Run `./mvnw test` before and after.

#### Exercise 1 · Give the default user a fixed password (Modify)

**Goal.** See which defaults depend on properties.

**Hints.** Add `spring.security.user.name=admin` and `spring.security.user.password=secret` to `application.properties`. Restart and read the log.

**Expected result.** No generated password is logged. `defaultUserIsNamedUser` and `defaultPasswordIsARandomUuid` fail, because the user is no longer `user` with a UUID. Revert afterwards.

#### Exercise 2 · Watch the filters decide (Modify)

**Goal.** Find the filter behind each answer.

**Hints.** Enable `logging.level.org.springframework.security=TRACE`. Call `/api/hello` with and without credentials and follow the log line by line.

**Expected result.** You can name the filter that made the decision for rows 1, 2 and 6 of the matrix (compare with the table at the end of Chapter 9).

#### Exercise 3 · Decode HTTP Basic by hand (Break)

**Goal.** See why Basic needs HTTPS.

**Hints.** Run `curl -v -u user:<password> http://localhost:8080/api/hello`, copy the value after `Authorization: Basic` and decode it with `echo <value> | base64 -d`.

**Expected result.** The output is `user:<password>` in plain text. Anybody who can read the traffic can do the same.

#### Exercise 4 · Send a valid CSRF token (Fix)

**Goal.** Make row 8 succeed the right way.

**Hints.** Log in through the browser, open the developer tools, copy the `_csrf` value from the login form and the `JSESSIONID` cookie. Send `POST /api/echo` with the header `X-CSRF-TOKEN` and the cookie.

**Expected result.** 200 with `You said: hi`. The protection was never in the way of legitimate clients that hold the token.

#### Exercise 5 · Make Spring Boot back off (Extend)

**Goal.** See auto-configuration step aside.

**Hints.** Add a `@Bean UserDetailsService` that returns an `InMemoryUserDetailsManager` with your own user (password `{noop}test`). Restart.

**Expected result.** No generated password in the log; your user can log in, `user` cannot. Write a test that proves it. 01.03 builds on exactly this.

#### Exercise 6 · Predict the entry point (Extend)

**Goal.** Understand how the entry point is chosen.

**Hints.** Write a test that sends `Accept: text/html` together with `X-Requested-With: XMLHttpRequest`. Predict 401 or 302 first, then check Chapter 9, "How the entry point is chosen".

**Expected result.** 401: requests marked as JavaScript calls get the Basic entry point even when they accept HTML, so a single-page app is not sent to an HTML page.

#### Exercise 7 · Open the error page (Fix)

**Goal.** See the original CSRF status.

**Hints.** Look ahead to 01.02: it permits `/error`. Without writing a security configuration yet, compare the curl result of row 8 with the MockMvc test result.

**Expected result.** You can explain why the server says 401 and the test says 403, and you know which line in 01.02 makes both say 403.

## 18. Summary

### Back to the bookshop

On Friday the contractor's script got `200 OK` everywhere. After one line in `pom.xml` it gets 401 everywhere, browsers get a login page, a `POST` needs a token, and every answer carries protective headers. Alice wrote no security code. Bob's question, "what would have happened?", now has an answer, and so does the next one: "what exactly protects us?"

### What was learned

Adding `spring-boot-starter-security` turns an open application into a protected one. Spring Boot creates a filter chain that requires authentication for every request, a user named `user` with a generated password, a login and logout page, HTTP Basic support, CSRF protection and security headers. You saw each of these behaviours with curl, in the browser, in Swagger UI and in automated tests.

### Key takeaways

- Spring Boot security is **secure by default** and **backs off** when you define your own beans.
- Every request passes an ordered chain of filters before reaching a controller.
- The same URL answers 401, 302 or 200 depending on credentials and client type.
- CSRF is checked before authentication; on a real server the rejection surfaces as 401.
- The default configuration is a development aid, never a production setup.

### Important classes

`SecurityFilterChain`, `FilterChainProxy`, `DelegatingFilterProxy`, `InMemoryUserDetailsManager`, `SecurityProperties`, `BasicAuthenticationFilter`, `CsrfFilter`, `ExceptionTranslationFilter`, `AuthorizationFilter`, `ProviderManager`, `DaoAuthenticationProvider`, `SecurityContextHolder`.

### Important annotations

`@SpringBootApplication`, `@RestController`, `@RequestMapping`, `@GetMapping`, `@PostMapping`, `@RequestBody`, `@Configuration`, `@OpenAPIDefinition`, `@SecurityScheme`, `@SpringBootTest`, `@AutoConfigureMockMvc`.

### Important design patterns

- **Chain of Responsibility**: each security filter handles one concern and passes the request on.
- **Proxy / Delegate**: `DelegatingFilterProxy` and `DelegatingPasswordEncoder` forward to the real implementation.
- **Strategy**: entry points, password encoders and authentication providers are interchangeable strategies.
- **Convention over configuration**: auto-configuration with conditional back-off.

## 19. Further Reading

### Official Spring documentation

- Spring Security reference, Servlet architecture: [docs.spring.io/spring-security/reference/servlet/architecture.html](https://docs.spring.io/spring-security/reference/servlet/architecture.html)
- Spring Security reference, Getting started with Spring Boot: [docs.spring.io/spring-security/reference/servlet/getting-started.html](https://docs.spring.io/spring-security/reference/servlet/getting-started.html)
- Spring Security reference, Authentication architecture: [docs.spring.io/spring-security/reference/servlet/authentication/architecture.html](https://docs.spring.io/spring-security/reference/servlet/authentication/architecture.html)
- Spring Boot reference, Spring Security: [docs.spring.io/spring-boot/reference/web/spring-security.html](https://docs.spring.io/spring-boot/reference/web/spring-security.html)
- springdoc-openapi: [springdoc.org](https://springdoc.org/)

### OWASP references

- OWASP Authentication Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html)
- OWASP Cross-Site Request Forgery Prevention Cheat Sheet: [cheatsheetseries.owasp.org/…/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html)
- OWASP HTTP Headers Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/HTTP_Headers_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/HTTP_Headers_Cheat_Sheet.html)

### RFC references

- RFC 7617 - The 'Basic' HTTP Authentication Scheme
- RFC 9110 - HTTP Semantics (status codes 401 and 403, `WWW-Authenticate`)
- RFC 6797 - HTTP Strict Transport Security
- RFC 7034 - HTTP Header Field X-Frame-Options

### In this series

01.03 InMemoryUserDetailsManager · 01.04 PasswordEncoder · 01.05 HTTP Basic · 01.06 SecurityFilterChain · 01.12 AuthenticationEntryPoint · 01.14 Testing Secured Endpoints · 02.12 CSRF in Form Login · 15 CSRF Protection · 20 Spring Security Internals · 23 Security Headers

## 20. Next Tutorial

### 01.02 Authentication vs Authorization

In this tutorial Spring Boot answered the first question of security, *who are you?*, with one generated user, and gave a trivial answer to the second one: every authenticated user may do everything.

Tutorial 01.02 separates the two questions. You will see where authentication happens in the filter chain and where authorization happens, why the answer for a failed authentication is 401 and for a failed authorization is 403, and why an application almost always needs more than "authenticated or not". It prepares the ground for in-memory users with roles (01.03), password encoding (01.04) and your own `SecurityFilterChain` (01.06).

```mermaid
flowchart TB
    A["01.01 Default Security"] --> B["01.02 Authentication vs Authorization"] --> C["01.03 InMemoryUserDetailsManager"] --> D["01.04 PasswordEncoder"] --> E["01.05 HTTP Basic"] --> F["01.06 SecurityFilterChain"]
    style A fill:#5fa035,color:#fff
```

*Figure 20.1 - The road ahead in module 01.*

> **A problem this project cannot handle yet**
>
> Bob wants to read the sales report; Alice, from support, must not. With the defaults there is one shared user and one rule: logged in or not. The application cannot tell Alice from Bob, and even if it could, it has no way to say "logged in, but not allowed". That is the second question of security, and the topic of 01.02.

## Appendix A: Annotation Reference

Every annotation used in this tutorial. No Spring Security annotation is used, which is itself the lesson.

#### @SpringBootApplication

- **Purpose:** Combines `@SpringBootConfiguration`, `@EnableAutoConfiguration` and `@ComponentScan`.
- **Lifecycle:** Processed once at startup; auto-configuration (including security) runs after your own beans are registered so it can back off.
- **Example:** `DefaultSecurityApplication`.
- **Common mistake:** Placing it in a sub-package so that controllers in sibling packages are not scanned.
- **Related:** `@EnableAutoConfiguration`, `@ComponentScan`.

#### @Configuration

- **Purpose:** Marks a class that contributes bean definitions or configuration metadata.
- **Lifecycle:** Parsed at startup; proxied so that `@Bean` methods return singletons.
- **Example:** `OpenApiConfig`.
- **Common mistake:** Forgetting it on a class with `@Bean` methods, which then run in "lite" mode.
- **Related:** `@Bean`, `@EnableWebSecurity` (01.06).

#### @RestController

- **Purpose:** `@Controller` + `@ResponseBody`: return values are written to the response body (JSON).
- **Lifecycle:** Singleton bean; methods invoked by `DispatcherServlet` after the security filters.
- **Example:** `HelloController`.
- **Common mistake:** Assuming a controller can protect itself without security configuration.
- **Related:** `@Controller`, `@ResponseBody`.

#### @RequestMapping

- **Purpose:** Maps a URL prefix (on a class) or a URL and method (on a method).
- **Lifecycle:** Registered at startup in `RequestMappingHandlerMapping`.
- **Example:** `@RequestMapping("/api")`.
- **Common mistake:** Securing `/api/**` in one place and mapping under `/API` elsewhere.
- **Related:** `@GetMapping`, `@PostMapping`.

#### @GetMapping / @PostMapping

- **Purpose:** Shortcuts for `@RequestMapping(method = GET/POST)`.
- **Lifecycle:** As above.
- **Example:** `@GetMapping("/hello")`, `@PostMapping("/echo")`.
- **Common mistake:** Changing state in a GET handler: CSRF protection only covers unsafe methods.
- **Related:** `@PutMapping`, `@DeleteMapping`, `@PatchMapping`.

#### @RequestBody

- **Purpose:** Reads the request body into a parameter with an `HttpMessageConverter` (Jackson).
- **Lifecycle:** Per request.
- **Example:** `echo(@RequestBody EchoRequest request)`.
- **Common mistake:** Missing `Content-Type: application/json` → 415.
- **Related:** `@Valid`, `@ResponseBody`.

#### @OpenAPIDefinition

- **Purpose:** Global OpenAPI metadata: info, servers, security requirements.
- **Lifecycle:** Read by springdoc when the document is first built.
- **Example:** On `OpenApiConfig`.
- **Common mistake:** Declaring it twice in different classes.
- **Related:** `@Info`, `@SecurityRequirement`.

#### @Info

- **Purpose:** Title, version and description of the API.
- **Lifecycle:** As above.
- **Example:** `@Info(title = "Tutorial 01.01 - Default Security", version = "1.0")`.
- **Common mistake:** None of significance.
- **Related:** `@Contact`, `@License`.

#### @SecurityScheme

- **Purpose:** Declares an authentication scheme in the OpenAPI document.
- **Lifecycle:** As above.
- **Example:** `@SecurityScheme(name = "basicAuth", type = HTTP, scheme = "basic")`.
- **Common mistake:** Believing it secures endpoints. It only documents them.
- **Related:** `@SecurityRequirement`.

#### @SecurityRequirement

- **Purpose:** States that operations need a declared scheme; Swagger UI then sends its credentials.
- **Lifecycle:** As above.
- **Example:** `security = @SecurityRequirement(name = "basicAuth")`.
- **Common mistake:** Misspelling the scheme name; the constant `BASIC_AUTH` prevents it.
- **Related:** `@SecurityScheme`.

#### @Tag, @Operation, @ApiResponse

- **Purpose:** Group endpoints, describe them and document their status codes.
- **Lifecycle:** As above.
- **Example:** `@ApiResponse(responseCode = "401", description = "No or wrong credentials")`.
- **Common mistake:** Documenting only 200 and hiding 401/403 from API consumers.
- **Related:** `@Parameter`, `@Schema`.

#### @SpringBootTest

- **Purpose:** Starts the full application context for a test.
- **Lifecycle:** Context cached and reused across test classes with the same configuration.
- **Example:** Both test classes.
- **Common mistake:** Using it for every small test; slices like `@WebMvcTest` are faster where they suffice.
- **Related:** `@WebMvcTest`, `@AutoConfigureMockMvc`.

#### @AutoConfigureMockMvc

- **Purpose:** Creates a `MockMvc` bean wired with the application's filters, including `springSecurityFilterChain`.
- **Lifecycle:** Per test context.
- **Example:** `HelloControllerSecurityTests`.
- **Common mistake:** Using the Spring Boot 3 package; in Boot 4 it is `org.springframework.boot.webmvc.test.autoconfigure`.
- **Related:** `@SpringBootTest`.

#### @Autowired, @Test

- **Purpose:** Inject beans into test fields; mark a JUnit 5 test method.
- **Lifecycle:** Injection happens once per test instance; each `@Test` runs in a new instance.
- **Common mistake:** Importing `org.junit.Test` (JUnit 4) instead of `org.junit.jupiter.api.Test`.
- **Related:** `@BeforeEach`, `@MockitoBean`.

## Appendix B: Class Reference

#### SecurityFilterChain

- **Purpose:** An ordered list of filters plus a matcher that says which requests it handles.
- **Methods:** `matches(HttpServletRequest)`, `getFilters()`.
- **Relationships:** Held by `FilterChainProxy`; built with `HttpSecurity`.
- **Usage:** Boot registers one default; you replace it in 01.06.
- **Example:** `securityFilterChain.getFilters()` in `DefaultSecurityApplicationTests`.

#### FilterChainProxy

- **Purpose:** The `springSecurityFilterChain` bean; runs the first matching chain.
- **Methods:** `doFilter(...)`, `getFilterChains()`.
- **Relationships:** Called by `DelegatingFilterProxy`; contains `SecurityFilterChain`s; applies the `HttpFirewall`.
- **Usage:** Rarely touched directly; useful for debugging.

#### DelegatingFilterProxy

- **Purpose:** Servlet filter that delegates to a Spring bean.
- **Methods:** `doFilter(...)`, `initDelegate(...)`.
- **Relationships:** Registered in Tomcat by `SecurityFilterAutoConfiguration` through `DelegatingFilterProxyRegistrationBean`.
- **Usage:** Automatic in Spring Boot.

#### SecurityProperties

- **Purpose:** Binds `spring.security.*`.
- **Methods:** `getUser().getName()`, `getUser().getPassword()`, `getUser().isPasswordGenerated()`, `getUser().getRoles()`, `getFilter().getOrder()`.
- **Relationships:** Read by `UserDetailsServiceAutoConfiguration`.
- **Usage:** Our tests read the generated password from it.
- **Package (Boot 4):** `org.springframework.boot.security.autoconfigure`.

#### UserDetailsService / InMemoryUserDetailsManager

- **Purpose:** Load users by name; the in-memory implementation also creates, updates and deletes users.
- **Methods:** `loadUserByUsername(String)`, `createUser(UserDetails)`, `userExists(String)`, `changePassword(...)`.
- **Relationships:** Used by `DaoAuthenticationProvider`.
- **Usage:** Created by Boot here; by you in 01.03.
- **Example:** `userDetailsService.loadUserByUsername("user")`.

#### UserDetails

- **Purpose:** Read-only view of a user for Spring Security.
- **Methods:** `getUsername()`, `getPassword()`, `getAuthorities()`, `isEnabled()`, `isAccountNonLocked()`, `isAccountNonExpired()`, `isCredentialsNonExpired()`.
- **Relationships:** Returned by `UserDetailsService`; becomes the principal of the `Authentication`.
- **Usage:** Built with `User.withUsername(...)` from 01.03 on.

#### Authentication / SecurityContextHolder

- **Purpose:** Represents the caller; holds it for the current thread.
- **Methods:** `getPrincipal()`, `getAuthorities()`, `isAuthenticated()`; `SecurityContextHolder.getContext().getAuthentication()`.
- **Relationships:** Written by authentication filters, read by `AuthorizationFilter` and your code.
- **Usage:** Tutorials 01.09 and 01.10.

#### ProviderManager / DaoAuthenticationProvider

- **Purpose:** The default `AuthenticationManager` and the provider that authenticates with a `UserDetailsService` and a `PasswordEncoder`.
- **Methods:** `authenticate(Authentication)`, `supports(Class)`.
- **Relationships:** Called by `BasicAuthenticationFilter` and `UsernamePasswordAuthenticationFilter`.
- **Usage:** Tutorials 01.07 and 01.08.

#### BasicAuthenticationFilter

- **Purpose:** Authenticates `Authorization: Basic` requests.
- **Methods:** `doFilterInternal(...)`.
- **Relationships:** Uses `BasicAuthenticationConverter`, the `AuthenticationManager` and the Basic entry point on failure.
- **Usage:** Enabled by `httpBasic()`.

#### CsrfFilter

- **Purpose:** Issues and checks CSRF tokens.
- **Methods:** `doFilterInternal(...)`.
- **Relationships:** Uses a `CsrfTokenRepository` (session by default) and the `AccessDeniedHandler`.
- **Usage:** On by default; configured with `http.csrf(...)`.

#### ExceptionTranslationFilter

- **Purpose:** Converts security exceptions into HTTP responses.
- **Methods:** `doFilter(...)`, `sendStartAuthentication(...)`.
- **Relationships:** Uses the `AuthenticationEntryPoint`, `AccessDeniedHandler` and `RequestCache`.
- **Usage:** Customised in 01.12 and 01.13.

#### AuthorizationFilter

- **Purpose:** Last filter: decides whether the request may proceed.
- **Methods:** `doFilter(...)`.
- **Relationships:** Delegates to an `AuthorizationManager` built from `authorizeHttpRequests`.
- **Usage:** Default rule: `anyRequest().authenticated()`.

#### MockMvc

- **Purpose:** Performs requests against the application without a network server.
- **Methods:** `perform(RequestBuilder)`, then `andExpect(...)`.
- **Relationships:** Runs the full filter chain when created by `@AutoConfigureMockMvc`; does not perform servlet error forwards.
- **Usage:** All security tests of this tutorial.
