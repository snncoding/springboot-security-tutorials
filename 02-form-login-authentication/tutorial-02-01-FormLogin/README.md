# 02.01 - Form Login

**Spring Security From Beginner To Architect** · Module 02 Form Login Authentication · Step 1 of 1

Module 02 in one tutorial: the default login, our own login page, success and failure handlers, logout, remember-me, users in a database, database authentication, registration, password reset, account verification and the CSRF token in every form. Everything joins into the bookshop's website for people.

| Material | Where |
|---|---|
| Full guide (PDF, English) | [docs/tutorial-02-01-guide.pdf](docs/tutorial-02-01-guide.pdf) |
| Full guide (PDF, Turkish) | [docs/tutorial-02-01-guide-tr.pdf](docs/tutorial-02-01-guide-tr.pdf) |
| Postman | [postman/collection.json](postman/collection.json), [postman/environment.json](postman/environment.json) |
| Extra docs | [docs/](docs/) |

Quick start (users `alice` / `alice-password` (USER), `bob` / `bob-password` (USER, ADMIN), `dave` / `dave-password` (SUPPORT), `erin` / `bücher:2026` (USER), `carol` / `carol-password` (disabled), `frank` / `frank-password` (locked), `gina` / `gina-password` (email not verified); login page at `http://localhost:8080/login`; verification and reset links appear in the application log; the database is the file `./data/bookshop.mv.db`, delete `data/` for a fresh start):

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

Before any code: the problems, the people involved, and what the finished website does.

## 1. The Story

### The bookshop opens its doors to people

At the end of module 01 the bookshop had a good API. Apps and scripts log in with HTTP Basic or an API key, every error has one shape, and a test suite guards every rule. There was also a small website with a login form, but nobody had ever looked at it closely: Spring generated the login page, and everything around it was a default.

Now the shop wants customers to buy books in the browser. The product owner walks through the website with the team and collects a list. It is long.

- **"That login page is not ours."** It says "Please sign in", has no logo, no "forgot your password?" link and no way to register.
- **"Where do I land?"** After the login, alice wants to be back on the page she clicked. bob, the administrator, wants to start on the admin page.
- **"What went wrong?"** When a login fails, support needs to know why: wrong password, locked account, account not activated? The customer must not learn it, because the same message would tell an attacker which accounts exist.
- **"How do I log out?"** On a shared computer in a library, the session and every cookie must really be gone.
- **"Log in every morning?"** Customers want a "remember me" box. The security team wants it to be safe when a cookie is stolen.
- **"Users in code?"** Every new customer is a line of Java and a redeploy. Users must live in a database, and the login must read them from there.
- **"Let people sign up."** A registration form, a mail that proves the address is real, and a way to choose a new password when the old one is forgotten.
- **"And that hidden field?"** A new developer finds `<input type="hidden" name="_csrf">` in every form and asks whether it can go.

These are the thirteen topics of module 02, Form Login. Together they turn the bookshop into a real website for people.

### Why the problems exist

An API client sends its credentials with every request. A browser is different: a person types a password *once*, and the website must recognise the same browser on every following request. Form login solves this with a login page, a session cookie, and a set of decisions around them: where to go after the login, what to say after a failure, how to end the session, how to come back the next day. Spring Security makes a sensible default choice for each decision. A real shop needs to make them itself.

The second half of the module is about the users themselves. As long as users live in code, there is no self-service: no registration, no password reset, no verification. Once they live in a database, the website can create them, and Spring Security can read them at login.

> **An everyday analogy**
>
> Think of a hotel. At the front desk you show your passport once (the login page) and get a key card (the session cookie). The key card opens your room for the whole stay, without the passport. Where the porter takes you after check-in depends on who you are: a guest goes to the room, the manager to the office (success handler). If check-in fails, the desk clerk says "sorry, I cannot find a booking", never "your booking was cancelled for fraud" (failure handler). At check-out the card is switched off (logout). A loyalty card lets regular guests skip the queue, but the safe in the room still asks for the PIN (remember-me and `fullyAuthenticated()`). New guests fill in a registration form, confirm their email, and can ask for a new PIN by mail. And every form the hotel hands out carries a stamp, so a forged form from outside is not accepted (CSRF token).

### What happens if we ignore it

- **A login page that looks like phishing.** Customers learn to type their password into pages that do not look like the shop. That is exactly what a phishing page needs.
- **User enumeration.** "This account is locked" or "no such user" tells an attacker which accounts exist and which passwords were correct.
- **Sessions that never end.** A logout that only hides the account page leaves a working session on a shared computer.
- **Remember-me cookies that are master keys.** A cookie that cannot be revoked keeps working for weeks after it was stolen, even after a password change.
- **Passwords in clear text, guessable reset links.** A reset link that is a user id or a timestamp lets anyone take over any account.
- **Forged forms.** Without the CSRF token, a page on another website can submit our forms with the customer's session: change the address, subscribe, log out, or log the customer into the attacker's account.

### Real-world examples

- **Every web shop and bank.** A branded login page, "remember me", "forgot your password?", and one neutral error message.
- **Back-office applications.** Administrators land on a dashboard after login, staff on their work queue.
- **Sign-up with email confirmation.** Newsletters, forums, SaaS trials: the account works only after the link in the mail is opened.
- **"You were logged out on all devices".** After a password reset, remembered browsers must log in again.

### Common use cases

- A custom login page with `formLogin(form -> form.loginPage("/login"))`.
- Redirects after login and failure with an `AuthenticationSuccessHandler` and an `AuthenticationFailureHandler`.
- Logout with `POST /logout`, cookie deletion and a confirmation page.
- Remember-me with a `PersistentTokenRepository`.
- Users in a database with JPA, read at login by a `UserDetailsService`.
- Registration, email verification and password reset with one-time tokens.
- The CSRF token in every Thymeleaf form.

### When NOT to use what we build here

> **Know the limits**
>
> Form login with a session is for websites that render pages on the server, or for single-page applications served from the same site. An API for mobile apps or other servers should not use a login form and a cookie: module 03 (JWT) and module 09 (OAuth2 Resource Server) cover that.
>
> If your company already has an identity provider (Keycloak, Entra ID, Okta, Google), do not build your own registration and password reset: log in with OAuth2 or SAML (modules 08 and 26), and let the provider own the passwords.
>
> The account flows of this tutorial are complete but basic. Lockout after failed logins, rate limits, password policies, compromised-password checks and CAPTCHAs belong to module 12, Account Protection. Several sessions per user and session timeouts belong to module 11.

> **Teaser**
>
> The login form is open to everybody: nobody is logged in yet when they use it. So what could an attacker possibly gain by forging it? And why does Spring Security still refuse a login form without the hidden `_csrf` field?

## 2. What We Are Building

### Learning objectives

After this tutorial you will be able to:

1. Explain what `formLogin()` adds to the filter chain, and follow a login from the redirect to the login page back to the page the user wanted.
2. Replace the generated login page with your own, and decide where a user goes after a successful and a failed login.
3. Build a logout that ends the session and deletes the cookies, and remember-me that can be revoked.
4. Store users in a database with JPA and Flyway, and let Spring Security authenticate them from there.
5. Build registration, email verification and password reset with safe one-time tokens.
6. Explain why every form carries a CSRF token, including the login form.
7. Describe the complete website of module 02 as one access matrix and one user journey.

> **Thirteen planned steps in one tutorial**
>
> The module plan listed Default Login, Custom Login Page, Success Handler, Failure Handler, Logout, Remember Me, JPA Users, Database Authentication, Registration, Password Reset, Account Verification, CSRF in Form Login and Complete App as separate steps. They all describe one thing, a website where people log in with a form, so this tutorial teaches them together. Each one has its own step in Chapter 5 and its own section in Chapter 7.

### Actors

| User | Password | Authorities | State in the database |
| --- | --- | --- | --- |
| `alice` | `alice-password` | ROLE_USER | a customer |
| `bob` | `bob-password` | ROLE_USER, ROLE_ADMIN | the administrator; starts on `/admin` |
| `dave` | `dave-password` | ROLE_SUPPORT | the support team |
| `erin` | `bücher:2026` | ROLE_USER | a customer; colon and umlaut in the password |
| `carol` | `carol-password` | ROLE_USER | `enabled = false`: switched off by an administrator |
| `frank` | `frank-password` | ROLE_USER | `account_locked = true` |
| `gina` | `gina-password` | ROLE_USER | **new:** `email_verified = false`, registered but the link was never opened |

| Other actor | In the story |
| --- | --- |
| henry | A new customer. He registers, verifies his address, forgets his password and resets it (the journey of Step 13). |
| Mallory | An attacker. She runs another website and tries to make the customers' browsers send forms to the bookshop (Step 12). |
| Support | Reads the log to see why a login failed. |
| The mail program | Receives the verification and reset links. In this tutorial the mails are written to the log. |

### Pages and entry points

| Method | Path | Who may call it | Step |
| --- | --- | --- | --- |
| GET | `/` | everybody | home page |
| GET | `/login` (with `?error`, `?logout`, `?verified`, `?reset`) | everybody | 2 |
| POST | `/login` | everybody, with a CSRF token; handled by Spring's filter | 1 to 4, 6 |
| GET / POST | `/logout` | GET: logged-in users (confirmation page); POST: with a CSRF token | 5 |
| GET | `/account` | every logged-in user, also remembered ones | 3, 6 |
| POST | `/account/newsletter` | logged-in users, with a CSRF token | 12 |
| GET / POST | `/account/password` | logged in **with the password** (`fullyAuthenticated()`) | 6 |
| GET | `/support` | ROLE_SUPPORT or ROLE_ADMIN | 13 |
| GET | `/admin` | ROLE_ADMIN | 3, 7 |
| GET / POST | `/register`, `/register/check-email` | everybody | 9 |
| GET / POST | `/password/forgot`, `/password/reset` | everybody | 10 |
| GET / POST | `/verify`, `/verify/resend` | everybody | 11 |
| GET | `/api/me` | everybody; says who is logged in, and how | all |
| GET | `/access-denied` | everybody; the 403 page | 12 |

### Expected behaviour

- An anonymous visitor who opens a protected page is sent to **our** login page, and after the login back to the page they wanted. Without such a page, administrators land on `/admin` and everybody else on `/account`.
- Every failed login, whatever the reason, shows "Invalid username or password." The log says the real reason.
- Logout needs a POST with a token. Afterwards the session, the session cookie and the remember-me cookie are gone.
- With "remember me", the browser stays logged in for 14 days without a session. Changing the password still needs the password.
- Users, roles, tokens and remembered browsers are rows in an H2 database. A new customer can register, must verify the address, and can reset a forgotten password.
- Every form, including the login form, is refused with 403 without its CSRF token.

### Where this tutorial sits

**Before:** 01.09 Complete App, the end of module 01: the SecurityContext, roles, entry points, access denied handlers and spring-security-test. **This tutorial:** all of module 02. **Next:** 03.01 JWT Fundamentals, which returns to APIs and replaces the session with a token.

### The reader's view

```mermaid
flowchart TB
    V["A visitor opens /account"] --> Q{"Logged in?<br/>session or remember-me cookie"}
    Q -- "no" --> LP["Our login page<br/>user name, password, remember me"]
    LP --> OK{"Password correct<br/>and account active?"}
    OK -- "no" --> ERR["Back to the login page<br/>Invalid username or password."]
    OK -- "yes" --> BACK["Back to /account<br/>or /admin for administrators"]
    Q -- "yes" --> BACK
    LP --> REG["No account? Register<br/>then open the link in the mail"]
    LP --> FORGOT["Forgot the password?<br/>reset link by mail"]
```

*Figure 2.1 - Reader perspective. One login page, two ways back to the shop, and the self-service flows around it.*

The reader sees one login page with three ways out: success, failure, and the self-service links. Remember-me is the shortcut on the right: a browser with the cookie skips the page.

### High-level architecture

```mermaid
flowchart TB
    BR["Browser<br/>JSESSIONID and remember-me cookies"] --> CH["SecurityFilterChain<br/>CSRF, logout, form login, remember-me"]
    CH --> PAGES["Controllers and Thymeleaf pages<br/>login, account, admin, register, reset"]
    CH --> UDS["JpaUserDetailsService<br/>users for the login"]
    PAGES --> SVC["Account services<br/>registration, verification, reset"]
    UDS --> DB[("H2 database<br/>users, authorities, tokens,<br/>remembered browsers")]
    SVC --> DB
    SVC --> MAIL["Mailer<br/>verification and reset links"]
```

*Figure 2.2 - Architecture. One filter chain for the website, one database for everything about users.*

The filter chain decides who is logged in; the pages and services do the rest. Both read and write the same database. The mailer is the only way a link reaches the user.

## 3. See the Final Result First

Start the finished project with `./mvnw spring-boot:run` and open `http://localhost:8080`. The examples use curl with a cookie file (`-c` and `-b`), which behaves like a browser. Every form needs the token from its page; the snippets read it with `grep`.

### A protected page sends you to our login page

```bash
curl -i -c jar -b jar http://localhost:8080/account
HTTP/1.1 302
Location: /login
Set-Cookie: JSESSIONID=1F0C...; Path=/; HttpOnly
```

The redirect is not new: 01.09 had it too. What is new is the page at `/login`: our page, in the bookshop's style, with "Remember me", "Forgot your password?", "Create an account" and "No verification mail?".

> *Screenshot placeholder: the bookshop login page with user name, password, "Remember me on this computer", and the three links below the form.*

### Log in, and land where you wanted to go

```text
TOKEN=$(curl -s -c jar -b jar http://localhost:8080/login | grep -o 'name="_csrf" value="[^"]*' | cut -d'"' -f4)
curl -i -c jar -b jar -d username=alice -d password=alice-password -d remember-me=on \
     --data-urlencode "_csrf=$TOKEN" http://localhost:8080/login
HTTP/1.1 302
Set-Cookie: JSESSIONID=F294...; Path=/; HttpOnly
Set-Cookie: remember-me=TFVL...; Max-Age=1209600; Expires=...; Path=/; HttpOnly
Location: http://localhost:8080/account?continue
```

Three things happened: a **new** session id, a **remember-me** cookie for 14 days, and a redirect back to `/account`, the page alice asked for first. bob, who did not ask for a page first, lands on `/admin`.

```bash
curl -s -b jar http://localhost:8080/api/me
{"authenticated":true,"username":"alice","authenticationType":"UsernamePasswordAuthenticationToken",
 "rememberMe":false,"authorities":["FACTOR_PASSWORD","ROLE_USER"]}
```

### A failed login says nothing, the log says everything

```bash
curl -i -c jar2 -b jar2 -d username=frank -d password=frank-password --data-urlencode "_csrf=$TOKEN2" \
     http://localhost:8080/login
HTTP/1.1 302
Location: /login?error
```

The page shows "Invalid username or password." for frank, whose password was right but whose account is locked, exactly as for a wrong password or an unknown user. The application log is honest:

```text
LOGIN failed: user=frank reason=LockedException
LOGIN failed: user=ghost reason=BadCredentialsException
LOGIN failed: user=gina reason=DisabledException
```

### The next morning: remembered

The session is gone (a new browser, or the server restarted). Only the remember-me cookie is left:

```bash
curl -s --cookie "remember-me=TFVL..." http://localhost:8080/api/me
{"authenticated":true,"username":"alice","authenticationType":"RememberMeAuthenticationToken",
 "rememberMe":true,"authorities":["ROLE_USER"]}

curl -i --cookie "remember-me=..." http://localhost:8080/account/password
HTTP/1.1 302
Location: /login
```

alice is logged in, but as a remembered user: no `FACTOR_PASSWORD`, and the page that changes the password sends her to the login page first.

### Logout really ends it

```bash
curl -i -b jar -c jar --data-urlencode "_csrf=$TOKEN3" http://localhost:8080/logout
HTTP/1.1 302
Set-Cookie: JSESSIONID=; Expires=Thu, 01 Jan 1970 00:00:10 GMT; Path=/
Set-Cookie: remember-me=; Expires=Thu, 01 Jan 1970 00:00:10 GMT; Path=/
Location: /login?logout
```

Both cookies are deleted, the session is invalidated, and the remember-me row in the database is gone. A `GET /logout` only shows a page with a "Log out" button; a `POST /logout` without the token gets 403 and logs nobody out.

### Self-service: register, verify, reset

```bash
curl -i -b jar -c jar -d username=henry -d email=henry@example.com \
     --data-urlencode "password=correct horse battery" --data-urlencode "confirmPassword=correct horse battery" \
     --data-urlencode "_csrf=$TOKEN4" http://localhost:8080/register
HTTP/1.1 302
Location: /register/check-email
```

