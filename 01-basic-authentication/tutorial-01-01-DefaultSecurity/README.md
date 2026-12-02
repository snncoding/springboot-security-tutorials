# 01.01 - Default Security

**Spring Security From Beginner To Architect** · Module 01 Basic Authentication · Step 1 of 15

What Spring Security does to a Spring Boot application before you write a single line of security code.

| Material | Where |
|---|---|
| Full guide (PDF) | [pdf/tutorial-01-01-guide.pdf](pdf/tutorial-01-01-guide.pdf) |
| Full guide (PDF, Turkish) | [pdf/tutorial-01-01-guide-tr.pdf](pdf/tutorial-01-01-guide-tr.pdf) |
| Postman | [postman/collection.json](postman/collection.json), [postman/environment.json](postman/environment.json) |
| Extra docs | [docs/](docs/) |

Quick start:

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

Every web application answers requests. Without protection, it answers *anybody*: a customer, a competitor, a search engine crawler, or a script that tries thousands of URLs per second. Before an application can decide *what* a caller may do, it must first know *who* the caller is. This is the job of **authentication**.

Writing authentication by hand is surprisingly hard. You need to read credentials from the request, compare passwords safely, remember the user between requests, reject callers who are not logged in, protect forms against cross-site request forgery, add the right response headers, and do all of this for every single URL without forgetting one. A single forgotten endpoint is enough for a data leak.

### Why this solution was created

Spring Security is the standard security framework of the Spring ecosystem. It sits in front of your application as a chain of servlet filters and handles authentication, authorization and protection against common attacks. Spring Boot adds one more idea on top: **secure by default**. As soon as Spring Security is on the classpath, Spring Boot switches it on with safe defaults. You do not opt in to security; you opt out of specific parts of it.

This tutorial explores exactly those defaults. We write a tiny REST API, add one dependency and nothing else, and then study what changed. Everything you will configure in later tutorials (users, password encoders, filter chains, entry points) already exists here in its default form. Understanding the defaults first makes every later customisation easier, because you will know what you are replacing.

### Real world business examples

- **Internal admin tool.** A team builds a small Spring Boot tool to view orders. A developer adds Spring Security to "do it later". From that moment the tool is no longer open on the company network, even before anyone writes a login page.
- **Prototype for a client demo.** A startup shows a prototype to an investor over the internet. The generated password gives quick protection for the demo day, while the real user management is still being built.
- **Upgrading a legacy service.** A team adds Spring Security to an existing service and suddenly every integration test fails with 401. Knowing the defaults explains the failures in minutes instead of hours.

### Common use cases for the default configuration

- Learning and experimenting with Spring Security.
- Local development, before real users and roles exist.
- Short-lived prototypes and demos that must not be completely open.
- A starting point from which you replace one default after another.

### When NOT to use it

> **Never in production**
>
> The default setup has one shared user, a password that is printed into the log, stored in plain text and changed on every restart. It has no roles, no public endpoints and both form login and HTTP Basic switched on. Spring Boot itself warns about this at startup: the generated password *"is for development use only"*.

Also avoid it for any service with more than one kind of user, any service behind an API gateway that already authenticates callers, and any stateless token-based API (JWT, OAuth2). All of these need their own configuration, which this series builds step by step.

## 2. Learning Objectives

After completing this tutorial you will understand:

1. **Auto-configuration of security.** What Spring Boot creates when `spring-boot-starter-security` is on the classpath, and which auto-configuration classes are responsible.
2. **The default user.** Where the user `user` and its generated password come from, how the password is stored (`{noop}`) and why it changes on every restart.
3. **Authentication with HTTP Basic.** How a client sends credentials in the `Authorization` header and how the server answers with `200` or `401`.
4. **Entry points.** Why a browser is redirected to `/login` while `curl` receives `401` for the same URL.
5. **The generated login page.** Which filters produce `/login` and `/logout` without any HTML in the project.
6. **CSRF protection.** Why a `POST` with valid credentials is rejected, and why a real server shows `401` where a MockMvc test shows `403`.
7. **Security headers.** Which headers are added to every response and what each one prevents.
8. **The filter chain.** The 16 default filters, their order and the role of the most important ones.
9. **Testing secured endpoints.** How to test all of the above with MockMvc and a hand-built HTTP Basic header.
10. **Production readiness.** Why the default configuration must be replaced before going live, and what replaces it in later tutorials.

## 3. Key Concepts

This chapter explains every concept used in the tutorial. None of them is assumed; read them in order, because later concepts build on earlier ones.

### Authentication

**Authentication** answers the question *"who are you?"*. The caller presents something that proves its identity (usually a user name and password) and the server checks it. If the check succeeds, the caller is *authenticated*. In this tutorial the only identity that exists is the user `user`.

### Authorization

**Authorization** answers the question *"what may you do?"*. It happens after authentication. The default rule of Spring Boot is the simplest possible authorization rule: *any authenticated user may do anything; anonymous users may do nothing*. Tutorial 01.02 contrasts the two concepts in detail.

### Principal

The **principal** is the authenticated identity itself, for example the user `user`. In Spring Security the principal is usually a `UserDetails` object that carries the user name, the (encoded) password, the account flags and the granted authorities.

### Credentials