The "mail" appears in the log:

```text
MAIL to=henry@example.com subject="Verify your email address"
Welcome to the bookshop, henry.
Open this link to activate your account:
http://localhost:8080/verify?token=khIMhzUNkYrI9-SvwbRGtBiQ3k3OslfY7d520rg9xzI
The link works once and expires in 24 hours.
```

Until henry opens the link, his login fails like any other. After it, `/verify` answers `302 /login?verified` and he can log in. Opening the same link again shows "This link is not valid". "Forgot your password?" works the same way with a 30-minute link, and says the same for every address, known or not.

### Every form needs its token

```bash
curl -i -X POST -d username=alice -d password=alice-password http://localhost:8080/login
HTTP/1.1 403

curl -i -b jar -X POST http://localhost:8080/account/newsletter
HTTP/1.1 403
```

Both return the access-denied page. The login without a token is refused *before* the password is checked.

### The whole picture

The access matrix of the website. Every row logs in with the real form against the database (Step 13).

| User | / | /account | /account/password | /support | /admin |
| --- | --- | --- | --- | --- | --- |
| anonymous | 200 | login | login | login | login |
| alice, erin | 200 | 200 | 200 | 403 | 403 |
| bob | 200 | 200 | 200 | 200 | 200 |
| dave | 200 | 200 | 200 | 200 | 403 |
| remembered alice | 200 | 200 | login | login | login |
| carol, frank, gina | 200 | login | login | login | login |

"login" means a 302 to `/login`. carol, frank and gina cannot log in, so they see what anonymous sees. A remembered user is sent to the login page for every page they may not open: a login with the password might change the answer.

> **Checkpoint #1**
>
> **Question.** frank typed the correct password and still got "Invalid username or password.". Why is it better for the shop that the page does not say "your account is locked"?
>
> **Answer.** Because the account checks run before the password check. A page that says "locked" would say it to anybody who types "frank", with any password. An attacker could collect the list of existing and locked accounts. One message for every failure gives nothing away; the real reason is in the log, which only the shop can read.

## Part 2 · Build

From the last project of module 01 to a complete website: thirteen steps, each one runnable.

## 4. Project Setup

Module 02 is about people in a browser, so the project starts small: one filter chain for the website, taken from the web chain of 01.09. The API chain, the API keys and the problem+json answers stay in module 01; module 03 returns to APIs. What we keep: the bookshop's users and passwords, `PasswordConfig`, `Roles`, `@CurrentUser`, the access-denied page and the `SecurityEventLogger`.

### Technology stack

| Technology | Version | Role in this tutorial |
| --- | --- | --- |
| Java | 21 | Language; records for the forms, text blocks in the tests. |
| Spring Boot | 4.2 | Application, auto-configuration of MVC, Thymeleaf, JPA, Flyway and H2. |
| Spring Security | 7.2 (managed by Boot) | Form login, logout, remember-me, CSRF, `DaoAuthenticationProvider`. |
| Thymeleaf | 3.1 (managed by Boot) | **New:** the HTML pages; adds the CSRF field to every form. |
| Spring Data JPA, Hibernate | 4.x / 7.x (managed by Boot) | **New:** the user and token tables as Java objects. |
| Flyway | 11.x (managed by Boot) | **New:** creates the tables and the seed users from SQL scripts. |
| H2 | 2.x (managed by Boot) | **New:** the database, as a file in the project folder; in memory for the tests. |
| Bean Validation (Hibernate Validator) | 9.x (managed by Boot) | **New:** the rules of the registration and password forms. |
| spring-security-test | 7.2 | Tests: `csrf()`, `formLogin()`, result matchers. |
| springdoc-openapi | 3.2.1 | Swagger UI for the one JSON endpoint, `/api/me`. |

### Dependencies

| Dependency | What it adds | Why we need it |
| --- | --- | --- |
| `spring-boot-starter-webmvc` | Spring MVC, Tomcat, Jackson | Controllers and the JSON of `/api/me`. |
| `spring-boot-starter-thymeleaf` | Thymeleaf and its Spring integration | The pages. With Spring Security on the classpath, `th:action` forms get the hidden `_csrf` field automatically. |
| `spring-boot-starter-validation` | Hibernate Validator | `@NotBlank`, `@Email`, `@Size` on the forms, and `@Valid` in the controllers. |
| `spring-boot-starter-security` | Spring Security | Everything security. |
| `spring-boot-starter-data-jpa` | Hibernate, Spring Data JPA, a connection pool, transactions | Entities and repositories for users and tokens; a `DataSource` for the remember-me table. |
| `spring-boot-starter-flyway` | Flyway and its auto-configuration | Runs `db/migration/V*.sql` at start-up, before Hibernate looks at the tables. |
| `h2` (runtime) | The H2 database engine | A database without installing anything. |
| `springdoc-openapi-starter-webmvc-ui` | Swagger UI | Trying `/api/me` in the browser. |
| `spring-boot-starter-webmvc-test`, `spring-boot-starter-security-test` | JUnit 5, AssertJ, MockMvc, spring-security-test | The tests. |

```xml
<!-- New in module 02: HTML pages. Spring Security adds the CSRF field to every th:action form -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-thymeleaf</artifactId>
</dependency>
<!-- New in module 02: users, roles and one-time tokens live in a database -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-jpa</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-flyway</artifactId>
</dependency>
<dependency>
    <groupId>com.h2database</groupId>
    <artifactId>h2</artifactId>
    <scope>runtime</scope>
</dependency>
```

> **Why not thymeleaf-extras-springsecurity?**
>
> That library adds `sec:authorize` to the templates. We need only three facts in the navigation bar (logged in? name? administrator?), so a small `@ControllerAdvice` puts them into every model. One dependency less, and the templates stay plain Thymeleaf.

### Configuration

```bash
# H2 as a file in the project folder, ./data/bookshop.mv.db
spring.datasource.url=jdbc:h2:file:./data/bookshop;AUTO_SERVER=TRUE
spring.datasource.username=sa
spring.datasource.password=
# Flyway owns the schema; Hibernate only checks that the entities match it
spring.jpa.hibernate.ddl-auto=validate
spring.jpa.open-in-view=false

# Links in mails are built from this value, never from the Host header
bookshop.base-url=${BOOKSHOP_BASE_URL:http://localhost:8080}
bookshop.verification-token-validity=24h
bookshop.password-reset-token-validity=30m
bookshop.remember-me-validity=14d
```

The tests use `application-test.properties` with `jdbc:h2:mem:bookshop-test`: the same Flyway scripts, a database that disappears after the run.

### Folder structure

```text
tutorial-02-01-FormLogin/
├── pom.xml                                  changed: Thymeleaf, validation, JPA, Flyway, H2
├── src/main/java/com/snncoding/security/formlogin/
│   ├── config/      SecurityConfig, PasswordConfig, RememberMeConfig (new),
│   │                BookshopProperties (new), ClockConfig (new), OpenApiConfig
│   ├── security/    JpaUserDetailsService (new), LoginSuccessHandler (new),
│   │                LoginFailureHandler (new), Roles, CurrentUser
│   ├── user/        UserAccount, UserAccountRepository, UserAccountService (all new)
│   ├── account/     RegistrationService, PasswordResetService, PasswordChangeService,
│   │                AccountTokenService, AccountToken, TokenPurpose (all new)
│   ├── mail/        Mailer, LoggingMailer, MailMessage (all new)
│   ├── events/      SecurityEventLogger (changed: logout, login type), SecurityEventsConfig
│   └── web/         page controllers, forms, CurrentUserAdvice, MeApiController (new)
├── src/main/resources/
│   ├── application.properties               changed: datasource, bookshop.*
│   ├── db/migration/V1..V4__*.sql            new: schema and seed users
│   ├── templates/*.html                      new: Thymeleaf pages
│   └── static/css/bookshop.css               new
├── src/test/java/...                         login, logout, rememberme, users, account, csrf, complete
├── database/schema/README.md                 changed: the ER diagram
├── docs/, postman/, Dockerfile, docker-compose.yml
```

## 5. Step-by-Step Implementation

Thirteen steps, one per planned tutorial of the module. Each step ends with a working application and a test that proves it. Run `./mvnw test` after every step.

### Step 1 · The default login (02.01)

- **Goal:** See everything form login does before we change any of it.
- **Why it matters:** Every later step replaces or extends one piece of this default. You can only customise what you have seen.
- **Files created:** `config/SecurityConfig.java` (first version), `web/AccountController.java`
- **Files changed:** none

#### Code

The smallest form login chain. Everything needs a login; `formLogin` and `logout` with their defaults.

```java
@Bean
SecurityFilterChain webSecurityFilterChain(HttpSecurity http) throws Exception {
    http
        .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
        .formLogin(Customizer.withDefaults())
        .logout(Customizer.withDefaults());
    return http.build();
}
```

#### Explanation

This one line, `formLogin(withDefaults())`, sets up a whole conversation between the browser and the server:

1. An anonymous `GET /account` is refused. The refusal does not end in a 401: the **entry point** of form login answers with `302 /login`. Before that, the refused request is stored in the session: the **saved request**.
2. `GET /login` is answered by a filter that **generates** a login page: "Please sign in", two fields and a button. No controller is involved.
3. The form posts `username`, `password` and a hidden `_csrf` field to `POST /login`. A filter, the `UsernamePasswordAuthenticationFilter`, reads them and asks the `AuthenticationManager` (01.07).
4. On success the session gets a **new id**, the `SecurityContext` is stored in it, and the browser is sent back to the saved request: `/account?continue`.
5. On failure the browser goes to `/login?error`, and the generated page shows "Bad credentials".
6. Every following request brings the `JSESSIONID` cookie; the context is loaded from the session (01.09).

#### Expected result

```bash
curl -i http://localhost:8080/account        # 302, Location: /login
curl -s http://localhost:8080/login | grep -o '<h2[^>]*>[^<]*'
<h2 class="form-signin-heading">Please sign in
```

#### Verification

```bash
./mvnw test -Dtest=DefaultLoginBehaviourTests
```

The tests check the redirect, the saved request (`/account?continue`), the context in the session (`SPRING_SECURITY_CONTEXT`) and the `FACTOR_PASSWORD` authority that Spring Security 7 adds to every password login. `RealServerTests.theSessionIdChangesAtLogin` proves the new session id on a running Tomcat.

#### Common mistakes

- Expecting a 401 for a browser. Form login answers "not logged in" with a redirect; a 401 would only show the browser's own login dialog or an error page.
- Writing a `@PostMapping("/login")`. The filter handles `POST /login` before Spring MVC is reached; the controller method never runs.

### Step 2 · Our own login page (02.02)

- **Goal:** Replace the generated page with the bookshop's page, and keep the filter that checks the form.
- **Why it matters:** Customers should type their password only into a page that looks like the shop. And our page needs links the default page cannot have.
- **Files created:** `web/LoginPageController.java`, `templates/login.html`, `templates/fragments.html`, `static/css/bookshop.css`
- **Files changed:** `config/SecurityConfig.java`

#### Code

```text
.authorizeHttpRequests(auth -> auth
        .requestMatchers("/", "/css/**", "/favicon.ico", "/error").permitAll()
        .requestMatchers(LOGIN_PAGE).permitAll()
        .anyRequest().authenticated())
.formLogin(form -> form
        .loginPage(LOGIN_PAGE)      // GET /login: our page. POST /login: still Spring's filter.
        .permitAll())
```

The page is an ordinary controller and template. The controller only shows the page:

```java
@Controller
public class LoginPageController {

    @GetMapping("/login")
    public String loginPage(HttpSession session, Model model) {
        Object lastUsername = session.getAttribute(LoginFailureHandler.LAST_USERNAME);   // Step 4
        model.addAttribute("lastUsername", lastUsername == null ? "" : lastUsername);
        return "login";
    }
}
```

The form must post to `/login` with the parameter names the filter expects:

```xml
<p class="msg error" th:if="${param.error}">Invalid username or password.</p>
<p class="msg ok" th:if="${param.logout}">You have been logged out.</p>

<form th:action="@{/login}" method="post" class="card">
    <input id="username" name="username" th:value="${lastUsername}" autocomplete="username" required>
    <input id="password" name="password" type="password" autocomplete="current-password" required>
    <label class="check"><input type="checkbox" name="remember-me"> Remember me on this computer</label>
    <button type="submit">Log in</button>
</form>
<a th:href="@{/password/forgot}">Forgot your password?</a> · <a th:href="@{/register}">Create an account</a>
```

#### Explanation

`loginPage("/login")` does two things. It points the entry point and the failure URL to our page, and it switches off the `DefaultLoginPageGeneratingFilter` and the `DefaultLogoutPageGeneratingFilter`. The `UsernamePasswordAuthenticationFilter` stays: it still processes `POST /login`.

`th:action` (not a plain `action`) matters: Thymeleaf asks Spring Security's `CsrfRequestDataValueProcessor` for hidden fields, and every `th:action` form gets `<input type="hidden" name="_csrf" value="...">`. Step 12 explains why.

> **permitAll() of formLogin is narrower than it looks**
>
> `formLogin(...).permitAll()` opens exactly `/login` and Spring's default failure URL `/login?error`, compared with the query string. In Step 4 we replace the failure handler; from then on `/login?error` is no longer opened by `formLogin`, and the error page would redirect to itself. The explicit `requestMatchers("/login").permitAll()` opens the path with any query string. Mistake 3 in Chapter 10 shows the symptom.

#### Expected result

`GET /login` shows the bookshop page; "Please sign in" is gone. The login itself works as in Step 1.

#### Verification

```bash
./mvnw test -Dtest=LoginPageTests
```

#### Common mistakes

- Naming the fields `email` and `pass`: the filter finds no user name and every login fails. Either keep `username` and `password`, or configure `usernameParameter(...)` and `passwordParameter(...)`.
- Forgetting `permitAll()` for the page: the entry point redirects to `/login`, which redirects to `/login`... until the browser gives up with "too many redirects".

### Step 3 · After a successful login: the success handler (02.03)

- **Goal:** Decide where the browser goes after a correct login, and record the login.
- **Why it matters:** bob should start on the admin page; everybody should come back to the page they wanted; the account page should show the last login.
- **Files created:** `security/LoginSuccessHandler.java`, `user/UserAccountService.java` (its `recordLogin` is used from Step 7 on)
- **Files changed:** `config/SecurityConfig.java`

#### Code

```java
@Component
public class LoginSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {

    public static final String ADMIN_START_PAGE = "/admin";
    public static final String USER_START_PAGE = "/account";

    private final UserAccountService userAccountService;

    public LoginSuccessHandler(UserAccountService userAccountService) {
        this.userAccountService = userAccountService;
        setDefaultTargetUrl(USER_START_PAGE);
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws ServletException, IOException {
        userAccountService.recordLogin(authentication.getName());
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.removeAttribute(LoginFailureHandler.LAST_USERNAME);
        }
        super.onAuthenticationSuccess(request, response, authentication);   // saved request first
    }

    @Override
    protected String determineTargetUrl(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch((Roles.ROLE_PREFIX + Roles.ADMIN)::equals);
        return admin ? ADMIN_START_PAGE : USER_START_PAGE;
    }
}
```

```text
.formLogin(form -> form
        .loginPage(LOGIN_PAGE)
        .successHandler(loginSuccessHandler)
        .permitAll())
```

#### Explanation

An `AuthenticationSuccessHandler` is called by the login filter after the context has been saved. Spring's default is `SavedRequestAwareAuthenticationSuccessHandler`: "go back to the saved request, or to the default target URL". We *extend* it instead of writing a handler from scratch, so the saved request keeps working. We change only the part that runs when there is no saved request, `determineTargetUrl`, and add work before the redirect.

The target URL is computed from the authorities, never read from a request parameter. A handler that redirects to `?next=...` without checking it is an **open redirect**: a phishing mail could send customers through our login to the attacker's site.

#### Expected result

| Situation | Redirect |
| --- | --- |
| alice logs in directly | `/account` |
| bob logs in directly | `/admin` |
| bob opened `/support` first | `/support?continue` (the saved request wins) |

#### Verification

```bash
./mvnw test -Dtest=LoginSuccessHandlerTests
```

#### Common mistakes

- Implementing `AuthenticationSuccessHandler` directly and calling `response.sendRedirect("/account")`: the saved request is lost, and users always land on the same page.
- Calling `setDefaultTargetUrl(...)` inside `onAuthenticationSuccess`: the handler is one bean shared by all requests, so two logins at the same time would change each other's target.

### Step 4 · After a failed login: the failure handler (02.04)