**Credentials** are the secret the caller uses to prove its identity: here, the generated password. After a successful login Spring Security erases the credentials from the `Authentication` object so that the password does not stay in memory longer than needed.

### Authentication object

`Authentication` is the Spring Security interface that represents a login attempt *and* its result. Before authentication it holds the raw user name and password (`UsernamePasswordAuthenticationToken`, not yet authenticated). After authentication it holds the principal, the authorities and the flag `isAuthenticated() == true`. An anonymous caller is represented by an `AnonymousAuthenticationToken`.

### Security Context

The **SecurityContext** holds the `Authentication` of the current request. It is stored in the `SecurityContextHolder`, which by default uses a `ThreadLocal`, so any code running on the request thread can ask "who is calling?". Tutorial 01.09 explores this in depth.

### UserDetailsService

A `UserDetailsService` loads a user by name. It has exactly one method: `loadUserByUsername(String)`. Spring Boot creates an `InMemoryUserDetailsManager` that knows one user. Later tutorials replace it with in-memory users of your own (01.03) and with a database (02.07).

### Password storage format

Spring Security stores passwords in the form `{id}encodedPassword`. The prefix names the algorithm, for example `{bcrypt}`. The generated password is stored as `{noop}<uuid>`, where `noop` means *no operation*: plain text. This is acceptable for a throw-away development password and nothing else. Tutorial 01.04 covers `PasswordEncoder`.

### Security Filter Chain

A **servlet filter** is code that runs before (and after) a request reaches your controller. A **SecurityFilterChain** is an ordered list of such filters, each with one responsibility: write headers, check CSRF tokens, read HTTP Basic credentials, reject unauthenticated callers, and so on. Spring Boot registers one default chain that matches every request.

### DelegatingFilterProxy and FilterChainProxy

The servlet container (Tomcat) knows nothing about Spring beans. `DelegatingFilterProxy` is a plain servlet filter registered in Tomcat that forwards every request to the Spring bean named `springSecurityFilterChain`. That bean is a `FilterChainProxy`, which picks the matching `SecurityFilterChain` and runs its filters.

### Form login

Form login is the classic HTML login: a page with a user name and password field that posts to `/login`. On success the server stores the authentication in the HTTP session and the browser keeps a `JSESSIONID` cookie. Spring Security generates the page itself when you have not provided one. Module 02 is dedicated to form login.

### HTTP Basic

HTTP Basic is the simplest HTTP authentication scheme (RFC 7617). The client sends `Authorization: Basic base64(username:password)` with every request. Base64 is *encoding*, not encryption: anybody who sees the header can decode the password. HTTP Basic is therefore only acceptable over HTTPS. Tutorial 01.05 explains it in detail.

### Authentication entry point

When an anonymous caller requests a protected resource, Spring Security asks an `AuthenticationEntryPoint` to *start* authentication. The form login entry point redirects to `/login`; the HTTP Basic entry point answers `401` with a `WWW-Authenticate: Basic` header. With both enabled, Spring Security chooses one per request. Tutorial 01.12 shows how to write your own.

### CSRF

**Cross-site request forgery** tricks a logged-in browser into sending a state-changing request (for example a money transfer) from a malicious page. Because the browser sends session cookies automatically, the server cannot tell the forged request apart from a real one. Spring Security defends against this with a secret **CSRF token** that must accompany every `POST`, `PUT`, `PATCH` and `DELETE`. It is enabled by default. Tutorial 02.12 and module 15 cover it fully.

### Security headers

Some attacks are prevented by the browser itself, if the server sends the right response headers. Spring Security adds a safe set by default: `X-Content-Type-Options`, `X-Frame-Options`, `Cache-Control`, `X-XSS-Protection` and, over HTTPS, `Strict-Transport-Security`. Module 23 is about headers.

### Auto-configuration

Spring Boot **auto-configuration** creates beans for you based on what is on the classpath and what you have already defined. Every default in this tutorial is created by an auto-configuration class that *backs off* as soon as you define the same kind of bean yourself. That is the key to customising Spring Security: you replace a default by declaring your own bean.

## 4. Project Overview

The finished project is a Spring Boot 4.2 application with three REST endpoints, Swagger UI and the default security. It runs on Java 21 and is built with the Maven wrapper.

| Endpoint | Purpose | Result without credentials | Result with credentials |
| --- | --- | --- | --- |
| `GET /api/hello` | Greeting | 401 (API) / 302 to `/login` (browser) | 200 |
| `GET /api/public/status` | Status, *meant* to be public | 401: still protected | 200 |
| `POST /api/echo` | Echoes posted text | 401 | rejected: no CSRF token |
| `GET /login`, `/logout` | Generated pages | 200 | 200 |
| `/swagger-ui.html`, `/v3/api-docs` | API documentation | 401 / 302 | 200 |

### Architecture diagram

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

*Figure 4.1 - Architecture. Every request passes the security filters before it reaches Spring MVC.*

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

*Figure 4.2 - Components. Blue: Spring Boot auto-configuration. Green: Spring Security beans it creates. Orange: the only code we wrote.*

### Request flow diagram

```mermaid
flowchart TD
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

*Figure 4.3 - Request flow. The same URL produces four different outcomes.*

### Security flow diagram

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

*Figure 4.4 - Security flow through the filters that matter in this tutorial.*

### Sequence diagram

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

*Figure 4.5 - Successful HTTP Basic request.*

## 5. Folder Structure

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
├── pdf/tutorial-01-01-guide.pdf    this guide (English)
├── pdf/tutorial-01-01-guide-tr.pdf this guide (Turkish)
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
| `docs`, `postman`, `pdf` | Learning material. Not part of the application. |

> **Notice what is missing**
>
> There is no `security` package, no `SecurityConfig` class, no `spring.security.*` property and no database. This is deliberate: everything you see in this tutorial is Spring Boot's default.

## 6. Step-by-Step Implementation

We build the project in ten small steps. After each step you can run the application and observe the result. The first two steps produce an *unprotected* application on purpose, so that you can see the difference that step 3 makes.

### Step 1 · Create the project

**Goal**

A runnable, empty Spring Boot 4.2 project with the Maven wrapper.

**Expected outcome**

`./mvnw spring-boot:run` starts Tomcat on port 8080.

**Files created**

`pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`, `DefaultSecurityApplication.java`, `application.properties`.

**Code changes**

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

**Why it is needed**

The parent POM manages the versions of every Spring dependency, so we never write a version for a Spring Boot starter. In Spring Boot 4 the web starter is called `spring-boot-starter-webmvc` and each starter has a matching `-test` starter. The Maven wrapper downloads the right Maven version on first use, so learners do not need Maven installed.

**Common mistakes**

- Choosing Java 17 in the generator: Spring Boot 4 still runs on 17, but this series uses Java 21 language features.
- Adding a `<version>` to Spring Boot starters. It overrides the managed version and can cause incompatible combinations.

### Step 2 · Write a controller without security

**Goal**

Three endpoints that we will later watch Spring Security protect.

**Expected outcome**

`curl localhost:8080/api/hello` answers `200` without any credentials. The application is completely open.

**Files created**

`web/HelloController.java`, `web/dto/GreetingResponse.java`, `web/dto/StatusResponse.java`, `web/dto/EchoRequest.java`.

**Code changes**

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

**Why it is needed**

Each endpoint demonstrates one behaviour of the default security: `/api/hello` shows authentication, `/api/public/status` shows that a path name does not make an endpoint public, and `POST /api/echo` shows CSRF protection.

Run it now and confirm that everything answers `200`. Remember this moment: it is the last time the application is open.

```bash
curl -i http://localhost:8080/api/hello
HTTP/1.1 200
{"message":"Hello, you are authenticated!"}
```

**Common mistakes**

- Using `@Controller` instead of `@RestController`: the return value is then treated as a view name, not as JSON.

### Step 3 · Add spring-boot-starter-security

**Goal**

Secure the whole application with one dependency.

**Expected outcome**

Every endpoint now requires authentication.

**Files changed**

`pom.xml`

**Code changes**

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
```

**What the dependency provides**

- `spring-security-core`: `Authentication`, `AuthenticationManager`, `UserDetails`, `UserDetailsService`, `PasswordEncoder`, `SecurityContextHolder`.
- `spring-security-config`: the `HttpSecurity` DSL and `@EnableWebSecurity`.
- `spring-security-web`: all servlet filters, `FilterChainProxy`, `SecurityFilterChain`, entry points, CSRF and header support.
- `spring-boot-security`: Spring Boot's security auto-configuration, including `SecurityProperties` (in Boot 4 in the package `org.springframework.boot.security.autoconfigure`).

**Auto-configuration effects**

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

**Common mistakes**

- Adding the dependency to an existing application and being surprised that every call, including health checks and integration tests, now returns `401`.
- Adding `spring-security-core` alone: without the starter there is no auto-configuration and nothing is protected.

### Step 4 · Start the application and read the log

**Goal**

Find the generated password.

**Expected outcome**

A log line with a random UUID password.

```bash
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run

WARN ... UserDetailsServiceAutoConfiguration :

Using generated security password: 8e557245-73e2-4286-969a-ff57fe326336

This generated password is for development use only. Your security configuration
must be updated before running your application in production.

INFO ... Global AuthenticationManager configured with UserDetailsService bean
         with name inMemoryUserDetailsManager
```

**Why it happens**

`SecurityProperties.User` holds the name `user` and a password created with `UUID.randomUUID()`. Because the password was generated (not set by you), `UserDetailsServiceAutoConfiguration` logs it at `WARN` level and stores it as `{noop}<uuid>` in the in-memory user store.

The `application.properties` file sets only the application name and the Swagger paths. It contains no `spring.security.*` property on purpose:

```properties
spring.application.name=tutorial-01-01-default-security
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.api-docs.path=/v3/api-docs
#logging.level.org.springframework.security=TRACE
```

**Common mistakes**

- Reusing yesterday's password: a new one is generated on every start.
- Searching the log at `INFO` filters: the line is logged at `WARN`.

### Step 5 · Call the API with and without credentials

**Goal**

See authentication succeed and fail.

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

**Step-by-step explanation**

1. `curl -u` sends `Authorization: Basic dXNlcjo4ZTU1...`, the Base64 of `user:password`.
2. `BasicAuthenticationFilter` decodes it and asks the `AuthenticationManager` to authenticate.
3. The manager loads the user from `InMemoryUserDetailsManager` and compares passwords with the `{noop}` encoder.
4. On success the `Authentication` is stored in the `SecurityContextHolder` and the request continues to the controller.
5. Without the header, `AnonymousAuthenticationFilter` sets an anonymous identity, `AuthorizationFilter` denies it, and `ExceptionTranslationFilter` calls the HTTP Basic entry point, which answers `401`.