- **Goal:** One neutral message for the customer, the real reason for support, and the user name kept in the form.
- **Why it matters:** The account checks run before the password check: a message per reason would tell anybody which accounts exist and which are locked.
- **Files created:** `security/LoginFailureHandler.java`
- **Files changed:** `config/SecurityConfig.java`, `web/LoginPageController.java`, `templates/login.html`

#### Code

```java
@Component
public class LoginFailureHandler implements AuthenticationFailureHandler {

    public static final String LAST_USERNAME = "LOGIN_LAST_USERNAME";
    public static final String FAILURE_URL = "/login?error";

    private static final Logger log = LoggerFactory.getLogger("com.snncoding.security.formlogin.events.Login");

    private final RedirectStrategy redirectStrategy = new DefaultRedirectStrategy();

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        String username = request.getParameter("username");
        log.info("LOGIN failed: user={} reason={}", username, exception.getClass().getSimpleName());
        if (username != null && !username.isBlank()) {
            request.getSession().setAttribute(LAST_USERNAME, username.strip());
        }
        redirectStrategy.sendRedirect(request, response, FAILURE_URL);
    }
}
```

```text
.formLogin(form -> form
        .loginPage(LOGIN_PAGE)
        .successHandler(loginSuccessHandler)
        .failureHandler(loginFailureHandler)
        .permitAll())
```

#### Explanation

The login filter catches every `AuthenticationException` of the manager and hands it to the failure handler. The exception class is the reason: `BadCredentialsException` for a wrong password *and* for an unknown user (the `DaoAuthenticationProvider` hides `UsernameNotFoundException` on purpose), `DisabledException`, `LockedException`, and a few more.

Our handler writes the reason to the log, keeps the typed user name in the session so the form can show it again, and redirects to the same page for every reason. Spring's default handler, `SimpleUrlAuthenticationFailureHandler`, stores the exception itself in the session under `SPRING_SECURITY_LAST_EXCEPTION`; a template that prints its message would show "User account is locked". Ours stores only the name.

#### Expected result

```text
LOGIN failed: user=alice reason=BadCredentialsException
LOGIN failed: user=ghost reason=BadCredentialsException
LOGIN failed: user=carol reason=DisabledException
LOGIN failed: user=frank reason=LockedException
```

All four browsers see `/login?error` with "Invalid username or password." and their user name in the field. Never the password.

#### Verification

```bash
./mvnw test -Dtest=LoginFailureHandlerTests
```

#### Common mistakes

- Showing `exception.getMessage()` on the page: "User is disabled", "User account is locked" are exactly the hints an attacker wants.
- Writing the password to the log "for debugging". Logs are read by many people and tools; a password in a log is a leaked password.

> **Checkpoint #2**
>
> **Question.** bob opens `/support`, logs in, and lands on `/support?continue`, not on `/admin`. Where was `/support` stored, and which class decided to use it?
>
> **Answer.** When the anonymous request was refused, the `ExceptionTranslationFilter` saved it in the `RequestCache`, which keeps it in the session. After the login, `SavedRequestAwareAuthenticationSuccessHandler`, the class our handler extends, found the saved request and redirected to it. Our `determineTargetUrl` is only asked when there is no saved request.

### Step 5 · Logout (02.05)

- **Goal:** A logout that ends the session, deletes the cookies, and cannot be triggered by another website.
- **Why it matters:** On a shared computer, "logged out" must mean that the next person cannot continue the session.
- **Files created:** `templates/logout.html`; the logout form in `templates/fragments.html`
- **Files changed:** `config/SecurityConfig.java`, `web/LoginPageController.java`, `events/SecurityEventLogger.java`

#### Code

```text
.logout(logout -> logout
        .logoutSuccessUrl(LOGIN_PAGE + "?logout")
        .deleteCookies("JSESSIONID")      // the remember-me cookie is removed by rememberMe() (Step 6)
        .permitAll())
```

The navigation bar has a logout *form*, not a link:

```xml
<form th:if="${loggedIn}" th:action="@{/logout}" method="post" class="inline">
    <span class="who" th:text="${username}">alice</span>
    <button type="submit" class="link">Log out</button>
</form>
```

A `GET /logout`, for example from a bookmark, shows a confirmation page with the same form:

```java
@GetMapping("/logout")
public String logoutPage() {
    return "logout";
}
```

And one more line in the log for every logout:

```java
@EventListener
public void onLogout(LogoutSuccessEvent event) {
    log.info("LOGOUT: user={}", event.getAuthentication().getName());
}
```

#### Explanation

The `LogoutFilter` reacts to `POST /logout` only, because CSRF protection is on. It runs a list of `LogoutHandler`s: `SecurityContextLogoutHandler` invalidates the session and clears the context, `CookieClearingLogoutHandler` sends expired cookies, `CsrfLogoutHandler` removes the CSRF token, and from Step 6 on the remember-me services delete the remembered browser. Then a `LogoutSuccessEvent` is published and the browser goes to `/login?logout`.

Why not a link? A `GET /logout` can be triggered by any page on the internet, with an image tag: `<img src="https://bookshop.example/logout">`. That is annoying for logout and dangerous for everything else; Step 12 explains the general rule. Our controller turns `GET /logout` into a harmless page.

#### Expected result

```bash
curl -i -b jar --data-urlencode "_csrf=$TOKEN" http://localhost:8080/logout
HTTP/1.1 302
Set-Cookie: JSESSIONID=; Expires=Thu, 01 Jan 1970 00:00:10 GMT; Path=/
Location: /login?logout
```

```text
LOGOUT: user=alice
```

#### Verification

```bash
./mvnw test -Dtest=LogoutTests
```

#### Common mistakes

- An `<a href="/logout">` link: after Step 2 nothing generates a page for `GET /logout` any more, so without our controller the user gets a redirect to the login page and stays logged in.
- Logging out with JavaScript by deleting the cookie in the browser: the session stays valid on the server, and a copied cookie keeps working.

### Step 6 · Remember me (02.06)

- **Goal:** A "remember me" checkbox that keeps the browser logged in for 14 days, safely.
- **Why it matters:** Sessions end after 30 minutes without activity. Customers do not want to log in every morning; the shop does not want a cookie that works forever.
- **Files created:** `config/RememberMeConfig.java`, `db/migration/V3__create_persistent_logins.sql`, `templates/change-password.html`, `web/form/ChangePasswordForm.java`, `account/PasswordChangeService.java`
- **Files changed:** `config/SecurityConfig.java`, `web/AccountController.java`

#### Code