> **Why is /api/public/status protected?**
>
> Spring Security does not read path names. The default rule is `anyRequest().authenticated()`: every request, whatever its path. Opening specific paths is a decision you make in your own `SecurityFilterChain` (tutorial 01.06).

### Step 6 · Open the API in a browser

**Goal**

See the generated login page.

**Expected outcome**

Opening `http://localhost:8080/api/hello` in a browser redirects to `/login`. After signing in you are sent back to `/api/hello`.

```bash
curl -i -H "Accept: text/html" http://localhost:8080/api/hello
HTTP/1.1 302
Location: http://localhost:8080/login
```

> *Screenshot placeholder: the generated "Please sign in" page at /login*

**Step-by-step explanation**

1. The browser sends `Accept: text/html`.
2. `ExceptionTranslationFilter` stores the original request in the session (`HttpSessionRequestCache`) and calls the entry point.
3. The entry point is a `DelegatingAuthenticationEntryPoint`. For requests that accept HTML it uses the form login entry point and redirects to `/login`.
4. `DefaultLoginPageGeneratingFilter` answers `GET /login` with a generated HTML page that already contains a hidden CSRF token field.
5. The form posts to `/login`; `UsernamePasswordAuthenticationFilter` authenticates, saves the result in the HTTP session and redirects back to the saved request.
6. `GET /logout` shows a generated confirmation page (`DefaultLogoutPageGeneratingFilter`); `POST /logout` logs out (`LogoutFilter`).

### Step 7 · Send a POST request

**Goal**

Meet CSRF protection.

```bash
curl -i -u user:<password> -H "Content-Type: application/json" \
     -d '{"text":"hi"}' http://localhost:8080/api/echo
HTTP/1.1 401
```

**Why it happens**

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

*Figure 6.1 - Why a CSRF rejection reaches the client as 401.*

**Common mistakes**

- Calling `csrf().disable()` just to make a POST work. For browser applications that use cookies this removes a real protection. Learn when it is safe first (03.10, module 15).

### Step 8 · Inspect the security headers

**Goal**

Recognise the default response headers.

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

### Step 9 · Document the API with Swagger

**Goal**

Make Swagger UI able to call the protected API.

**Files created**

`config/OpenApiConfig.java`; Swagger annotations on `HelloController`.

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

**Why it is needed**

Swagger UI does not know that the API uses HTTP Basic. `@SecurityScheme` declares the scheme, and the global `@SecurityRequirement` tells Swagger UI to send it with every request. This adds the **Authorize** button.

> **Documentation only**
>
> These annotations describe security to Swagger. They do not secure, open or change anything in Spring Security.

### Step 10 · Prove everything with tests

**Goal**

Turn every observation of this chapter into an automated test.

**Files created**

`DefaultSecurityApplicationTests.java`, `web/HelloControllerSecurityTests.java`.

```bash
./mvnw test

Tests run: 4,  Failures: 0 -- in DefaultSecurityApplicationTests
Tests run: 10, Failures: 0 -- in HelloControllerSecurityTests
```

Chapter 13 explains each test. The tests deliberately build the `Authorization` header by hand instead of using the helpers from `spring-security-test`, so that you see exactly what travels over the wire. Those helpers are introduced in tutorial 01.14.

## 7. Source Code Deep Dive

### DefaultSecurityApplication.java

**Purpose.** Entry point of the application.

**Responsibilities.** Starts Spring Boot, which scans the package `com.snncoding.security.defaultsecurity` and runs all auto-configurations.

**Lifecycle.** `main` runs once. `SpringApplication.run` creates the application context, starts Tomcat and returns when the application is ready.

**Relationships.** Indirectly causes the creation of every security bean through `@SpringBootApplication` → `@EnableAutoConfiguration`.

**Methods.** `main(String[] args)`: delegates to `SpringApplication.run`.

### HelloController.java

**Purpose.** The REST API used to observe the default security.

**Responsibilities.** Maps three HTTP endpoints to methods and returns JSON records. Contains no security code.

**Lifecycle.** Singleton bean created at startup, shared by all requests. It is stateless, so concurrent requests are safe.

**Relationships.** Called by `DispatcherServlet`, *after* the security filters have allowed the request. Uses the three DTO records.

| Method | Mapping | Explanation |
| --- | --- | --- |
| `hello()` | `GET /api/hello` | Returns a fixed greeting. Reaching this method proves the caller is authenticated. |
| `status()` | `GET /api/public/status` | Returns `{"status":"UP"}`. Demonstrates that "public" in a path means nothing to Spring Security. |
| `echo(EchoRequest)` | `POST /api/echo` | Echoes the posted text. Never reached without a CSRF token. |

### OpenApiConfig.java

**Purpose.** Describes the API and its HTTP Basic scheme for springdoc.

**Responsibilities.** Provides title, version and description; declares the `basicAuth` scheme; makes it a global requirement.

**Lifecycle.** Read once by springdoc when the OpenAPI document is first built.

**Relationships.** Used only by springdoc. No relationship with Spring Security.