The table that `JdbcTokenRepositoryImpl` expects, created by Flyway (the database arrives in Step 7; the order in the file is the module's order):

```text
create table persistent_logins (
    username  varchar(64) not null,
    series    varchar(64) primary key,
    token     varchar(64) not null,
    last_used timestamp   not null
);
```

```java
@Bean
PersistentTokenRepository persistentTokenRepository(DataSource dataSource) {
    JdbcTokenRepositoryImpl repository = new JdbcTokenRepositoryImpl();
    repository.setDataSource(dataSource);
    return repository;
}
```

```text
.rememberMe(remember -> remember
        .tokenRepository(persistentTokenRepository)
        .userDetailsService(userDetailsService)
        .rememberMeCookieName(REMEMBER_ME_COOKIE)
        .tokenValiditySeconds((int) properties.rememberMeValidity().toSeconds()))
```

And one rule for the page that changes the password:

```java
.requestMatchers("/account/password").fullyAuthenticated()
```

#### Explanation

With the checkbox `remember-me` ticked, a successful login calls `PersistentTokenBasedRememberMeServices.loginSuccess`. It creates two random values, a **series** and a **token**, stores them with the user name in `persistent_logins`, and sends both in the `remember-me` cookie.

When a browser comes back without a session, the `RememberMeAuthenticationFilter` reads the cookie, looks up the series, and compares the token. If they match, the user is logged in with a `RememberMeAuthenticationToken`, and the token is **replaced**: new value in the table, new cookie. If the series is known but the token is old, somebody used a copy of the cookie: Spring throws `CookieTheftException` and deletes every remembered browser of that user.

A remembered login is weaker than a login with the password: the cookie may have been copied. `fullyAuthenticated()` accepts only logins with credentials in this session. A remembered user who opens `/account/password` is not refused with 403; the `ExceptionTranslationFilter` sends them to the login page, because a password login would help.

> **The other remember-me: a signed cookie**
>
> Without `tokenRepository(...)`, Spring uses `TokenBasedRememberMeServices`: the cookie holds the user name, the expiry time and a signature (an HMAC over these values, the password hash and a key). Nothing is stored on the server. It is simpler, but a stolen cookie works until it expires or the password changes, and there is no list of remembered browsers to delete. That is why the bookshop uses persistent tokens.

#### Expected result

```bash
curl -s --cookie "remember-me=..." http://localhost:8080/api/me
{"authenticated":true,"username":"alice","authenticationType":"RememberMeAuthenticationToken","rememberMe":true,...}
curl -i --cookie "remember-me=..." http://localhost:8080/account/password    # 302 /login
```

```text
AUTHENTICATION success: user=alice via=RememberMeAuthenticationToken
```

#### Verification

```bash
./mvnw test -Dtest=RememberMeTests
```

`everyUseReplacesTheTokenButKeepsTheSeries` reads the table before and after; `aStolenCookieUsedAfterTheOwnerIsDetected` replays an old cookie and expects `CookieTheftException`.

#### Common mistakes

- Protecting "change password" or "change email" with `authenticated()`: a stolen remember-me cookie would be enough to take over the account for good.
- Naming the checkbox `rememberMe`: the services look for the parameter `remember-me` (or the one set with `rememberMeParameter(...)`), find nothing, and set no cookie.

> **Checkpoint #3**
>
> **Question.** A remembered alice gets 200 on `/account` but a redirect to the login page on `/account/password`, not a 403. Why a redirect?
>
> **Answer.** The `AuthorizationFilter` refuses the request, and the `ExceptionTranslationFilter` decides what to answer. For an anonymous *or a remembered* caller it calls the entry point (the redirect to the login page), because a login with the password could change the decision. Only a caller who logged in with the password in this session gets the access-denied page. That is also why a remembered alice who opens `/admin` is sent to the login page first, and sees the 403 page only after she has typed her password.

### Step 7 · Users in a database with JPA (02.07)

- **Goal:** Move the users from code into tables, with Flyway for the schema and Spring Data JPA for the access.
- **Why it matters:** A user in code needs a developer and a deployment. A user in a table can be created by the website itself (Step 9) and changed by an administrator.
- **Files created:** `db/migration/V1__create_users.sql`, `V4__seed_users.sql`, `user/UserAccount.java`, `user/UserAccountRepository.java`, `web/AdminController.java`, `templates/admin.html`
- **Files changed:** `pom.xml`, `application.properties`

#### Code

```text
create table app_user (
    id             bigint generated by default as identity primary key,
    username       varchar(50)  not null,
    email          varchar(254) not null,
    password       varchar(100) not null,
    enabled        boolean      not null default true,
    account_locked boolean      not null default false,
    email_verified boolean      not null default false,
    created_at     timestamp    not null,
    last_login_at  timestamp,
    constraint uk_app_user_username unique (username),
    constraint uk_app_user_email unique (email)
);

create table app_user_authority (
    user_id   bigint      not null,
    authority varchar(50) not null,
    constraint pk_app_user_authority primary key (user_id, authority),
    constraint fk_authority_user foreign key (user_id) references app_user (id) on delete cascade
);
```

The seed script moves the people of module 01 into the table, with the same BCrypt hashes. A new user, gina, has not verified her address yet:

```text
insert into app_user (id, username, email, password, enabled, account_locked, email_verified, created_at)
values (1, 'alice', 'alice@bookshop.example', '{bcrypt}$2a$10$vtDKC83o...', TRUE, FALSE, TRUE, CURRENT_TIMESTAMP);
-- bob, carol (enabled FALSE), dave, erin, frank (account_locked TRUE), gina (email_verified FALSE)
insert into app_user_authority (user_id, authority) values (1, 'ROLE_USER');
```

The entity is **our** class, shaped by the shop:

```java
@Entity
@Table(name = "app_user")
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false, length = 100)
    private String password;                 // {bcrypt}$2a$10$..., never the password itself

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "account_locked", nullable = false)
    private boolean accountLocked;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "app_user_authority", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "authority", nullable = false, length = 50)
    @OrderBy
    private Set<String> authorities = new TreeSet<>();

    public boolean canLogIn() {
        return enabled && emailVerified;
    }
    // constructor, getters, changePassword, markEmailVerified, recordLogin
}
```

```java
public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByUsername(String username);
    Optional<UserAccount> findByEmailIgnoreCase(String email);
    boolean existsByUsername(String username);
    boolean existsByEmailIgnoreCase(String email);
    List<UserAccount> findAllByOrderByUsernameAsc();
}
```

#### Explanation

At start-up, Flyway runs before Hibernate: it creates the tables from `V1` to `V4` and records them in `flyway_schema_history`, so each script runs once per database. Hibernate then only *validates* (`ddl-auto=validate`): a missing column is a start-up error, not a silent change of the schema.

Spring Data JPA reads the method names of the repository and writes the queries. `findByEmailIgnoreCase` becomes `where upper(email) = upper(?)`.

Why not let `UserAccount` implement Spring's `UserDetails`? It would work, but it ties the table to Spring Security: `isAccountNonExpired()` would have to exist on the entity, and the entity would travel into the session. Step 8 adds a small translator instead.

#### Expected result

bob opens `/admin` and sees seven rows: user, email, authorities, enabled, locked, verified, last login.

> *Screenshot placeholder: the administration page with the seven seed users; carol not enabled, frank locked, gina not verified.*

#### Verification

```bash
./mvnw test -Dtest=UserAccountRepositoryTests
```

#### Common mistakes

- `spring.jpa.hibernate.ddl-auto=update` together with Flyway: Hibernate changes the schema behind Flyway's back, and the next migration meets tables it did not create.
- Making the authorities `LAZY` and reading them after the transaction: a `LazyInitializationException` during login. The login always needs them, so they are loaded with the user.

### Step 8 · Database authentication (02.08)

- **Goal:** Make the login read the users from the database.
- **Why it matters:** A table of users helps nobody until Spring Security asks it at login.
- **Files created:** `security/JpaUserDetailsService.java`, `user/UserAccountService.java`
- **Files changed:** the in-memory `UserConfig` of module 01 is deleted

#### Code

```java
@Service
public class JpaUserDetailsService implements UserDetailsService, UserDetailsPasswordService {

    private final UserAccountRepository users;

    public JpaUserDetailsService(UserAccountRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserAccount account = users.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("No user " + username));
        return toUserDetails(account);
    }

    @Override
    @Transactional
    public UserDetails updatePassword(UserDetails user, String newPassword) {
        UserAccount account = users.findByUsername(user.getUsername())
                .orElseThrow(() -> new UsernameNotFoundException("No user " + user.getUsername()));
        account.changePassword(newPassword);
        return toUserDetails(account);
    }

    static UserDetails toUserDetails(UserAccount account) {
        return User.withUsername(account.getUsername())
                .password(account.getPassword())
                .authorities(account.getAuthorities().toArray(String[]::new))
                .disabled(!account.canLogIn())          // switched off, or email not verified (Step 11)
                .accountLocked(account.isAccountLocked())
                .build();
    }
}
```

That is all. `SecurityConfig` does not mention the class.

#### Explanation

Spring Security looks for one `UserDetailsService` bean. If there is exactly one, and a `PasswordEncoder` bean, it builds a `DaoAuthenticationProvider` with both and puts it into the `AuthenticationManager` of the form login. If the same bean is also a `UserDetailsPasswordService`, the provider uses it to upgrade old hashes at login (01.04), now in the database.

The provider does the rest, in this order: load the user, check `isAccountNonLocked`, `isEnabled` and `isAccountNonExpired`, compare the password with the `PasswordEncoder`, check `isCredentialsNonExpired`. Our service only translates.

> **The built-in alternative: JdbcUserDetailsManager**
>
> Spring Security ships `JdbcUserDetailsManager` with a fixed schema (`users`, `authorities`) and SQL queries you can override. It is perfect for a quick start. Our own entity wins as soon as the user has business fields such as an email address, a verification flag or the time of the last login.

#### Expected result

Every login of Steps 1 to 6 works as before, now from the database. Change a hash in the table and the new password works on the next login, without a restart.

#### Verification

```bash
./mvnw test -Dtest=JpaUserDetailsServiceTests
```

`anOldHashIsUpgradedAtLogin` stores dave's password as `{noop}dave-password`, logs in, and finds a `{bcrypt}` hash in the table afterwards.

#### Common mistakes

- Two `UserDetailsService` beans (for example the old in-memory one and the new one): Spring Security can no longer choose and builds no provider; every login fails. Delete the old bean.
- Throwing `null` or an `Optional` instead of `UsernameNotFoundException`: the contract of `loadUserByUsername` is "never null".

> **Checkpoint #4**
>
> **Question.** `SecurityConfig` never mentions `JpaUserDetailsService`, yet the login reads the database. How did the form login find it?
>
> **Answer.** It is the only bean of type `UserDetailsService`. Spring Security's configuration (`InitializeUserDetailsBeanManagerConfigurer`) looks for exactly one such bean, plus the `PasswordEncoder` bean and an optional `UserDetailsPasswordService`, and builds the `DaoAuthenticationProvider` of the shared `AuthenticationManager` from them. A second `UserDetailsService` bean would switch this off.

### Step 9 · Registration (02.09)

- **Goal:** A form where new customers create their own account.
- **Why it matters:** With users in a table, the website can create them. The form must validate the input, hash the password, and not reveal which addresses are already customers.
- **Files created:** `web/form/RegistrationForm.java`, `account/RegistrationService.java`, `web/RegistrationController.java`, `templates/register.html`, `templates/check-email.html`, `mail/Mailer.java`, `mail/LoggingMailer.java`
- **Files changed:** `config/SecurityConfig.java` (public pages)

#### Code

The form is a record with Bean Validation rules:

```java
public record RegistrationForm(
        @NotBlank(message = "Choose a user name.")
        @Size(min = 3, max = 50, message = "The user name needs 3 to 50 characters.")
        @Pattern(regexp = "[a-z0-9._-]*", message = "Use lower-case letters, digits, '.', '_' or '-'.")
        String username,

        @NotBlank(message = "Enter your email address.")
        @Email(message = "This is not an email address.")
        String email,

        @NotBlank(message = "Choose a password.")
        @Size(min = 12, max = 128, message = "The password needs 12 to 128 characters.")
        String password,

        String confirmPassword) {

    @AssertTrue(message = "The two passwords are not the same.")
    public boolean isPasswordConfirmed() {
        return password != null && password.equals(confirmPassword);
    }
}
```

The service stores the user:

```java
@Transactional
public Outcome register(RegistrationForm form) {
    String email = form.email().strip().toLowerCase(Locale.ROOT);
    if (users.existsByUsername(form.username())) {
        return Outcome.USERNAME_TAKEN;
    }
    if (users.existsByEmailIgnoreCase(email)) {
        mailer.send(email, "Someone tried to register with your address", "...");
        return Outcome.EMAIL_ALREADY_REGISTERED;
    }
    UserAccount account = users.save(new UserAccount(
            form.username(), email,
            passwordEncoder.encode(form.password()),      // {bcrypt}$2a$10$...
            Set.of(Roles.ROLE_USER),
            clock.instant()));
    sendVerificationMail(account);                        // Step 11
    return Outcome.REGISTERED;
}
```

The controller follows Post/Redirect/Get:

```java
@PostMapping("/register")
public String register(@Valid @ModelAttribute("form") RegistrationForm form, BindingResult errors) {
    if (errors.hasErrors()) {
        return "register";
    }
    if (registrationService.register(form) == RegistrationService.Outcome.USERNAME_TAKEN) {
        errors.rejectValue("username", "taken", "This user name is taken. Choose another one.");
        return "register";
    }
    return "redirect:/register/check-email";
}
```

```java
.requestMatchers("/register/**", "/register", "/verify/**", "/verify",
        "/password/forgot", "/password/reset").permitAll()
```

#### Explanation

Three layers check the input: Bean Validation checks the *shape* (length, format, both passwords equal), the service checks what needs the database (is the name free?), and the unique constraints of the table catch the rest, for example two registrations at the same moment.

A taken **email address** is treated differently from a taken user name. The page says "check your mail" in both cases; the owner of the address receives a notice. So the form does not answer the question "is this address a customer?". User names are shown on the website anyway, so the form may say that one is taken. Module 12 (12.08) covers user enumeration in depth.

The password field is never filled again after an error: the template has no `th:field` on it. A password should travel from the browser to the server once, and never back.

> **The mail**
>
> `Mailer` is an interface. `LoggingMailer` writes every mail to the log and keeps the last ones for the tests. In production an implementation with `JavaMailSender` (spring-boot-starter-mail) or a mail service replaces it; no flow changes.

#### Expected result

A valid form leads to `302 /register/check-email` and a new row with `{bcrypt}`, `ROLE_USER` and `email_verified = false`. An invalid form shows the page again with one message per field.

#### Verification

```bash
./mvnw test -Dtest=RegistrationTests
```

#### Common mistakes

- Letting the form choose the role (`<input type="hidden" name="role" value="USER">`): anybody can change it to ADMIN. The server decides the authorities.
- Logging the user in right after registration, before the address is verified: the shop would have accounts for addresses nobody owns.

### Step 10 · Password reset (02.10)

- **Goal:** "Forgot your password?" by mail, with a link that only the owner of the address can use, once.
- **Why it matters:** A reset link is a password: whoever has it can take over the account. It must be unguessable, short-lived, single-use, and stored safely.
- **Files created:** `db/migration/V2__create_account_tokens.sql`, `account/AccountToken.java`, `AccountTokenRepository.java`, `AccountTokenService.java`, `TokenPurpose.java`, `PasswordResetService.java`, `web/PasswordResetController.java`, `templates/forgot-password.html`, `reset-password.html`, `link-invalid.html`, `config/BookshopProperties.java`, `config/ClockConfig.java`
- **Files changed:** `application.properties`

#### Code

```text
create table account_token (
    id         bigint generated by default as identity primary key,
    token_hash varchar(64) not null,      -- SHA-256 of the token, never the token
    purpose    varchar(20) not null,      -- VERIFY_EMAIL or RESET_PASSWORD
    user_id    bigint      not null,
    expires_at timestamp   not null,
    used_at    timestamp,
    constraint uk_account_token_hash unique (token_hash),
    constraint fk_account_token_user foreign key (user_id) references app_user (id) on delete cascade
);
```

```java
@Transactional
public String issue(UserAccount user, TokenPurpose purpose, Duration validity) {
    Instant now = clock.instant();
    // Only the newest link works: older unused tokens of the same purpose are cancelled.
    tokens.findByUserAndPurposeAndUsedAtIsNull(user, purpose).forEach(old -> old.markUsed(now));
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);                                   // SecureRandom
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    tokens.save(new AccountToken(hash(token), purpose, user, now.plus(validity)));
    return token;                                              // only in the mail
}

@Transactional
public Optional<UserAccount> consume(String token, TokenPurpose purpose) {
    Optional<AccountToken> found = find(token, purpose);      // by hash, purpose, not used, not expired
    found.ifPresent(t -> t.markUsed(clock.instant()));
    return found.map(AccountToken::getUser);
}
```

```java
@Transactional
public void requestReset(String email) {
    Optional<UserAccount> account = users.findByEmailIgnoreCase(email.strip());
    if (account.isEmpty()) {
        return;                                    // nothing to send, and nothing to show
    }
    UserAccount user = account.get();
    String token = tokens.issue(user, TokenPurpose.RESET_PASSWORD, properties.passwordResetTokenValidity());
    mailer.send(user.getEmail(), "Reset your bookshop password",
            "... " + properties.baseUrl() + "/password/reset?token=" + token + " ...");
}

@Transactional
public boolean resetPassword(String token, String newPassword) {
    Optional<UserAccount> account = tokens.consume(token, TokenPurpose.RESET_PASSWORD);
    if (account.isEmpty()) {
        return false;
    }
    UserAccount user = account.get();
    user.changePassword(passwordEncoder.encode(newPassword));
    user.markEmailVerified();                            // the mail reached the user
    rememberMeTokens.removeUserTokens(user.getUsername()); // forget every remembered browser
    return true;
}
```

#### Explanation

The token rules, each one against a real attack:

- **Random, 256 bits**, from `SecureRandom`. A user id, a timestamp or a UUID can be guessed or enumerated.
- **Stored as a hash.** Whoever reads a backup of `account_token` cannot use the links. SHA-256 is enough here, unlike for passwords, because the token has 256 random bits: there is nothing to guess.
- **One purpose.** A verification link cannot reset a password.
- **30 minutes, single use, newest only.** An old mail in an inbox, or a link in a browser history, is worthless.
- **The base URL from configuration.** A link built from the request's `Host` header could point to the attacker's server (Chapter 10, mistake 7).
- **The same answer for every address.** "If an account uses this address, we have sent a link."
- **Every remembered browser is forgotten.** If the old password was stolen, the thief's remember-me cookie stops working too.

The reset form carries the token in a hidden field, so it travels in the body of the POST, together with the CSRF token. The `GET` only *peeks*: it shows the form if the token is usable, but does not spend it. Only the successful `POST` does.

#### Expected result

```text
MAIL to=alice@bookshop.example subject="Reset your bookshop password"
Hello alice,
somebody asked to reset the password of your bookshop account. Open this link to choose a new one:
http://localhost:8080/password/reset?token=Qm9v...
The link works once and expires in 30 minutes. ...
```

After the reset: `302 /login?reset`, the old password fails, the new one works, the link shows "This link is not valid".

#### Verification

```bash
./mvnw test -Dtest=PasswordResetTests,AccountTokenServiceTests
```

#### Common mistakes

- Storing the token in clear text "because it expires anyway": during its lifetime a database leak is an account takeover.
- Logging the user in directly after the reset: the reset link alone would then be a login. The user should log in with the new password.

> **Checkpoint #5**
>
> **Question.** The database holds only `SHA-256(token)`. How does the application find the right row when the link comes back, and why can it use a fast hash here when module 01 insisted on slow BCrypt for passwords?
>
> **Answer.** It hashes the token from the link and looks up the hash: equal tokens give equal hashes. A password is chosen by a person and can be guessed, so its hash must be slow to make each guess expensive. The token is 32 random bytes; there are 2256 possibilities, and no speed of hashing makes guessing practical.

### Step 11 · Account verification (02.11)

- **Goal:** A new account can log in only after the link in the verification mail was opened.
- **Why it matters:** Without it, anybody can register with somebody else's address, and the reset mails of Step 10 go to a stranger.
- **Files created:** `templates/resend-verification.html`, `web/form/EmailForm.java`
- **Files changed:** `account/RegistrationService.java`, `web/RegistrationController.java`, `security/JpaUserDetailsService.java` (the `disabled(!account.canLogIn())` line)

#### Code

```java
private void sendVerificationMail(UserAccount account) {
    String token = tokens.issue(account, TokenPurpose.VERIFY_EMAIL, properties.verificationTokenValidity());
    mailer.send(account.getEmail(), "Verify your email address",
            "Welcome to the bookshop, " + account.getUsername() + ".\n"
                    + "Open this link to activate your account:\n"
                    + properties.baseUrl() + "/verify?token=" + token + "\n" + "...");
}

@Transactional
public boolean verify(String token) {
    return tokens.consume(token, TokenPurpose.VERIFY_EMAIL)
            .map(account -> { account.markEmailVerified(); return true; })
            .orElse(false);
}

@Transactional
public void resendVerification(String email) {
    users.findByEmailIgnoreCase(email.strip())
            .filter(account -> !account.isEmailVerified())
            .ifPresent(this::sendVerificationMail);
}
```

```java
@GetMapping("/verify")
public String verify(@RequestParam(required = false) String token) {
    return registrationService.verify(token) ? "redirect:/login?verified" : "link-invalid";
}
```

#### Explanation

The gate is one line in `JpaUserDetailsService`: `disabled(!account.canLogIn())`, where `canLogIn()` is `enabled && emailVerified`. For Spring Security an unverified account is simply a disabled account: the provider throws `DisabledException`, and the failure handler of Step 4 shows the neutral message. The token machinery of Step 10 is reused with another purpose and a 24-hour lifetime.

The verification link is a `GET`: it is clicked in a mail program. That is an exception to the rule "GET changes nothing", and an acceptable one: the token is the proof, it can be used once, and its only effect is to confirm the address. Some mail scanners open every link in a mail; with a one-time token that merely verifies the address early.

gina, a seed user, registered before the shop sent mails. She uses "No verification mail?" on the login page and receives a fresh link. A new link cancels the older ones.

#### Expected result

| Request | Answer |
| --- | --- |
| login before the link | `302 /login?error`; log: `reason=DisabledException` |
| `GET /verify?token=...` | `302 /login?verified`, then the login works |
| the same link again | "This link is not valid" |
| resend for a verified or unknown address | the same "check your mail" page, no mail |

#### Verification

```bash
./mvnw test -Dtest=AccountVerificationTests
```

#### Common mistakes

- Showing "please verify your email first" on the login page: it tells anybody which addresses are registered and unverified, without the password. Put the hint on the "check your mail" page and the "No verification mail?" link instead.
- Verifying with a link that contains the user id (`/verify?user=42`): anybody can verify any account.

### Step 12 · CSRF in form login (02.12)

- **Goal:** Understand the hidden `_csrf` field that every form has carried since Step 1, and prove that it protects the forms.
- **Why it matters:** With a session cookie, the browser proves "this is alice" on every request, including requests that another website makes it send.
- **Files created:** `csrf/CsrfFormLoginTests.java`
- **Files changed:** none: CSRF protection has been on since Step 1. There is deliberately no `.csrf(...)` line in `SecurityConfig`.

#### The problem

Mallory runs a website. alice, logged in at the bookshop, visits it. Mallory's page contains a form that submits itself:

```xml
<form action="https://bookshop.example/account/newsletter" method="post"></form>
<script>document.forms[0].submit()</script>
```

The browser sends the POST to the bookshop **with alice's session cookie**, because cookies belong to the destination, not to the page that caused the request. Without protection, the bookshop cannot tell this request from alice's own click. This is Cross-Site Request Forgery.

#### The protection

The bookshop puts a secret into every form it renders, and accepts a state-changing request only if the secret comes back:

```xml
<form action="/account/newsletter" method="post" class="card">
  <input type="hidden" name="_csrf" value="x-jhg-3Kf1Gm...Zq"/>
  <button type="submit">Subscribe to the newsletter</button>
</form>
```

Mallory's page cannot read our pages (the browser's same-origin policy forbids it), so it cannot know the secret. Her forged form arrives without it and gets 403.

#### Why the login form needs it too

Nobody is logged in on the login page, so what is there to forge? **Login CSRF**: Mallory's page logs alice's browser into *Mallory's* bookshop account. alice does not notice, saves her address and card details "in her account", and Mallory reads them later. The token on the login form prevents that. The same goes for logout (Step 5) and for every self-service form of Steps 9 to 11.

#### What Spring does

- The `CsrfFilter` runs for every request. `GET`, `HEAD`, `TRACE` and `OPTIONS` pass: they must not change anything. Every other method needs the token, as the parameter `_csrf` or the header `X-CSRF-TOKEN`.
- The token is stored in the session (`HttpSessionCsrfTokenRepository`) and created on first use.
- Thymeleaf's `th:action` adds the hidden field to every form.
- The value in the page is **masked**: the same secret combined with a new random value on every page (`XorCsrfTokenRequestAttributeHandler`). So the field changes on every page load, and every version is accepted.
- After a login the token is replaced (`CsrfAuthenticationStrategy`), together with the session id. A token that Mallory obtained before the login is worthless after it.
- A missing or wrong token is an `AccessDeniedException`: the access-denied page with status 403.

#### Expected result

```bash
curl -i -X POST -d username=alice -d password=alice-password http://localhost:8080/login     # 403
curl -i -b jar -X POST http://localhost:8080/account/newsletter                              # 403
curl -i -b jar --data-urlencode "_csrf=$TOKEN" http://localhost:8080/account/newsletter      # 302 /account?subscribed
```

#### Verification

```bash
./mvnw test -Dtest=CsrfFormLoginTests
```

The tests read the token from the page like a browser, send it back, try a token from another session, and check that the token of the login page no longer works after the login.

> **Only the form-login part of CSRF**
>
> This step covers why server-rendered forms carry the token. Module 15 covers CSRF in full: an attacker page you can run, cookie-based tokens and the `X-XSRF-TOKEN` header for single-page applications, BREACH, `SameSite` cookies as a second line of defence, and when disabling CSRF is safe (stateless APIs, module 03).

#### Common mistakes

- A plain `action="/account/newsletter"` instead of `th:action`: no hidden field, every submit fails with 403.
- `http.csrf(csrf -> csrf.disable())` "because the forms do not work": this removes the protection from every form, including login and logout. Fix the form instead.

> **Checkpoint #6**
>
> **Question.** Mallory opens the bookshop's login page herself and copies its `_csrf` value into her forged login form. Why does the bookshop still refuse it?
>
> **Answer.** The token belongs to a session. Mallory's copy belongs to *her* session; alice's browser sends *alice's* session cookie, whose stored token is different. The `CsrfFilter` compares the submitted value with the token of the session that came with the request, finds no match, and answers 403 (`aTokenFromAnotherSessionIsRefused`).

### Step 13 · The complete app (02.13)

- **Goal:** Prove that all twelve steps work together: one access matrix and one complete user journey.
- **Why it matters:** Each step was tested alone. A real customer meets them one after the other, and a rule lost in step 3 can break step 11.
- **Files created:** `complete/AccessMatrixTests.java`, `complete/UserJourneyTests.java`, `web/SupportController.java`, `web/MeApiController.java`, `postman/collection.json`
- **Files changed:** none

#### Code

The matrix logs in every seed user with the real form, then opens five pages:

```java
@ParameterizedTest(name = "{0}: / {1}, /account {2}, /account/password {3}, /support {4}, /admin {5}")
@CsvSource({
        "anonymous, 200, login, login, login, login",
        "alice,     200, 200,   200,   403,   403",
        "bob,       200, 200,   200,   200,   200",
        "dave,      200, 200,   200,   200,   403",
        "erin,      200, 200,   200,   403,   403",
        "carol,     200, login, login, login, login",
        "frank,     200, login, login, login, login",
        "gina,      200, login, login, login, login"
})
void matrix(String user, String home, String account, String password, String support, String admin)
```

A second table repeats it for browsers that only have the remember-me cookie. The journey follows henry through the module:

```java
@Test
void henrysFirstWeek() throws Exception {
    // 02.09: Henry registers.                          -> 302 /register/check-email
    // 02.04 + 02.11: login before the link              -> 302 /login?error
    // 02.11: he opens the link of the mail              -> 302 /login?verified
    // 02.01 + 02.03 + 02.06: /account, login with "remember me" -> back to /account?continue
    // 02.06: the next morning, only the cookie          -> rememberMe: true
    // 02.05: logout on the shared computer              -> cookie no longer works
    // 02.10: forgot password, link, new password        -> 302 /login?reset
    // 02.08: old password fails, new password works
}
```

#### Expected result

```bash
./mvnw test
Tests run: 121, Failures: 0, Errors: 0, Skipped: 0
```

The Postman collection runs the same story in 28 requests. Its scripts copy the `_csrf` value of each page into the environment for the next form, and redirects are not followed, so every 302 and its `Location` is visible.

#### Verification

```bash
./mvnw test -Dtest=AccessMatrixTests,UserJourneyTests
```

#### Common mistakes

- Testing the matrix with `@WithMockUser` only: it never runs the login filter, the database or the account flags, so carol, frank and gina would wrongly pass.
- Tests that share database rows: one test registers henry, the next one fails with "user name taken". `WebTestSupport` is `@Transactional`: every test is rolled back.

## 6. Verify the Behaviour

### Behaviour matrix

| # | Scenario / request | Expected | Observable evidence | Why |
| --- | --- | --- | --- | --- |
| 1 | anonymous, `GET /account` | 302 | `Location: /login`; request saved in the session | entry point of form login |
| 2 | alice, `POST /login` after row 1 | 302 | `/account?continue`; new `JSESSIONID` | saved request; session fixation protection |
| 3 | bob, `POST /login` directly | 302 | `/admin`; `last_login_at` set | our success handler |
| 4 | alice with a wrong password | 302 | `/login?error`; log `BadCredentialsException` | our failure handler |
| 5 | unknown user ghost | 302 | same page; log `BadCredentialsException` | unknown user hidden as bad credentials |
| 6 | carol (disabled), gina (not verified) | 302 | same page; log `DisabledException` | `enabled && email_verified` |
| 7 | frank (locked) | 302 | same page; log `LockedException` | account checks before password |
| 8 | `POST /login` without `_csrf` | 403 | access-denied page; password not checked | `CsrfFilter` runs first |
| 9 | `GET /logout`, logged in | 200 | confirmation page; still logged in | only POST logs out |
| 10 | `POST /logout` with token | 302 | `/login?logout`; both cookies expired; row deleted; `LOGOUT: user=alice` | logout handlers |
| 11 | `POST /logout` without token | 403 | still logged in | CSRF |
| 12 | login with `remember-me=on` | 302 | cookie `remember-me`, Max-Age 1209600; row in `persistent_logins` | persistent token services |
| 13 | only the cookie, `GET /api/me` | 200 | `RememberMeAuthenticationToken`; new cookie value | token rotated on every use |
| 14 | only the cookie, `GET /account/password` | 302 | `/login` | `fullyAuthenticated()` |
| 15 | an old copy of the cookie | error | `CookieTheftException`; all rows of alice deleted | theft detection |
| 16 | bob, `GET /admin` | 200 | seven rows from `app_user` | JPA users |
| 17 | dave's hash changed to `{noop}`, then login | 302 | hash is `{bcrypt}` again | `UserDetailsPasswordService` |
| 18 | `POST /register` valid | 302 | `/register/check-email`; row unverified; mail in the log | registration |
| 19 | `POST /register` with alice's address | 302 | same page; notice mail to alice; no row | no enumeration |
| 20 | `GET /verify?token=...` | 302 | `/login?verified`; then login works | verification |
| 21 | the same link again | 200 | "This link is not valid" | single use |
| 22 | `POST /password/forgot` unknown address | 302 | `?sent`; no mail | no enumeration |
| 23 | `POST /password/reset` with the link's token | 302 | `/login?reset`; old password fails; remember-me rows deleted | reset |
| 24 | verification token on the reset page | 200 | "This link is not valid" | one purpose per token |
| 25 | alice, `POST /account/newsletter` without token | 403 | access-denied page | CSRF |
| 26 | login with the page's token, then that token again | 403 | the token after login differs | `CsrfAuthenticationStrategy` |
| 27 | alice, `GET /admin` | 403 | access-denied page; `AUTHORIZATION denied` | no ROLE_ADMIN |

### Why each row behaves as it does

**Rows 1 to 3.** A browser that is not logged in is not refused with 401: form login's entry point sends it to the login page and remembers where it wanted to go. After the login, the session gets a new id (an id that existed before the login must not carry the login), and our success handler sends the user back, or to a start page by role. Chapter 9 shows the filters.

**Rows 4 to 7.** Four different exceptions, one page. The provider checks the account flags *before* the password, so rows 6 and 7 fail even with the right password; that is exactly why the page must not differ.

**Row 8.** The `CsrfFilter` stands before the login filter. A login without a token never reaches the password check.

**Rows 9 to 11.** Only `POST /logout` with a token reaches the `LogoutFilter`'s handlers. `GET /logout` is our page.

**Rows 12 to 15.** Remember-me is a second way to log in, used only when the session has no context. Each use rotates the token; a token that is too old means two browsers used the same cookie.

**Rows 16 and 17.** Users come from the database through `JpaUserDetailsService`; old hashes are upgraded there.

**Rows 18 to 24.** The account flows use one token service with hashed, single-use, single-purpose tokens, and never tell the visitor whether an address is registered.

**Rows 25 to 27.** CSRF protects every state change of a logged-in user; authorization decides the rest.

Every row has a test: `DefaultLoginBehaviourTests`, `RealServerTests`, `LoginSuccessHandlerTests`, `LoginFailureHandlerTests`, `LogoutTests`, `RememberMeTests`, `UserAccountRepositoryTests`, `JpaUserDetailsServiceTests`, `RegistrationTests`, `AccountVerificationTests`, `PasswordResetTests`, `AccountTokenServiceTests`, `CsrfFormLoginTests`, `AccessMatrixTests`, `UserJourneyTests`.

> **Checkpoint #7**
>
> **Question.** Rows 6 and 7: carol, frank and gina typed their correct passwords. Their accounts fail with `DisabledException` or `LockedException`, but the user sees the same page as for a wrong password. Would anything change if the provider checked the password first?
>
> **Answer.** The order only decides who could learn the state of an account. With the flags checked first, anybody who types "frank" learns that the account is locked; with the password checked first, only somebody who knows frank's password would. Our failure handler makes the question irrelevant: both orders produce the same page, and the reason stays in the log.

## Part 3 · Understand

Now that the website works: the concepts behind it, the code that implements them, and the Spring Security internals that produced every behaviour of Chapter 6.

## 7. Core Concepts

Concepts reused from module 01, in one line each: the `AuthenticationManager` and `DaoAuthenticationProvider` check a user name and password (01.07, 01.08); the `PasswordEncoder` stores hashes (01.04); the `SecurityContext` holds the login and, in a session-based chain, is saved in the session (01.09); roles are authorities with the prefix `ROLE_` (01.09); the entry point and the access denied handler answer refusals (01.09).

#### Form login (02.01)

- **What you see:** A redirect to `/login`, a form, a redirect back, a `JSESSIONID` cookie.
- **What Spring creates:** A `UsernamePasswordAuthenticationFilter` for `POST /login`, a `LoginUrlAuthenticationEntryPoint`, a `RequestCache` that remembers the refused request, and, without `loginPage(...)`, the filters that generate the login and logout pages.
- **Why it matters:** A person types the password once; the session carries the login for every following request.
- **Common mistake:** Treating it like an API: expecting 401, sending credentials on every request, or posting JSON to `/login`.

#### Login page (02.02)

- **What you see:** Our `login.html` at `GET /login`; `POST /login` still works without a controller.
- **What Spring creates:** With `loginPage("/login")`: no page generating filters; the entry point and default failure URL point to our page.
- **Why it matters:** The page is part of the shop's trust: branding, links to registration and reset, the right `autocomplete` hints for password managers.
- **Common mistake:** Wrong field names, a plain `action` without the CSRF field, or a page that is not `permitAll()`.

#### Authentication success handler (02.03)

- **What you see:** The redirect after a correct login: the saved request, or `/admin` or `/account`.
- **What Spring stores:** Nothing new: it reads the saved request from the `RequestCache` and removes it.
- **Why it matters:** The place for "after login" work: landing pages, auditing, the last login time.
- **Common mistake:** Redirecting to a URL from a request parameter without checking it: an open redirect.

#### Authentication failure handler (02.04)

- **What you see:** `/login?error` with one message, the user name filled in; the reason in the log.
- **What Spring stores:** The default handler stores the exception in the session (`SPRING_SECURITY_LAST_EXCEPTION`). Ours stores only the user name.
- **Why it matters:** Prevents user enumeration through the login form while keeping support informed.
- **Common mistake:** Printing `exception.getMessage()` on the page.

#### Logout (02.05)

- **What you see:** `POST /logout` with a token; expired cookies; `/login?logout`.
- **What Spring does:** The `LogoutFilter` runs its `LogoutHandler`s (context, session, cookies, CSRF token, remember-me), publishes a `LogoutSuccessEvent`, then calls the `LogoutSuccessHandler`.
- **Why it matters:** Logout ends the session on the *server*; a copied cookie stops working.
- **Common mistake:** A logout link (`GET`), which any website can trigger and which, with CSRF on, does nothing.

#### Remember-me (02.06)

- **What you see:** A `remember-me` cookie for 14 days; a login without a session; `rememberMe: true` in `/api/me`.
- **What Spring stores:** With persistent tokens: a row (user name, series, token, last used) in `persistent_logins`, the same series and token in the cookie.
- **Why it matters:** Convenience with control: each browser can be forgotten (logout, password reset), and a copied cookie is detected.
- **Common mistake:** Treating a remembered login like a password login for sensitive actions; use `fullyAuthenticated()`.

#### JPA users (02.07)

- **What you see:** Tables `app_user` and `app_user_authority`; the admin page; `UserAccount` objects in Java.
- **What Spring creates:** A `DataSource`, an `EntityManagerFactory`, a transaction manager, the repository implementation; Flyway runs the migrations first.
- **Why it matters:** Users can be created and changed without a deployment.
- **Common mistake:** Letting Hibernate create or change the schema next to Flyway.

#### Database authentication (02.08)

- **What you see:** `JpaUserDetailsService`: a row becomes a `UserDetails`.
- **What Spring creates:** A `DaoAuthenticationProvider` with our service, the `PasswordEncoder` and our `UserDetailsPasswordService`, without configuration.
- **Why it matters:** Spring Security does not care where users live; it needs one question answered: "give me user X".
- **Common mistake:** Two `UserDetailsService` beans, or checking the password in the service yourself.

#### Registration (02.09)

- **What you see:** A form with validation messages, then "check your mail".
- **What the application stores:** A row with a BCrypt hash, `ROLE_USER`, `email_verified = false`.
- **Why it matters:** Self-service, with the server in control of roles and with no hint about who is already a customer.
- **Common mistake:** Trusting fields of the form for roles or flags.

#### One-time tokens: password reset and verification (02.10, 02.11)

- **What you see:** Links with `?token=` in the mails; "This link is not valid" for a used, expired or foreign link.
- **What the application stores:** SHA-256 of the token, its purpose, the user, the expiry time and when it was used.
- **Why it matters:** Possession of the mailbox replaces the password, so the token must be as strong as a password and much shorter-lived.
- **Common mistake:** Guessable tokens, tokens in clear text, tokens that work twice, links built from the `Host` header.

#### CSRF token (02.12)

- **What you see:** `<input type="hidden" name="_csrf">` in every form; 403 without it.
- **What Spring stores:** A random token in the session; the page shows it masked with a new random value each time.
- **Why it matters:** Cookies are sent with every request to our site, even with requests another site causes. The token proves the request came from our page.
- **Common mistake:** Disabling CSRF for a session-based website. Module 15 shows when it is really safe.

### The life of an account

```mermaid
flowchart TB
    NEW["Registered<br/>email_verified = false<br/>login: DisabledException"] -- "opens the verification link" --> ACTIVE["Active<br/>can log in"]
    NEW -- "completes a password reset" --> ACTIVE
    ACTIVE -- "logs in with the form" --> FULL["Logged in with the password<br/>fullyAuthenticated"]
    FULL -- "remember me ticked" --> REM["Remembered browser<br/>row in persistent_logins"]
    REM -- "session gone, cookie used" --> RML["Logged in by remember-me<br/>authenticated, not fully"]
    FULL -- "logout" --> ACTIVE
    RML -- "logout, password reset or change" --> ACTIVE
    ACTIVE -- "administrator: enabled = false" --> OFF["Disabled<br/>DisabledException"]
    ACTIVE -- "account_locked = true" --> LOCK["Locked<br/>LockedException (module 12)"]
```

*Figure 7.1 - State diagram of an account and its logins.*

Two kinds of state are mixed here on purpose: the account (registered, active, disabled, locked) lives in `app_user`; the login (full, remembered) lives in the session and in `persistent_logins`. A password reset touches both: it activates an unverified account and forgets every remembered browser.

> **Checkpoint #8**
>
> **Question.** In Figure 7.1, gina moves from "Registered" to "Active" through a password reset, without opening a verification link. Is that a security hole?
>
> **Answer.** No. Verification proves that the person can read mails sent to the address. A completed reset proves exactly the same: the reset link was sent to that address and used once. `PasswordResetService.resetPassword` therefore also calls `markEmailVerified()`; `aResetAlsoVerifiesTheAddress` tests it.

## 8. Source Code Deep Dive

### Component diagram

```mermaid
flowchart TB
    SC["SecurityConfig<br/>one SecurityFilterChain"] --> LSH["LoginSuccessHandler"]
    SC --> LFH["LoginFailureHandler"]
    SC --> PTR["PersistentTokenRepository<br/>RememberMeConfig"]
    LSH --> UAS["UserAccountService"]
    JUDS["JpaUserDetailsService"] --> REPO["UserAccountRepository"]
    UAS --> REPO
    RC["RegistrationController"] --> RS["RegistrationService"]
    PRC["PasswordResetController"] --> PRS["PasswordResetService"]
    AC["AccountController"] --> PCS["PasswordChangeService"]
    RS --> ATS["AccountTokenService"]
    PRS --> ATS
    RS --> MAILER["Mailer / LoggingMailer"]
    PRS --> MAILER
    PRS --> PTR
    PCS --> PTR
    ATS --> TREPO["AccountTokenRepository"]
    RS --> REPO
    PRS --> REPO
    PCS --> REPO
```

*Figure 8.1 - Component diagram. Security configuration on top, the account flows in the middle, the repositories at the bottom.*

The security classes depend on the user repository, never on the account flows. The account flows depend on the token service and the mailer, and on the remember-me repository only to forget browsers. Nothing depends on the controllers.

### Database ER diagram