**Members.** `BASIC_AUTH`: the scheme name, shared by `@SecurityScheme` and `@SecurityRequirement` so the two cannot drift apart.

### GreetingResponse, StatusResponse, EchoRequest

**Purpose.** Immutable JSON shapes. Java records generate the constructor, accessors, `equals`, `hashCode` and `toString`; Jackson 3 (used by Spring Boot 4) maps them to and from JSON without annotations.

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

## 8. Spring Internals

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

*Figure 8.1 - The 16 filters of the default chain, in execution order. Highlighted: the filters this tutorial uses.*

You can print this list at startup with `logging.level.org.springframework.security.web.DefaultSecurityFilterChain=DEBUG`:

```text
DEBUG o.s.s.web.DefaultSecurityFilterChain : Will secure any request with filters:
DisableEncodeUrlFilter, WebAsyncManagerIntegrationFilter, SecurityContextHolderFilter,
HeaderWriterFilter, CsrfFilter, LogoutFilter, UsernamePasswordAuthenticationFilter,
DefaultResourcesFilter, DefaultLoginPageGeneratingFilter, DefaultLogoutPageGeneratingFilter,
BasicAuthenticationFilter, RequestCacheAwareFilter, SecurityContextHolderAwareRequestFilter,
AnonymousAuthenticationFilter, ExceptionTranslationFilter, AuthorizationFilter
```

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

*Figure 8.2 - The authentication delegation used by both HTTP Basic and form login.*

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

## 9. Database Design

This tutorial has **no database**. The single user lives in memory, inside `InMemoryUserDetailsManager`, and disappears together with its password when the application stops. Therefore there is no ER diagram, no tables, no relationships and no indexes in this step.

That is not an omission; it is one of the reasons the default setup is unsuitable for production. Real applications store users permanently. In this series users move to a database in tutorial 02.07 (JPA Users), where this chapter contains the full ER diagram of `users` and `authorities`.

> **Security considerations for the future user table**
>
> - Store only password *hashes* (BCrypt, Argon2), never plain text. See 01.04.
> - Put a unique index on the user name; user names are looked up on every login.
> - Keep account flags (enabled, locked, expired) next to the user. Module 12 uses them for lockout.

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

## 11. H2 Database Guide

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
- **Only the jar in the build context.** `.dockerignore` excludes everything (`*`) and lets one pattern back in (`!target/*.jar`), so sources, docs and the PDF never reach Docker.
- **Small runtime image.** The image holds only the JRE and the jar, no JDK or build tools. It is smaller and gives attackers fewer tools.
- **Non-root user.** If the application is ever compromised, the attacker does not get root inside the container.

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

## 13. Testing Guide

The project has 14 tests in two classes. Run them with `./mvnw test`.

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

## 14. Common Mistakes

> **❌ Running the default configuration in production**
>
> One shared user, a log-printed plain-text password and no roles.

> **✅ Correct approach**
>
> Define your own users (01.03), hash passwords (01.04) and your own `SecurityFilterChain` (01.06) before the first deployment.

> **❌ Storing plain text passwords / using NoOpPasswordEncoder**
>
> The generated user is stored as `{noop}...`. Copying that style for real users means a single database leak exposes every password.

> **✅ Correct approach**
>
> Use `PasswordEncoderFactories.createDelegatingPasswordEncoder()` (BCrypt by default).

> **❌ Disabling CSRF to make a POST work**
>
> `http.csrf(csrf -> csrf.disable())` removes protection from every browser form.

> **✅ Correct approach**
>
> Send the token from browser clients; disable CSRF only for truly stateless APIs that do not use cookies (03.10, module 15).

> **❌ Trusting path names**
>
> Assuming `/api/public/**` is open because of its name.

> **✅ Correct approach**
>
> Open paths explicitly with `requestMatchers("/api/public/**").permitAll()` and test that they are open.

> **❌ HTTP Basic over plain HTTP**
>
> Base64 is reversible; the password travels with every request.

> **✅ Correct approach**
>
> Terminate TLS in front of the application and enable HSTS.

> **❌ Hard-coding the generated password in tests or scripts**
>
> It changes on every start, so the tests fail randomly.

> **✅ Correct approach**
>
> Read it from `SecurityProperties` as our tests do, or set a fixed test user with `spring.security.user.*` in test properties.

> **❌ Thinking Swagger annotations secure the API**
>
> `@SecurityScheme` only documents.

> **✅ Correct approach**
>
> Security is configured in Spring Security; Swagger annotations describe it.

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

## 16. Interview Preparation

### Beginner questions

**1. What happens when you add spring-boot-starter-security to a Spring Boot web application?**

**Answer:** Every endpoint requires authentication; form login and HTTP Basic are enabled; one user named `user` with a random password is created.

**Explanation:** Spring Boot's auto-configuration registers a default `SecurityFilterChain` and an `InMemoryUserDetailsManager`. Secure by default means you opt out, not in.

**2. Where do you find the default password?**

**Answer:** In the startup log: "Using generated security password: …".

**Explanation:** `SecurityProperties.User` generates a UUID; `UserDetailsServiceAutoConfiguration` logs it at WARN level because it was generated. It changes on each restart.

**3. What is the difference between authentication and authorization?**

**Answer:** Authentication establishes who you are; authorization decides what you may do.

**Explanation:** In the filter chain, authentication filters (Basic, form login) run before `AuthorizationFilter`. The default authorization rule is simply "must be authenticated".

**4. Why does curl get 401 but a browser gets a redirect?**

**Answer:** Different entry points for different clients.

**Explanation:** A `DelegatingAuthenticationEntryPoint` sends requests that accept HTML to the login page and other requests to the HTTP Basic entry point.

### Intermediate questions

**5. When does Spring Boot stop creating the default user?**

**Answer:** When you define a `UserDetailsService`, `AuthenticationManager` or `AuthenticationProvider` bean (or OAuth2/SAML client registrations).

**Explanation:** `UserDetailsServiceAutoConfiguration` is guarded by `@ConditionalOnMissingBean` conditions. Setting `spring.security.user.*` keeps the default user but with your values.

**6. What does {noop} mean in a stored password?**

**Answer:** No encoding: plain text.

**Explanation:** `DelegatingPasswordEncoder` reads the prefix to pick the algorithm. It allows mixing algorithms and migrating old hashes.

**7. Why is a POST with valid credentials rejected?**

**Answer:** Missing CSRF token.

**Explanation:** `CsrfFilter` runs before the authentication filters and rejects unsafe methods without a valid token.

**8. Which response headers does Spring Security add by default, and why?**

**Answer:** `X-Content-Type-Options`, `X-Frame-Options`, cache control headers, `X-XSS-Protection: 0` and HSTS over HTTPS.

**Explanation:** They make the browser block MIME sniffing, clickjacking and caching of sensitive data.

### Senior questions

**9. Explain DelegatingFilterProxy and FilterChainProxy.**

**Answer:** `DelegatingFilterProxy` is a servlet filter that delegates to the Spring bean `springSecurityFilterChain`, a `FilterChainProxy`, which selects the matching `SecurityFilterChain` and runs its filters.

**Explanation:** It bridges the servlet container lifecycle and the Spring container, allows lazy bean lookup, and gives Spring Security one central entry point for clearing the context, firewalling requests and debugging.

**10. Why can a CSRF failure show as 401 on a real server?**

**Answer:** The 403 is forwarded to `/error`; error dispatches are authorized too, and the forwarded request is anonymous.

**Explanation:** Since Spring Security 6 all dispatcher types are secured. Permit `/error` in your own chain to see the original status.

**11. In what order do the default filters run, and why does the order matter?**

**Answer:** Headers → CSRF → logout → form login → login/logout pages → Basic → request cache → anonymous → exception translation → authorization.

**Explanation:** Headers must be written even for rejected requests; CSRF is checked before credentials are processed; anonymous comes after all real authentication; exception translation must wrap authorization to catch its exceptions.

### Architect questions

**12. Is the default configuration fit for production? What would you change first?**

**Answer:** No. First: a real user store with hashed passwords, an explicit `SecurityFilterChain` with per-endpoint rules, one authentication mechanism per client type, and HTTPS.

**Explanation:** Shared credentials prevent accountability, secrets in logs violate basic hygiene, and the defaults scale badly across instances.

**13. How would you secure a system with both a browser UI and machine clients?**

**Answer:** Two `SecurityFilterChain`s ordered with `@Order` and `securityMatcher`: session + CSRF for the UI, stateless tokens for `/api/**`.

**Explanation:** Each chain has the minimum features its client needs. The default single chain serving both with form login and Basic is a compromise suited only to development. Module 20 covers multiple chains.

## 17. Hands-On Exercises

### Exercise 1 · Fix the default user

Add `spring.security.user.name=admin` and `spring.security.user.password=secret` to `application.properties`. Restart. Is the password still logged? Which test now fails, and why? Revert afterwards.

### Exercise 2 · Watch the filters

Enable `logging.level.org.springframework.security=TRACE`, call `/api/hello` with and without credentials and follow the log line by line. Write down which filter made the decision in each case.

### Exercise 3 · Decode Basic by hand

Run `curl -v -u user:<password> ...`, copy the `Authorization` header value and decode it with `echo <value> | base64 -d`. What does this tell you about HTTP Basic without HTTPS?

### Exercise 4 · Send a valid CSRF token

Log in through the browser, open the developer tools, copy the `_csrf` value from the login form and send `POST /api/echo` with the header `X-CSRF-TOKEN` and the `JSESSIONID` cookie. Which status do you get now?

### Exercise 5 · Back-off in action

Add a `@Bean UserDetailsService` that returns an `InMemoryUserDetailsManager` with your own user (password `{noop}test`). Restart: is the generated password still printed? Write a test that proves it.

### Exercise 6 · Add a test

Write a test that checks that `GET /logout` returns the generated logout page, and one that sends `X-Requested-With: XMLHttpRequest` together with `Accept: text/html`. Predict the status first (401 or 302), then explain the result with the entry point rules from chapter 8.

## 18. Further Reading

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

## 19. Summary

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

## 20. Next Tutorial

## 01.02 Authentication vs Authorization

In this tutorial Spring Boot answered the first question of security, *who are you?*, with one generated user, and gave a trivial answer to the second one: every authenticated user may do everything.

Tutorial 01.02 separates the two questions. You will see where authentication happens in the filter chain and where authorization happens, why the answer for a failed authentication is 401 and for a failed authorization is 403, and why an application almost always needs more than "authenticated or not". It prepares the ground for in-memory users with roles (01.03), password encoding (01.04) and your own `SecurityFilterChain` (01.06).