```mermaid
erDiagram
    APP_USER ||--o{ APP_USER_AUTHORITY : has
    APP_USER ||--o{ ACCOUNT_TOKEN : receives
    APP_USER {
        bigint id PK
        varchar username UK
        varchar email UK
        varchar password
        boolean enabled
        boolean account_locked
        boolean email_verified
        timestamp last_login_at
    }
    APP_USER_AUTHORITY {
        bigint user_id FK
        varchar authority
    }
    ACCOUNT_TOKEN {
        bigint id PK
        varchar token_hash UK
        varchar purpose
        bigint user_id FK
        timestamp expires_at
        timestamp used_at
    }
    PERSISTENT_LOGINS {
        varchar series PK
        varchar username
        varchar token
        timestamp last_used
    }
```

*Figure 8.2 - The four tables. persistent_logins belongs to Spring Security and is linked by user name only.*

### SecurityConfig

**Purpose.** The one `SecurityFilterChain` of the website. **Responsibilities.** URL rules, form login with our page and handlers, logout, remember-me, the access-denied page. **Dependencies.** The two handlers, the `PersistentTokenRepository`, the `UserDetailsService` (for remember-me) and `BookshopProperties`, all injected into the `@Bean` method. **Lifecycle.** Runs once at start-up; `http.build()` creates the filters. **Design decisions.** No `csrf()` line: the default is the protection we want, and a missing line cannot be misconfigured. Rules from specific to general, ending with `anyRequest().authenticated()`: deny by default.

### LoginSuccessHandler and LoginFailureHandler

**Purpose.** The two decisions after the manager answers. **Lifecycle.** Singletons; called by the `UsernamePasswordAuthenticationFilter` for every login attempt, so they hold no request state in fields. **Methods.** `onAuthenticationSuccess` records the login, cleans the session, then delegates to the saved-request logic; `determineTargetUrl` chooses by role. `onAuthenticationFailure` logs the exception class, keeps the user name, redirects. **Design decisions.** The success handler extends Spring's class to keep the saved request; the failure handler implements the interface from scratch because we want *less* than the default (no exception in the session). The failure handler logs to a logger under `...events`, so one logging level controls all security lines.

### JpaUserDetailsService

**Purpose.** The bridge from `app_user` to Spring Security. **Responsibilities.** Load by exact user name; translate flags (`enabled && email_verified` into `enabled`, `account_locked` into `accountNonLocked`); store upgraded hashes. **Relationships.** Used by the `DaoAuthenticationProvider` (login) and by the remember-me services (to load the user of a cookie). **Design decisions.** It returns Spring's immutable `User`, not the entity: the object that goes into the session is small, serializable and detached from JPA. `readOnly = true` on the load lets Hibernate skip dirty checking.

### UserAccount and UserAccountRepository

**Purpose.** The users table as Java. **Methods.** Business methods instead of setters: `changePassword`, `markEmailVerified`, `recordLogin`, `canLogIn`. **Design decisions.** Authorities as an `@ElementCollection` of strings, loaded eagerly and sorted, because every login needs them and they are few. The constructor takes an already *encoded* password: the entity cannot be created with a clear-text one by accident.

### AccountTokenService, AccountToken, TokenPurpose

**Purpose.** Every one-time token of the application. **Methods.** `issue` (cancel older tokens, create 32 random bytes, store the hash, return the clear text once), `peek` (is it usable?), `consume` (use it once), `hash` (SHA-256, hex). **Lifecycle.** A token lives from `issue` to `consume` or `expires_at`; rows are kept for auditing. **Design decisions.** One service for both flows, separated by `TokenPurpose`, so the security rules are written once. A `Clock` bean instead of `Instant.now()` makes expiry testable. Very long input is rejected before hashing.

### RegistrationService, PasswordResetService, PasswordChangeService

**Purpose.** The account flows. **Responsibilities.** Registration: uniqueness, hashing, the verification mail, the notice for a taken address. Reset: the mail, the new hash, verification as a side effect, forgetting remembered browsers. Change: check the current password, store the new one, forget the other browsers. **Design decisions.** Every method is `@Transactional`: the new password and the spent token are written together or not at all. Results that the page must not reveal (unknown address) are not even returned to the controller.

### Mailer and LoggingMailer

**Purpose.** Send a mail without the flows knowing how. **Design decisions.** `LoggingMailer` is a development tool: it writes the links to the log so the tutorial runs without a mail server, and keeps the last 50 mails for the tests. Chapter 11 explains why this class must never reach production.

### Controllers and forms

Each controller is thin: bind and validate a form record, call one service method, choose a view or a redirect. Forms are records with Bean Validation; cross-field rules are `@AssertTrue` methods (`isPasswordConfirmed`). Every successful POST ends in a redirect (Post/Redirect/Get), so a browser reload does not send the form twice. `CurrentUserAdvice` adds `loggedIn`, `username` and `isAdmin` to every model for the navigation bar. `MeApiController` is the one JSON endpoint, used by tests, Postman and Swagger UI.

## 9. Spring Security Internals

### The filter chain

| # | Filter |
|---|---|
| 1 | `DisableEncodeUrlFilter` |
| 2 | `WebAsyncManagerIntegrationFilter` |
| 3 | **`SecurityContextHolderFilter`** |
| 4 | `HeaderWriterFilter` |
| 5 | **`CsrfFilter`** |
| 6 | **`LogoutFilter`** |
| 7 | **`UsernamePasswordAuthenticationFilter`** |
| 8 | **`RequestCacheAwareFilter`** |
| 9 | `SecurityContextHolderAwareRequestFilter` |
| 10 | **`RememberMeAuthenticationFilter`** |
| 11 | `AnonymousAuthenticationFilter` |
| 12 | **`ExceptionTranslationFilter`** |
| 13 | **`AuthorizationFilter`** |

*The website's chain, 13 filters. Green: the filters of this module. With loginPage(...) the two page-generating filters of Step 1 are gone. 5 refuses forms without token; 6 handles POST /logout; 7 handles POST /login; 8 replays the saved request; 10 logs in from the cookie; 12 turns refusals into a redirect or the 403 page. Bold: the filters used in this tutorial.*

*Figure 9.1 - Filter chain of the website.*

The order explains several rows of Chapter 6: the `CsrfFilter` (5) runs before the login filter (7), so a login without a token is refused before the password is checked. The remember-me filter (10) runs after the session was loaded (3): it only acts when the session has no login.

### Request flow: from a refused page to the login and back

```mermaid
flowchart TB
    R1["GET /account, anonymous"] --> AZ1["AuthorizationFilter: denied"]
    AZ1 --> ETF["ExceptionTranslationFilter<br/>HttpSessionRequestCache.saveRequest"]
    ETF --> EP["LoginUrlAuthenticationEntryPoint<br/>302 /login"]
    EP --> R2["GET /login: LoginPageController"]
    R2 --> R3["POST /login"]
    R3 --> CSRF["CsrfFilter: token ok"]
    CSRF --> UPF["UsernamePasswordAuthenticationFilter<br/>attemptAuthentication"]
    UPF --> SAS["SessionAuthenticationStrategy<br/>new session id, new CSRF token"]
    SAS --> REPO["SecurityContextRepository.saveContext<br/>session attribute SPRING_SECURITY_CONTEXT"]
    REPO --> RMS["RememberMeServices.loginSuccess"]
    RMS --> SH["LoginSuccessHandler<br/>302 /account?continue"]
    SH --> R4["GET /account?continue"]
    R4 --> RCF["RequestCacheAwareFilter<br/>matches and removes the saved request"]
    RCF --> AZ2["AuthorizationFilter: allowed"]
```

*Figure 9.2 - Request flow of a login with a saved request.*

Four requests make one login. The saved request is written by the `ExceptionTranslationFilter` and read twice: by the success handler (to choose the redirect) and by the `RequestCacheAwareFilter` (which removes it when the browser comes back with `?continue`).

### Security flow: inside POST /login

```mermaid
flowchart TB
    F["UsernamePasswordAuthenticationFilter"] --> T["UsernamePasswordAuthenticationToken.unauthenticated<br/>username, password"]
    T --> PM["ProviderManager"]
    PM --> DAP["DaoAuthenticationProvider"]
    DAP --> L["JpaUserDetailsService.loadUserByUsername<br/>select from app_user"]
    L -- "not found" --> BC["BadCredentialsException<br/>user not found is hidden"]
    L --> PRE["pre-checks: locked? disabled? expired?"]
    PRE -- "fails" --> LE["LockedException / DisabledException"]
    PRE --> PW["PasswordEncoder.matches"]
    PW -- "no" --> BC
    PW --> UP["upgradeEncoding? updatePassword"]
    UP --> OK["authenticated token<br/>authorities + FACTOR_PASSWORD"]
    BC --> FH["LoginFailureHandler"]
    LE --> FH
    OK --> SH["session strategy, context saved,<br/>remember-me, LoginSuccessHandler"]
```

*Figure 9.3 - Security flow of a form login.*

The pre-checks before the password are the reason for the neutral message of Step 4. `FACTOR_PASSWORD` is added by Spring Security 7 to every password login; a remember-me login has no factor authority, which is one more way to tell the two apart.

### Sequence: a remembered browser

```mermaid
sequenceDiagram
    participant B as Browser
    participant RMF as RememberMeFilter
    participant S as RememberMeServices
    participant DB as persistent_logins
    participant U as JpaUserDetailsService
    B->>RMF: GET /account, cookie remember-me
    RMF->>S: autoLogin
    S->>DB: getTokenForSeries(series)
    DB-->>S: alice, token, last_used
    S->>S: compare token, check expiry
    S->>DB: updateToken(series, newToken)
    S->>U: loadUserByUsername(alice)
    U-->>S: UserDetails, flags checked
    S-->>RMF: RememberMeAuthenticationToken
    RMF->>RMF: authenticate, save context
    RMF-->>B: page, Set-Cookie remember-me=new
```

*Figure 9.4 - Sequence of a remember-me login with persistent tokens.*

If the token in the cookie differs from the row while the series matches, `autoLogin` deletes every row of the user (`removeUserTokens`) and throws `CookieTheftException`. The user's flags are checked again on every remember-me login: a locked or disabled account cannot come back through an old cookie.

### How the CsrfFilter decides

```java
// simplified from CsrfFilter.doFilterInternal
DeferredCsrfToken deferred = tokenRepository.loadDeferredToken(request, response);   // session attribute
requestHandler.handle(request, response, deferred::get);   // exposes the masked token as request attribute _csrf
if (!requireCsrfProtectionMatcher.matches(request)) {      // GET, HEAD, TRACE, OPTIONS
    chain.doFilter(request, response);
    return;
}
CsrfToken expected = deferred.get();
String actual = requestHandler.resolveCsrfTokenValue(request, expected);   // _csrf parameter or X-CSRF-TOKEN header, unmasked
if (!equalsConstantTime(expected.getToken(), actual)) {
    accessDeniedHandler.handle(request, response, new InvalidCsrfTokenException(expected, actual));   // our 403 page
    return;
}
chain.doFilter(request, response);
```

Thymeleaf reads the request attribute `_csrf` (through `CsrfRequestDataValueProcessor`) to write the hidden field. The token is *deferred*: a page without a form does not create one, and no session is created just for CSRF.

### Exception handling: who writes which answer

| Situation | Decided by | Answer |
| --- | --- | --- |
| Anonymous on a protected page | `ExceptionTranslationFilter` -> `LoginUrlAuthenticationEntryPoint` | 302 `/login` |
| Remembered user on a `fullyAuthenticated()` page | same; the trust resolver sees remember-me | 302 `/login` |
| Logged-in user without the role | `ExceptionTranslationFilter` -> `AccessDeniedHandlerImpl` (error page) | 403, forward to `/access-denied` |
| Missing or wrong CSRF token | `CsrfFilter` -> the same access denied handler | 403, `/access-denied` |
| Wrong credentials, disabled, locked | `UsernamePasswordAuthenticationFilter` -> `LoginFailureHandler` | 302 `/login?error` |
| Stolen remember-me cookie | `RememberMeAuthenticationFilter` rethrows `CookieTheftException` | error page; all remembered browsers forgotten |

Session management in depth (timeouts, several sessions per user, the session registry) is module 11; the full CSRF story is module 15.

## Part 4 · Produce

What goes wrong in real projects, what changes in production, and what interviewers ask about form login.

## 10. Common Mistakes

### 1 · Disabling CSRF because a form returns 403

> **❌ Wrong approach**
>
> ```java
http.csrf(csrf -> csrf.disable());   // "the registration form did not work"
```

**Why it happens.** A hand-written form with `action="/register"` instead of `th:action` has no token and gets 403. Disabling CSRF makes the symptom go away. **Risk.** Every form of the website can now be submitted by any other website with the customer's session: newsletter, address, password change, logout, and login CSRF.

> **✅ Correct approach**
>
> ```xml
<form th:action="@{/register}" th:object="${form}" method="post">   <!-- th:action adds _csrf -->
```

**Verification.** `everyPublicFormCarriesTheToken` and `registeringNeedsTheCsrfToken`.

### 2 · Telling the user why the login failed

> **❌ Wrong approach**
>
> ```xml
<p th:if="${param.error}" th:text="${session.SPRING_SECURITY_LAST_EXCEPTION.message}"></p>
<!-- "User account is locked", "User is disabled", "Bad credentials" -->
```

**Why it happens.** It looks helpful, and many old examples do it. **Risk.** The account checks run before the password check: anybody learns which accounts exist, which are locked and which are not activated, without knowing a single password.

> **✅ Correct approach**
>
> ```text
log.info("LOGIN failed: user={} reason={}", username, exception.getClass().getSimpleName());
redirectStrategy.sendRedirect(request, response, "/login?error");   // one message on the page
```

**Verification.** `everyFailureRedirectsToTheSamePage` checks five reasons, the same page and the log line.

### 3 · A custom failure handler and a login page that is not public

> **❌ Wrong approach**
>
> ```text
.authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
.formLogin(form -> form.loginPage("/login").failureHandler(loginFailureHandler).permitAll())
```

**Why it happens.** `formLogin(...).permitAll()` looks like "the login page is public". It opens the exact URLs `/login` and Spring's own failure URL, compared *with* the query string. Our handler redirects to `/login?error`, which is now not opened. **Risk.** After a failed login the browser is sent to the login page again without the error message, and `/login?error` is stored as the saved request: the next successful login lands on `/login?error&continue`. This bug was found by the Postman run of this tutorial, not by MockMvc, because MockMvc's `.param("error", "")` is not a query string.

> **✅ Correct approach**
>
> ```java
.requestMatchers("/login").permitAll()     // path matcher: /login with any query string
```

**Verification.** `theLoginPageWithAQueryStringIsPublicToo` uses `get("/login?error")`, a real query string.

### 4 · Logout with a link

> **❌ Wrong approach**
>
> ```xml
<a href="/logout">Log out</a>
```

**Why it happens.** Links are easier to style than forms. **Risk.** With CSRF on, `GET /logout` does not log out at all: the user believes they are logged out on a shared computer, and the next person continues the session. With CSRF off, any website can log users out with an image tag.

> **✅ Correct approach**
>
> ```xml
<form th:action="@{/logout}" method="post"><button type="submit" class="link">Log out</button></form>
```

**Verification.** `getShowsTheConfirmationPageAndDoesNotLogOut` and `postWithTokenLogsOut`.

### 5 · Sensitive pages open to remembered logins

> **❌ Wrong approach**
>
> ```java
.requestMatchers("/account/**").authenticated()   // includes /account/password
```

**Why it happens.** `authenticated()` is the rule everybody knows. **Risk.** A copied remember-me cookie, valid for 14 days, is enough to change the password and lock the real owner out for good.

> **✅ Correct approach**
>
> ```java
.requestMatchers("/account/password").fullyAuthenticated()
.anyRequest().authenticated()
```

**Verification.** `sensitivePagesNeedTheRealPassword` and the `rememberedMatrix` rows.

### 6 · A second UserDetailsService bean

> **❌ Wrong approach**
>
> ```java
@Bean
InMemoryUserDetailsManager userDetailsService() { ... }   // left over from module 01

@Service
public class JpaUserDetailsService implements UserDetailsService { ... }
```

**Why it happens.** The old configuration is not deleted when the new one is added. **Risk.** Spring Security finds two candidates, configures neither, and logs a warning that is easy to miss. Every login fails, or, with a hand-built manager, the wrong store is used.

> **✅ Correct approach**
>
> Exactly one `UserDetailsService` bean. If you really need two stores, build the providers yourself (01.07, 01.08).

**Verification.** `ourServiceIsTheOneSpringSecurityUses`.

### 7 · Reset links built from the request

> **❌ Wrong approach**
>
> ```text
String link = ServletUriComponentsBuilder.fromCurrentContextPath()
        .path("/password/reset").queryParam("token", token).toUriString();
```