```mermaid
flowchart TB
    A["01.01 Default Security"] --> B["01.02 Authentication vs Authorization"] --> C["01.03 InMemoryUserDetailsManager"] --> D["01.04 PasswordEncoder"] --> E["01.05 HTTP Basic"] --> F["01.06 SecurityFilterChain"]
    style A fill:#5fa035,color:#fff
```

*Figure 20.1 - The road ahead in module 01.*

## Appendix A: Annotation Reference

Every annotation used in this tutorial. No Spring Security annotation is used, which is itself the lesson.

### @SpringBootApplication

**Purpose.** Combines `@SpringBootConfiguration`, `@EnableAutoConfiguration` and `@ComponentScan`. **Lifecycle.** Processed once at startup; auto-configuration (including security) runs after your own beans are registered so it can back off. **Example.** `DefaultSecurityApplication`. **Common mistake.** Placing it in a sub-package so that controllers in sibling packages are not scanned. **Related.** `@EnableAutoConfiguration`, `@ComponentScan`.

### @Configuration

**Purpose.** Marks a class that contributes bean definitions or configuration metadata. **Lifecycle.** Parsed at startup; proxied so that `@Bean` methods return singletons. **Example.** `OpenApiConfig`. **Common mistake.** Forgetting it on a class with `@Bean` methods, which then run in "lite" mode. **Related.** `@Bean`, `@EnableWebSecurity` (01.06).

### @RestController

**Purpose.** `@Controller` + `@ResponseBody`: return values are written to the response body (JSON). **Lifecycle.** Singleton bean; methods invoked by `DispatcherServlet` after the security filters. **Example.** `HelloController`. **Common mistake.** Assuming a controller can protect itself without security configuration. **Related.** `@Controller`, `@ResponseBody`.

### @RequestMapping

**Purpose.** Maps a URL prefix (on a class) or a URL and method (on a method). **Lifecycle.** Registered at startup in `RequestMappingHandlerMapping`. **Example.** `@RequestMapping("/api")`. **Common mistake.** Securing `/api/**` in one place and mapping under `/API` elsewhere. **Related.** `@GetMapping`, `@PostMapping`.

### @GetMapping / @PostMapping

**Purpose.** Shortcuts for `@RequestMapping(method = GET/POST)`. **Lifecycle.** As above. **Example.** `@GetMapping("/hello")`, `@PostMapping("/echo")`. **Common mistake.** Changing state in a GET handler: CSRF protection only covers unsafe methods. **Related.** `@PutMapping`, `@DeleteMapping`, `@PatchMapping`.

### @RequestBody

**Purpose.** Reads the request body into a parameter with an `HttpMessageConverter` (Jackson). **Lifecycle.** Per request. **Example.** `echo(@RequestBody EchoRequest request)`. **Common mistake.** Missing `Content-Type: application/json` → 415. **Related.** `@Valid`, `@ResponseBody`.

### @OpenAPIDefinition

**Purpose.** Global OpenAPI metadata: info, servers, security requirements. **Lifecycle.** Read by springdoc when the document is first built. **Example.** On `OpenApiConfig`. **Common mistake.** Declaring it twice in different classes. **Related.** `@Info`, `@SecurityRequirement`.

### @Info

**Purpose.** Title, version and description of the API. **Lifecycle.** As above. **Example.** `@Info(title = "Tutorial 01.01 - Default Security", version = "1.0")`. **Common mistake.** None of significance. **Related.** `@Contact`, `@License`.

### @SecurityScheme

**Purpose.** Declares an authentication scheme in the OpenAPI document. **Lifecycle.** As above. **Example.** `@SecurityScheme(name = "basicAuth", type = HTTP, scheme = "basic")`. **Common mistake.** Believing it secures endpoints. It only documents them. **Related.** `@SecurityRequirement`.

### @SecurityRequirement

**Purpose.** States that operations need a declared scheme; Swagger UI then sends its credentials. **Lifecycle.** As above. **Example.** `security = @SecurityRequirement(name = "basicAuth")`. **Common mistake.** Misspelling the scheme name; the constant `BASIC_AUTH` prevents it. **Related.** `@SecurityScheme`.

### @Tag, @Operation, @ApiResponse

**Purpose.** Group endpoints, describe them and document their status codes. **Lifecycle.** As above. **Example.** `@ApiResponse(responseCode = "401", description = "No or wrong credentials")`. **Common mistake.** Documenting only 200 and hiding 401/403 from API consumers. **Related.** `@Parameter`, `@Schema`.

### @SpringBootTest

**Purpose.** Starts the full application context for a test. **Lifecycle.** Context cached and reused across test classes with the same configuration. **Example.** Both test classes. **Common mistake.** Using it for every small test; slices like `@WebMvcTest` are faster where they suffice. **Related.** `@WebMvcTest`, `@AutoConfigureMockMvc`.

### @AutoConfigureMockMvc

**Purpose.** Creates a `MockMvc` bean wired with the application's filters, including `springSecurityFilterChain`. **Lifecycle.** Per test context. **Example.** `HelloControllerSecurityTests`. **Common mistake.** Using the Spring Boot 3 package; in Boot 4 it is `org.springframework.boot.webmvc.test.autoconfigure`. **Related.** `@SpringBootTest`.