**Why it happens.** It works on every environment without configuration. **Risk.** Host header injection: the attacker requests a reset for the victim with `Host: evil.example`. The victim receives a real mail from the shop with a link to `evil.example/password/reset?token=...`; one click hands the token to the attacker.

> **✅ Correct approach**
>
> ```text
properties.baseUrl() + "/password/reset?token=" + token     // bookshop.base-url, configured per environment
```

**Verification.** `aKnownAddressGetsALink` expects `http://localhost:8080/...`, the configured value, although MockMvc's host is `localhost` without a port.

### 8 · Weak one-time tokens

> **❌ Wrong approach**
>
> ```text
String token = UUID.randomUUID().toString();          // or user.getId() + "-" + System.currentTimeMillis()
tokenRepository.save(new ResetToken(token, user));    // clear text, no expiry, usable again
```

**Why it happens.** It looks random enough, and it is quick to write. **Risk.** Predictable tokens can be guessed; clear-text tokens leak with every backup; tokens without expiry or single use work from an old mail forever.

> **✅ Correct approach**
>
> ```text
byte[] bytes = new byte[32];
RANDOM.nextBytes(bytes);                                                   // SecureRandom
String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
tokens.save(new AccountToken(hash(token), purpose, user, now.plus(validity)));   // SHA-256, expiry
// consume(): purpose matches, not used, not expired; then used_at = now
```

**Verification.** `AccountTokenServiceTests`, `theLinkWorksOnlyOnce`, `anExpiredLinkDoesNotWork`, `onlyTheNewestLinkWorks`.

## 11. Production Considerations

### Security risks and best practices

- **HTTPS everywhere.** The login form sends the password, and the session and remember-me cookies are as good as the password. Serve every page over TLS and mark the cookies `Secure` (`server.servlet.session.cookie.secure=true`, `rememberMe(r -> r.useSecureCookie(true))`).
- **Cookies.** Keep `HttpOnly` (the default for both cookies). Add `SameSite=Lax` as a second defence against CSRF (module 15).
- **No enumeration.** One message for failed logins, the same page for registration with a known address and for reset requests. Usernames that are visible on the site may be reported as taken.
- **Brute force.** This tutorial has no lockout or rate limit. Before going live, add them: module 12 (failed login tracking, lockout, rate limiting, CAPTCHA).
- **Password policy.** At least 12 characters, no composition rules, check against known-breached passwords (module 12.04, `CompromisedPasswordChecker`).
- **Tokens.** 256 random bits, hashed, short-lived, single-use, one purpose, newest only; links from a configured base URL.
- **Remember-me.** Persistent tokens, not the signed cookie; forget all browsers on password change and reset; `fullyAuthenticated()` for sensitive pages.

### Performance

BCrypt costs about 100 ms per login by design; that is fine for people and a natural brake on guessing. A remember-me login costs two database writes (token rotation) and one read. The user lookup is one query with a join for the authorities; the unique index on `username` keeps it fast. One-time tokens are found through the unique index on `token_hash`.

### Scalability

The session lives in the memory of one server. With several instances, use sticky sessions or Spring Session with JDBC or Redis (module 11.09, 11.10); the CSRF token lives in the session too and moves with it. Remember-me tokens are already in the database and work on every instance. Two requests with the same remember-me cookie at the same moment (two browser tabs after a restart) can look like theft; module 11 discusses the trade-offs.

### Observability, logging and monitoring

- Log: successful and failed logins with the reason, logouts, remember-me logins, reset requests, verifications. Count failures per user and per IP address for alerts (module 29).
- Never log: passwords, CSRF tokens, session ids, remember-me cookies, one-time tokens or the links that contain them.
- **The `LoggingMailer` breaks that rule on purpose**, so the tutorial runs without a mail server. Replace it with a real `Mailer` before production, and add a test that fails if `LoggingMailer` is active in the production profile.

### Containerization and cloud deployment

```mermaid
flowchart TB
    U["Customers' browsers"] --> LB["Load balancer / reverse proxy<br/>TLS, HSTS"]
    LB --> A1["bookshop instance 1"]
    LB --> A2["bookshop instance 2"]
    A1 --> SS[("Session store<br/>Spring Session: JDBC or Redis")]
    A2 --> SS
    A1 --> DB[("Database<br/>users, tokens, persistent_logins")]
    A2 --> DB
    A1 --> MAIL["Mail service<br/>SMTP or API"]
    A2 --> MAIL
```

*Figure 11.1 - Deployment diagram of the website in production.*

The Docker image of this tutorial keeps H2 in a volume (`/app/data`), which is fine for trying it out. In production, use a real database (PostgreSQL, with Flyway unchanged), configure `BOOKSHOP_BASE_URL` per environment, and let the proxy forward the original scheme and host (`server.forward-headers-strategy=framework`) so redirects use `https`.

### Configuration and secrets

Database credentials, the mail service's API key and the base URL come from the environment, never from `application.properties` in the repository (module 30). The seed users of `V4__seed_users.sql` are tutorial data: a production database starts with one administrator created by an operator, not with known passwords.

### Maintenance and upgrades