### @Autowired, @Test

**Purpose.** Inject beans into test fields; mark a JUnit 5 test method. **Lifecycle.** Injection happens once per test instance; each `@Test` runs in a new instance. **Common mistake.** Importing `org.junit.Test` (JUnit 4) instead of `org.junit.jupiter.api.Test`. **Related.** `@BeforeEach`, `@MockitoBean`.

## Appendix B: Class Reference

### SecurityFilterChain

**Purpose.** An ordered list of filters plus a matcher that says which requests it handles. **Methods.** `matches(HttpServletRequest)`, `getFilters()`. **Relationships.** Held by `FilterChainProxy`; built with `HttpSecurity`. **Usage.** Boot registers one default; you replace it in 01.06. **Example.** `securityFilterChain.getFilters()` in `DefaultSecurityApplicationTests`.

### FilterChainProxy

**Purpose.** The `springSecurityFilterChain` bean; runs the first matching chain. **Methods.** `doFilter(...)`, `getFilterChains()`. **Relationships.** Called by `DelegatingFilterProxy`; contains `SecurityFilterChain`s; applies the `HttpFirewall`. **Usage.** Rarely touched directly; useful for debugging.

### DelegatingFilterProxy

**Purpose.** Servlet filter that delegates to a Spring bean. **Methods.** `doFilter(...)`, `initDelegate(...)`. **Relationships.** Registered in Tomcat by `SecurityFilterAutoConfiguration` through `DelegatingFilterProxyRegistrationBean`. **Usage.** Automatic in Spring Boot.

### SecurityProperties

**Purpose.** Binds `spring.security.*`. **Methods.** `getUser().getName()`, `getUser().getPassword()`, `getUser().isPasswordGenerated()`, `getUser().getRoles()`, `getFilter().getOrder()`. **Relationships.** Read by `UserDetailsServiceAutoConfiguration`. **Usage.** Our tests read the generated password from it. **Package (Boot 4).** `org.springframework.boot.security.autoconfigure`.

### UserDetailsService / InMemoryUserDetailsManager

**Purpose.** Load users by name; the in-memory implementation also creates, updates and deletes users. **Methods.** `loadUserByUsername(String)`, `createUser(UserDetails)`, `userExists(String)`, `changePassword(...)`. **Relationships.** Used by `DaoAuthenticationProvider`. **Usage.** Created by Boot here; by you in 01.03. **Example.** `userDetailsService.loadUserByUsername("user")`.

### UserDetails

**Purpose.** Read-only view of a user for Spring Security. **Methods.** `getUsername()`, `getPassword()`, `getAuthorities()`, `isEnabled()`, `isAccountNonLocked()`, `isAccountNonExpired()`, `isCredentialsNonExpired()`. **Relationships.** Returned by `UserDetailsService`; becomes the principal of the `Authentication`. **Usage.** Built with `User.withUsername(...)` from 01.03 on.

### Authentication / SecurityContextHolder

**Purpose.** Represents the caller; holds it for the current thread. **Methods.** `getPrincipal()`, `getAuthorities()`, `isAuthenticated()`; `SecurityContextHolder.getContext().getAuthentication()`. **Relationships.** Written by authentication filters, read by `AuthorizationFilter` and your code. **Usage.** Tutorials 01.09 and 01.10.

### ProviderManager / DaoAuthenticationProvider

**Purpose.** The default `AuthenticationManager` and the provider that authenticates with a `UserDetailsService` and a `PasswordEncoder`. **Methods.** `authenticate(Authentication)`, `supports(Class)`. **Relationships.** Called by `BasicAuthenticationFilter` and `UsernamePasswordAuthenticationFilter`. **Usage.** Tutorials 01.07 and 01.08.

### BasicAuthenticationFilter

**Purpose.** Authenticates `Authorization: Basic` requests. **Methods.** `doFilterInternal(...)`. **Relationships.** Uses `BasicAuthenticationConverter`, the `AuthenticationManager` and the Basic entry point on failure. **Usage.** Enabled by `httpBasic()`.

### CsrfFilter

**Purpose.** Issues and checks CSRF tokens. **Methods.** `doFilterInternal(...)`. **Relationships.** Uses a `CsrfTokenRepository` (session by default) and the `AccessDeniedHandler`. **Usage.** On by default; configured with `http.csrf(...)`.

### ExceptionTranslationFilter

**Purpose.** Converts security exceptions into HTTP responses. **Methods.** `doFilter(...)`, `sendStartAuthentication(...)`. **Relationships.** Uses the `AuthenticationEntryPoint`, `AccessDeniedHandler` and `RequestCache`. **Usage.** Customised in 01.12 and 01.13.

### AuthorizationFilter

**Purpose.** Last filter: decides whether the request may proceed. **Methods.** `doFilter(...)`. **Relationships.** Delegates to an `AuthorizationManager` built from `authorizeHttpRequests`. **Usage.** Default rule: `anyRequest().authenticated()`.

### MockMvc

**Purpose.** Performs requests against the application without a network server. **Methods.** `perform(RequestBuilder)`, then `andExpect(...)`. **Relationships.** Runs the full filter chain when created by `@AutoConfigureMockMvc`; does not perform servlet error forwards. **Usage.** All security tests of this tutorial.