Every schema change is a new Flyway script; never edit a script that already ran (Flyway's checksum would stop the application). When the password encoder's default changes in a future Spring Security version, `UserDetailsPasswordService` upgrades hashes at the next login. The table `persistent_logins` belongs to Spring Security: check the release notes of major versions for changes to `JdbcTokenRepositoryImpl`. Delete used and expired rows of `account_token` with a scheduled job after the retention period.

## 12. Interview Preparation

### Beginner questions

**1. What does formLogin() do?**

**Short answer:** It lets people log in with an HTML form and keeps the login in the session.

**Detailed explanation:** It adds a filter for `POST /login`, an entry point that redirects to the login page, a request cache for the page the user wanted, and default pages unless `loginPage(...)` is set.

**Real-world context:** Every server-rendered website with a login: shops, admin consoles, intranets.

**2. Why does a browser get a redirect and not a 401?**

**Short answer:** Because a person needs a login page, not a status code.

**Detailed explanation:** The entry point of form login is `LoginUrlAuthenticationEntryPoint`; HTTP Basic's entry point sends 401 with `WWW-Authenticate`, which makes the browser show its own dialog.

**Real-world context:** APIs answer 401 (module 01, 03); websites redirect.

**3. What is the hidden _csrf field?**

**Short answer:** A secret per session that proves the form came from our own page.

**Detailed explanation:** The `CsrfFilter` refuses POST, PUT, PATCH and DELETE without it. Other websites cannot read our pages, so they cannot know it.

**Real-world context:** Every Spring MVC or Thymeleaf form; `th:action` adds it.

**4. What is "remember me"?**

**Short answer:** A long-lived cookie that logs the browser in again when the session is gone.

**Detailed explanation:** The `RememberMeAuthenticationFilter` reads the cookie when the session has no login and creates a `RememberMeAuthenticationToken`.

**Real-world context:** "Stay signed in" boxes on shops and mail services.

### Intermediate questions

**5. How do you send administrators to a different page after login?**

**Short answer:** Extend `SavedRequestAwareAuthenticationSuccessHandler` and override `determineTargetUrl`.

**Detailed explanation:** Extending keeps the saved request; overriding the target method only changes the case without one. Compute the target from authorities, not from parameters.

**Real-world context:** Dashboards per role in back-office tools.

**6. Why one error message for every failed login?**

**Short answer:** To avoid user enumeration.

**Detailed explanation:** The `DaoAuthenticationProvider` checks locked and disabled before the password; a specific message would reveal the account state to anybody.

**Real-world context:** OWASP Authentication Cheat Sheet; ASVS V2.

**7. authenticated() versus fullyAuthenticated()?**

**Short answer:** The second refuses remember-me logins.

**Detailed explanation:** A refused remembered user is redirected to the login page, not given 403, because a password login could change the decision.

**Real-world context:** "Please enter your password again" before changing the email or password.

**8. How does Spring Security use a JPA user table?**

**Short answer:** Through one `UserDetailsService` bean that loads a user by name.

**Detailed explanation:** Spring builds the `DaoAuthenticationProvider` from it and the `PasswordEncoder`; implementing `UserDetailsPasswordService` as well enables hash upgrades.

**Real-world context:** Almost every application with its own user table.

### Senior questions

**9. Hash-based versus persistent remember-me tokens: which and why?**

**Short answer:** Persistent, when revocation and theft detection matter.

**Detailed explanation:** The signed cookie is stateless but cannot be revoked per browser; it dies only with its expiry or a password change. Persistent tokens rotate on every use, are deleted at logout and reset, and a reused old token reveals theft.

**Real-world context:** Banks often forbid remember-me entirely; shops use persistent tokens plus re-authentication for sensitive actions.

**10. Design a password reset.**

**Short answer:** Mailed single-use link with a random token, stored hashed, short expiry.

**Detailed explanation:** 256 bits from a CSPRNG; SHA-256 in the database; one purpose; 15 to 60 minutes; newest only; same response for every address; link from a configured base URL; after the reset, revoke remember-me tokens and ideally other sessions; do not log in automatically.

**Real-world context:** OWASP Forgot Password Cheat Sheet.

**11. Why does the login form need a CSRF token?**

**Short answer:** Login CSRF.

**Detailed explanation:** An attacker can log the victim into the attacker's account; the victim then stores data that the attacker reads. The token also changes at login (`CsrfAuthenticationStrategy`), so a token known before is useless after.

**Real-world context:** Search histories and saved cards were collected this way in real incidents.

### Architect questions

**12. Should we build registration and password reset at all?**

**Short answer:** Only if no identity provider fits.

**Detailed explanation:** Every account flow is attack surface: enumeration, token handling, mail delivery, rate limits, MFA. An identity provider (Keycloak, Entra ID, Auth0) or social login centralises them. Build your own when the business needs full control or no provider is allowed.

**Real-world context:** Modules 08 and 10 replace this flow with OAuth2.

**13. How does form login scale to many instances?**

**Short answer:** Externalise the session, keep remember-me in the database.

**Detailed explanation:** Spring Session with JDBC or Redis shares the session (and its CSRF token and saved request). Persistent tokens are already shared. Watch for concurrent remember-me use after a deploy, and for cookie settings behind the proxy.

**Real-world context:** Module 11.

**14. Where does the user model live: in Spring Security's UserDetails or in your own entity?**

**Short answer:** In your own entity, translated by the `UserDetailsService`.

**Detailed explanation:** The domain model changes for business reasons, the security model for security reasons. A translator keeps JPA entities out of the session and lets either side change. `JdbcUserDetailsManager` is fine when there are no business fields.

**Real-world context:** The same split returns with OAuth2 users (module 08.09).

## Part 5 · Practice

Change the website, break it, fix it, extend it. Then the summary, further reading and what comes next.

## 13. Hands-On Exercises

Each exercise starts from the finished project. Run `./mvnw test` before and after; undo the changes of an exercise before starting the next one. Delete the `data` folder to get a fresh database.

#### Exercise 1 · The page that redirects to itself (Break)

**Goal.** See mistake 3 of Chapter 10.

**Hints.** Remove `.requestMatchers(LOGIN_PAGE).permitAll()` from `SecurityConfig`. Log in with a wrong password in the browser, then with the right one.

**Expected result.** After the failure the page shows no error message, and after the success you land on `/login?error&continue`. `theLoginPageWithAQueryStringIsPublicToo` fails. Put the line back.

#### Exercise 2 · Switch CSRF off and forge a form (Break)

**Goal.** Watch a cross-site request succeed.

**Hints.** Add `.csrf(csrf -> csrf.disable())`. Log in as alice in the browser. Save this as `mallory.html` on your desktop and open it in the same browser: `<form action="http://localhost:8080/account/newsletter" method="post"></form><script>document.forms[0].submit()</script>`.

**Expected result.** The bookshop answers "You are now subscribed", although alice never clicked. With CSRF on (undo), the same page gets the access-denied page. Note: modern browsers' `SameSite=Lax` default may already block it for cross-site POSTs; that is the defence in depth of module 15, not a reason to disable CSRF.

#### Exercise 3 · A welcome message with the last login (Modify)

**Goal.** Use the data the success handler stores.

**Hints.** `last_login_at` is overwritten at every login. Change `UserAccount.recordLogin` to keep the previous value in a new column `previous_login_at` (a new Flyway script `V5__...`), and show "Your last visit was ..." on the account page.

**Expected result.** The first login shows nothing, the second shows the time of the first. Never edit `V1`: Flyway would refuse to start because of the checksum.

#### Exercise 4 · An open redirect (Fix)

**Goal.** Recognise and close an open redirect.

**Hints.** A colleague adds to `LoginSuccessHandler`: `setTargetUrlParameter("next")`. Log in with `POST /login?next=https://evil.example`.

**Expected result.** The browser is sent to `evil.example` after a real login on our page: the perfect phishing chain. Fix it by removing the line, or by accepting only relative paths that start with a single `/` and checking them against a list of allowed pages. Write a test for the fix.

#### Exercise 5 · Logout everywhere (Extend)

**Goal.** A button "log out on all devices" on the account page.

**Hints.** A `POST /account/logout-everywhere` (with token) that calls `persistentTokenRepository.removeUserTokens(username)`, then redirects to `/logout`'s confirmation or logs out the current session with `SecurityContextLogoutHandler`.

**Expected result.** A remember-me cookie of another browser no longer works. Other *sessions* still work: ending them needs the `SessionRegistry` of module 11.06.

#### Exercise 6 · Mail with a real SMTP server (Extend)

**Goal.** Replace the `LoggingMailer`.

**Hints.** Add `spring-boot-starter-mail` and a `SmtpMailer implements Mailer` with `JavaMailSender`. Run Mailpit in Docker (`docker run -p 1025:1025 -p 8025:8025 axllent/mailpit`), set `spring.mail.host=localhost` and `spring.mail.port=1025`. Use `@Profile` to choose the mailer.

**Expected result.** The verification mail appears in Mailpit's inbox at `http://localhost:8025`; the tests still use `LoggingMailer`.

#### Exercise 7 · A remember-me cookie that survives logout (Break)

**Goal.** Understand what the persistent repository adds.

**Hints.** Remove `.tokenRepository(persistentTokenRepository)` and add `.key("change-me")`: Spring now uses the signed cookie. Log in with "remember me", copy the cookie, log out, and call `/api/me` with the copy.

**Expected result.** After logout the copied cookie still logs in: the server has no row to delete. `logoutForgetsTheRememberedBrowser` and the theft test fail. Undo.

#### Exercise 8 · Change the email address safely (Extend)

**Goal.** Combine Steps 6, 10 and 11.

**Hints.** A form on `/account/email` (rule `fullyAuthenticated()`), a new `TokenPurpose.CHANGE_EMAIL`, a `pending_email` column, and a mail with a link to the *new* address. Only the link changes `email`. Send a notice to the old address too.

**Expected result.** A remembered browser is sent to the login page; the address changes only after the link in the new mailbox is opened; a verification or reset token does not work for it.

### Solutions

**Exercise 1:** `formLogin().permitAll()` compares URLs with their query string; `requestMatchers("/login")` compares paths. **Exercise 2:** the forged POST carries alice's session cookie but no token; only the token tells the requests apart. **Exercise 4:** `AbstractAuthenticationTargetUrlRequestHandler` redirects to whatever `next` contains; the safe version validates with `UriComponentsBuilder.fromUriString(next).build()`: no scheme, no host, path in an allow-list. **Exercise 5:** `removeUserTokens` is the same call the password reset uses. **Exercise 7:** `TokenBasedRememberMeServices` only checks the signature, the expiry and the user's password hash; logout cannot revoke a copy. **Exercise 8:** reuse `AccountTokenService.issue(user, CHANGE_EMAIL, Duration.ofHours(1))`; on `consume`, move `pending_email` to `email` and set `email_verified = true`.

## 14. Summary

### Back to the bookshop

The product owner's list is done. The login page is the shop's own, with links for registration, password reset and a lost verification mail. alice returns to the page she wanted, bob starts on the admin page, and every login is recorded. A failed login says the same thing to everybody and the real reason to support. Logout ends the session and deletes the cookies. "Remember me" keeps customers logged in for two weeks, but the password page still asks for the password, and a stolen cookie is detected. The users live in a database, new customers register themselves, prove their address, and reset forgotten passwords with links that work once. And the hidden `_csrf` field stays in every form, because it is what makes a form from our page different from a form from Mallory's.

### What was learned

- Form login is a conversation: entry point, login page, login filter, session, saved request.
- Our own page replaces the generated one; the filter that checks the form stays.
- Success and failure handlers decide what happens after the manager's answer.
- Logout is a POST with a token and a list of handlers.
- Remember-me with persistent tokens can be revoked and detects theft; `fullyAuthenticated()` protects sensitive pages.
- Users in a database need only one `UserDetailsService` to be used at login.
- One-time tokens follow strict rules: random, hashed, one purpose, short-lived, single-use.
- CSRF tokens protect every state change of a cookie-based website, including login and logout.

### Key takeaways

1. Never tell a visitor why a login failed, or whether an address is registered.
2. Never let a GET change state; never disable CSRF for a website with a session.
3. Treat every link in a mail like a password.
4. A remembered login is weaker than a password login.
5. Flyway owns the schema; one translator owns the mapping to Spring Security.

### Important classes

`UsernamePasswordAuthenticationFilter`, `LoginUrlAuthenticationEntryPoint`, `HttpSessionRequestCache`, `SavedRequestAwareAuthenticationSuccessHandler`, `AuthenticationFailureHandler`, `LogoutFilter`, `PersistentTokenBasedRememberMeServices`, `JdbcTokenRepositoryImpl`, `RememberMeAuthenticationToken`, `DaoAuthenticationProvider`, `UserDetailsService`, `UserDetailsPasswordService`, `CsrfFilter`, `HttpSessionCsrfTokenRepository`, `XorCsrfTokenRequestAttributeHandler`; ours: `LoginSuccessHandler`, `LoginFailureHandler`, `JpaUserDetailsService`, `AccountTokenService`, `RegistrationService`, `PasswordResetService`.

### Important annotations

`@Entity`, `@ElementCollection`, `@Transactional`, `@Valid`, `@NotBlank`, `@Email`, `@Size`, `@AssertTrue`, `@ConfigurationProperties`, `@ControllerAdvice`, `@ModelAttribute`, `@CurrentUser`.

### Important design patterns

- **Strategy:** success handler, failure handler, entry point, remember-me services, token repository, mailer: Spring Security asks an interface, we choose the implementation.
- **Template method:** `SavedRequestAwareAuthenticationSuccessHandler.determineTargetUrl`.
- **Adapter:** `JpaUserDetailsService` adapts our entity to `UserDetails`.
- **Post/Redirect/Get:** every successful form ends in a redirect.
- **Synchronizer token:** the CSRF token.

## 15. Further Reading

### Official Spring documentation

- Form Login: [docs.spring.io/spring-security/reference/servlet/authentication/passwords/form.html](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/form.html)
- Remember-Me Authentication: [docs.spring.io/spring-security/reference/servlet/authentication/rememberme.html](https://docs.spring.io/spring-security/reference/servlet/authentication/rememberme.html)
- Handling Logouts: [docs.spring.io/spring-security/reference/servlet/authentication/logout.html](https://docs.spring.io/spring-security/reference/servlet/authentication/logout.html)
- UserDetailsService: [docs.spring.io/spring-security/reference/servlet/authentication/passwords/user-details-service.html](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/user-details-service.html)
- DaoAuthenticationProvider: [docs.spring.io/spring-security/reference/servlet/authentication/passwords/dao-authentication-provider.html](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/dao-authentication-provider.html)
- Cross Site Request Forgery (servlet): [docs.spring.io/spring-security/reference/servlet/exploits/csrf.html](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html)
- Authentication Persistence and Session Management: [docs.spring.io/spring-security/reference/servlet/authentication/session-management.html](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html)
- Spring Boot, database initialization with Flyway: [docs.spring.io/spring-boot/how-to/data-initialization.html](https://docs.spring.io/spring-boot/how-to/data-initialization.html)

### OWASP

- Authentication Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html)
- Forgot Password Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html)
- Cross-Site Request Forgery Prevention Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html)
- Session Management Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html)
- Unvalidated Redirects and Forwards Cheat Sheet: [cheatsheetseries.owasp.org/cheatsheets/Unvalidated_Redirects_and_Forwards_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Unvalidated_Redirects_and_Forwards_Cheat_Sheet.html)
- ASVS, V2 Authentication and V3 Session Management: [owasp.org/www-project-application-security-verification-standard/](https://owasp.org/www-project-application-security-verification-standard/)

### RFCs and standards

- RFC 6265, HTTP State Management Mechanism (cookies): [www.rfc-editor.org/rfc/rfc6265](https://www.rfc-editor.org/rfc/rfc6265)
- RFC 4086, Randomness Requirements for Security: [www.rfc-editor.org/rfc/rfc4086](https://www.rfc-editor.org/rfc/rfc4086)
- NIST SP 800-63B, Digital Identity Guidelines, Authentication and Lifecycle Management: [pages.nist.gov/800-63-4/sp800-63b.html](https://pages.nist.gov/800-63-4/sp800-63b.html)

### Other trusted resources

- Thymeleaf and Spring Security integration (CSRF in forms): [www.thymeleaf.org/doc/articles/springsecurity.html](https://www.thymeleaf.org/doc/articles/springsecurity.html)
- Flyway documentation, migrations: [documentation.red-gate.com/flyway](https://documentation.red-gate.com/flyway)

## 16. Next Tutorial

### 03.01 JWT Fundamentals

Module 02 is complete. The bookshop has a website for people: its own login page, handlers, logout, remember-me, users in a database, self-service registration and password reset, and CSRF protection in every form. All of it rests on one idea: the server remembers the login in a session, and the browser carries a cookie.

That idea does not fit everybody. The new mobile app has no browser and no cookie jar; a partner's server calls the API from another domain; and with ten instances of the shop, a session in the memory of one of them is a problem. Module 03 replaces the session with a **token** the client carries: a JSON Web Token, signed by the shop, that says who the user is and how long it is valid. Tutorial 03.01 starts with what a JWT is, why it can be trusted without a database lookup, and what it costs. The users of this module stay: module 03 logs them in from the same table.

```mermaid
flowchart TB
    M1["Module 01<br/>Basic Authentication<br/>01.01 to 01.09"] --> A["02.01 Form Login<br/>the whole module 02"]
    A --> B["03.01 JWT Fundamentals"]
    B --> C["03.02 Claims"] --> D["03.03 Token Generation"]
    style A fill:#5fa035,color:#fff
    style B fill:#eef3ef,stroke:#5fa035,stroke-width:3px
```

*Figure 16.1 - Module 02 is complete; module 03 begins.*

> **A problem this project cannot handle yet**
>
> The mobile team wants to call `/api/me` from the app. They have no login page, no cookie jar, and they do not want a CSRF token. They ask for "a login endpoint that gives us something we can send with every request". The bookshop's session cannot do that. Module 03 can.

## Appendix A: Annotation Reference

#### @Entity, @Table, @Column

- **Purpose:** Map a class to a table and fields to columns.
- **Lifecycle:** Read by Hibernate at start-up; with `ddl-auto=validate` compared with the schema Flyway created.
- **Example:** `@Entity @Table(name = "app_user") public class UserAccount`
- **Common mistake:** A column length or name that differs from the SQL script: start-up fails with a validation error (which is good).
- **Related:** `@Id`, `@GeneratedValue`, `@Enumerated`.

#### @ElementCollection, @CollectionTable, @OrderBy

- **Purpose:** A collection of simple values (the authorities) in its own table.
- **Lifecycle:** Loaded with the owner (`fetch = EAGER`), written when the owner is saved.
- **Example:** `@ElementCollection(fetch = FetchType.EAGER) @CollectionTable(name = "app_user_authority", joinColumns = @JoinColumn(name = "user_id")) @OrderBy Set<String> authorities`
- **Common mistake:** Lazy loading and reading the collection outside the transaction: `LazyInitializationException` during login.
- **Related:** `@OneToMany` for collections of entities.

#### @ManyToOne, @JoinColumn, @Enumerated

- **Purpose:** A token belongs to a user; its purpose is stored as text.
- **Lifecycle:** The user is loaded lazily when the token is consumed, inside the transaction.
- **Example:** `@ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id") UserAccount user`
- **Common mistake:** `@Enumerated` without `EnumType.STRING`: the ordinal is stored, and reordering the enum changes the meaning of every row.
- **Related:** `@OneToMany(mappedBy = ...)`.

#### @Transactional

- **Purpose:** One database transaction around a service method.
- **Lifecycle:** Started before the method, committed after it (rolled back on a runtime exception). Changed entities are written at commit.
- **Example:** `@Transactional public boolean resetPassword(String token, String newPassword)`
- **Common mistake:** Calling a `@Transactional` method from the same class: the proxy is bypassed and there is no transaction. In tests, `@Transactional` rolls back each test.
- **Related:** `readOnly = true`.

#### @Valid, @ModelAttribute, BindingResult

- **Purpose:** Bind form fields to a record and validate it; collect errors instead of throwing.
- **Lifecycle:** Per request, before the controller method body.
- **Example:** `register(@Valid @ModelAttribute("form") RegistrationForm form, BindingResult errors)`
- **Common mistake:** Putting `BindingResult` anywhere but directly after the validated parameter: Spring throws instead of filling it.
- **Related:** `th:object`, `th:field`, `th:errors`.

#### @NotBlank, @Email, @Size, @Pattern, @AssertTrue

- **Purpose:** Bean Validation rules on the form records.
- **Lifecycle:** Checked by `@Valid`.
- **Example:** `@AssertTrue(message = "The two passwords are not the same.") public boolean isPasswordConfirmed()`
- **Common mistake:** An `@AssertTrue` method not named like a getter (`isX`/`getX`): it is ignored. Its error belongs to the property `passwordConfirmed`, not to the whole form.
- **Related:** `@Valid`.

#### @ConfigurationProperties, @ConfigurationPropertiesScan

- **Purpose:** Bind `bookshop.*` to the record `BookshopProperties`.
- **Lifecycle:** Bound once at start-up; durations like `30m` and `14d` become `Duration`.
- **Example:** `@ConfigurationProperties("bookshop") public record BookshopProperties(String baseUrl, ...)`
- **Common mistake:** Forgetting the scan annotation: the record is not a bean.
- **Related:** `@Value`.

#### @Controller, @RestController, @ControllerAdvice, @ModelAttribute

- **Purpose:** Page controllers return view names; the REST controller returns JSON; the advice adds model attributes to every page.
- **Lifecycle:** Singletons, called per request after the security filters.
- **Example:** `@ModelAttribute("loggedIn") public boolean loggedIn(Authentication authentication)`
- **Common mistake:** A `@PostMapping("/login")` or `("/logout")`: the filters answer first, the method never runs.
- **Related:** `@GetMapping`, `@PostMapping`, `@RequestMapping`.

#### @CurrentUser (project)

- **Purpose:** Our meta-annotation for `@AuthenticationPrincipal` (since 01.09).
- **Lifecycle:** Resolved per call from the SecurityContext.
- **Example:** `account(@CurrentUser UserDetails user, Authentication authentication, Model model)`
- **Common mistake:** Expecting the JPA entity: the principal is the `UserDetails` that `JpaUserDetailsService` built.
- **Related:** `@AuthenticationPrincipal`.

#### @SpringBootTest, @AutoConfigureMockMvc, @ActiveProfiles, @ParameterizedTest

- **Purpose:** The whole application with MockMvc through the real filter chain, the test profile's in-memory database, table-driven tests.
- **Lifecycle:** One application context for all test classes with the same configuration.
- **Example:** `@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional public abstract class WebTestSupport`
- **Common mistake:** Using MockMvc to test session id changes or query strings with `.param(...)`: MockMvc behaves differently from Tomcat there (`RealServerTests`).
- **Related:** `@CsvSource`, `@ValueSource`.

## Appendix B: Class Reference

#### UsernamePasswordAuthenticationFilter

- **Purpose:** Processes `POST /login`: reads `username` and `password`, asks the manager.
- **Methods:** `attemptAuthentication`; inherited `successfulAuthentication` and `unsuccessfulAuthentication` call the session strategy, the repository, the remember-me services and the handlers.
- **Relationships:** Configured by `formLogin()`; uses `AuthenticationManager`, `SessionAuthenticationStrategy`, `RememberMeServices`.
- **Usage:** `formLogin(form -> form.loginPage("/login").successHandler(...).failureHandler(...))`

#### LoginUrlAuthenticationEntryPoint, HttpSessionRequestCache

- **Purpose:** Redirect to the login page; remember the refused request.
- **Methods:** `commence`; `saveRequest`, `getRequest`, `removeRequest`.
- **Relationships:** Called by the `ExceptionTranslationFilter`; read by the success handler and the `RequestCacheAwareFilter`.
- **Usage:** Created by `formLogin()`; the `?continue` parameter marks the replayed request.

#### SavedRequestAwareAuthenticationSuccessHandler, AuthenticationFailureHandler

- **Purpose:** What happens after the manager's answer.
- **Methods:** `onAuthenticationSuccess`, `determineTargetUrl`, `setDefaultTargetUrl`; `onAuthenticationFailure`.
- **Relationships:** Our `LoginSuccessHandler` extends the first; our `LoginFailureHandler` implements the second.
- **Usage:** `.successHandler(loginSuccessHandler).failureHandler(loginFailureHandler)`

#### LogoutFilter, LogoutHandler, LogoutSuccessEvent

- **Purpose:** End the login on `POST /logout`.
- **Methods:** `LogoutHandler.logout(request, response, authentication)`; implementations `SecurityContextLogoutHandler`, `CookieClearingLogoutHandler`, `CsrfLogoutHandler`, the remember-me services.
- **Relationships:** Configured by `logout()`; the event is logged by `SecurityEventLogger`.
- **Usage:** `logout(l -> l.logoutSuccessUrl("/login?logout").deleteCookies("JSESSIONID"))`

#### PersistentTokenBasedRememberMeServices, JdbcTokenRepositoryImpl, RememberMeAuthenticationToken

- **Purpose:** Remember-me with series and token in a table; the resulting login.
- **Methods:** `loginSuccess`, `autoLogin`, `logout`; `createNewToken`, `updateToken`, `getTokenForSeries`, `removeUserTokens`.
- **Relationships:** Used by the login filter, the `RememberMeAuthenticationFilter` and logout; our reset and change flows call `removeUserTokens`.
- **Usage:** `rememberMe(r -> r.tokenRepository(persistentTokenRepository).tokenValiditySeconds(...))`

#### DaoAuthenticationProvider, UserDetailsService, UserDetailsPasswordService

- **Purpose:** Check a user name and password against a user store; upgrade hashes.
- **Methods:** `loadUserByUsername`; `updatePassword`.
- **Relationships:** Built automatically from our `JpaUserDetailsService` and the `PasswordEncoder`.
- **Usage:** One `@Service` implementing both interfaces.

#### CsrfFilter, HttpSessionCsrfTokenRepository, XorCsrfTokenRequestAttributeHandler, CsrfAuthenticationStrategy

- **Purpose:** Require a token for state-changing requests; store it in the session; mask it in pages; replace it at login.
- **Methods:** `loadDeferredToken`, `saveToken`; `handle`, `resolveCsrfTokenValue`; `onAuthentication`.
- **Relationships:** On by default; Thymeleaf reads the token through `CsrfRequestDataValueProcessor`; failures go to the access denied handler.
- **Usage:** Nothing to configure; `th:action` in every form.

#### JpaUserDetailsService, UserAccount, UserAccountRepository (project)

- **Purpose:** Users in the database and their translation for Spring Security.
- **Methods:** `loadUserByUsername`, `updatePassword`, `toUserDetails`; `canLogIn`, `changePassword`, `markEmailVerified`, `recordLogin`; `findByUsername`, `findByEmailIgnoreCase`.
- **Relationships:** Used by the login, remember-me, the account flows and the admin page.
- **Usage:** `users.findByUsername("alice")`

#### AccountTokenService, RegistrationService, PasswordResetService, PasswordChangeService (project)

- **Purpose:** One-time tokens and the account flows.
- **Methods:** `issue`, `peek`, `consume`; `register`, `verify`, `resendVerification`; `requestReset`, `isValid`, `resetPassword`; `changePassword`.
- **Relationships:** Repositories, `PasswordEncoder`, `Mailer`, `PersistentTokenRepository`, `BookshopProperties`, `Clock`.
- **Usage:** `tokens.issue(user, TokenPurpose.RESET_PASSWORD, Duration.ofMinutes(30))`

#### LoginSuccessHandler, LoginFailureHandler, LoggingMailer (project)

- **Purpose:** After-login decisions; mails to the log.
- **Methods:** `onAuthenticationSuccess`, `determineTargetUrl`; `onAuthenticationFailure`; `send`, `sent`, `lastTo`.
- **Relationships:** Handlers configured in `SecurityConfig`; the mailer injected into the account services.
- **Usage:** `mailer.lastTo("henry@example.com")` in tests.
