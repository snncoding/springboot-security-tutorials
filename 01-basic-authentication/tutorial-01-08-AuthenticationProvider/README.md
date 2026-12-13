# 01.08 - AuthenticationProvider

**Spring Security From Beginner To Architect** · Module 01 Basic Authentication · Step 8 of 14

The object that really checks a login. What an AuthenticationProvider is, how supports() and authenticate() work together with ProviderManager, what returning null means, and how to write a provider of our own that lets a script log in with an API key next to user names and passwords.

| Material | Where |
|---|---|
| Full guide (PDF, English) | [docs/tutorial-01-08-guide.pdf](docs/tutorial-01-08-guide.pdf) |
| Full guide (PDF, Turkish) | [docs/tutorial-01-08-guide-tr.pdf](docs/tutorial-01-08-guide-tr.pdf) |
| Postman | [postman/collection.json](postman/collection.json), [postman/environment.json](postman/environment.json) |
| Extra docs | [docs/](docs/) |

Quick start (users `alice` / `alice-password`, `bob` / `bob-password`, `carol` / `carol-password` (disabled), `erin` / `bücher:2026`, `partner` / `partner-password` (PARTNER, API only), `frank` / `frank-password` (locked); API keys `bks_reports_5f1c9a7e2d4b8036` (partner-reports, PARTNER) and `bks_reports_2025a1b2c3d4e5f6` (revoked) in the `X-API-Key` header; JSON login at `POST /api/auth/login`, API with HTTP Basic or an API key under `/api/**`, login page at `/login` for everything else):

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

Before any code: the problem, the people involved, and what the finished application does.

## 1. The Story

### "Our script should not need a password"

Every night at two o'clock, the partner company's report script calls the bookshop API and downloads yesterday's shipments. Since 01.06 it has its own technical account, `partner`, with the role `PARTNER`. Since 01.07 it can no longer use the login page. It sends `partner` and `partner-password` in an HTTP Basic header, and it works.

Then the partner's security officer writes to the bookshop's operations team.

"Our script logs in with a user name and a password that a person chose. It lives in a user store meant for people, next to alice and bob. When somebody leaves our company we have to change that password, and the script breaks at two in the morning. Our other suppliers give us an *API key* instead: one long random string, issued for this one program, that can be withdrawn and replaced without touching any person's account. Can you do the same?"

The operations team agrees, and adds two wishes of its own. "We want to see in the log which key was used, but the key itself must never appear in a log file. And when we withdraw an old key, it must stop working at once."

### Why the problem exists

In 01.07 we met the `AuthenticationManager` and its standard implementation, the `ProviderManager`. Every login in this project ends in a call to `authenticate(...)`. But the manager never checks anything itself. It hands the question to an **authentication provider**, and in this project there is exactly one: Spring's `DaoAuthenticationProvider`. It understands one kind of question, "is this user name and password right?", and nothing else.

An API key is a different question. There is no user name, the key is not stored like a password, and it does not belong to a person. No provider of the application can answer it. To accept API keys we must write the missing piece: a provider of our own, and give it to the manager next to the one that checks passwords.

> **An everyday analogy**
>
> Think of the bank's verification office from 01.07 again. Until now it had one clerk, who checks identity cards against the customer register. Now delivery companies arrive with a company badge instead of an identity card. The office manager does not retrain the first clerk; she hires a second one who knows the badge register. When a visitor comes in, the manager looks at what they hold up, an identity card or a badge, and passes it to the clerk who knows that kind of document. A document neither clerk recognises is turned away.

### What happens if we ignore it

- **Machines pretend to be people.** The script keeps a password account in the user store. Password rules, lockout after failed logins (module 12) and "change your password" flows all apply to a program that cannot react to them.
- **Credentials that cannot be rotated.** Changing the password means changing the script at the same moment. In practice the password is never changed.
- **Home-made checks in the wrong place.** A developer who does not know about providers reads the header in a controller or a servlet filter and compares strings there. That check has no events, no common error handling, and it is easy to forget on the next endpoint.
- **Secrets in the logs.** A key that is logged once is a key that every reader of the log can use.

### Real-world examples

- **API keys for scripts and partners.** Payment providers, mapping services and e-mail services all give their customers keys like `sk_live_...`.
- **One more login method next to passwords.** A one-time code sent by e-mail, a hardware key or a second factor (module 13) is one more provider in the same manager.
- **A legacy user store.** During a migration, a provider asks the old system for users that do not exist in the new one yet.
- **An external directory.** An LDAP or Active Directory provider (module 25) checks the passwords of employees while customers stay in the database.

### Common use cases

- Writing an `AuthenticationProvider` for a credential Spring Security does not know.
- Defining an `Authentication` class for that credential, before and after the check.
- Combining several providers in one `ProviderManager`, in a chosen order.
- Deciding, inside a provider, between "valid", "invalid" and "not mine".

### When NOT to use what we build here

> **An API key is not a user login**
>
> An API key identifies a program, not a person. It does not expire on its own, it is sent with every request, and whoever copies it can use it. Use it for scripts and server-to-server calls over HTTPS. Do not hand API keys to browsers or mobile apps, where any user can read them, and do not use them where you need to know which person acted: that is what logins and, from module 03 on, tokens are for. When both sides can use OAuth 2 (module 28), its client credentials flow is the stronger choice.

A custom provider is also not the answer to every login problem. If the question is still "user name and password" and only the user store is different, write a `UserDetailsService` (01.03) and keep the `DaoAuthenticationProvider`. Write a provider when the *kind* of credential is new.

> **Teaser**
>
> Our provider will see a key that clearly was not issued by the bookshop, for example one that starts with `sk_live_`. Should it answer "wrong key"? Or is there a third answer, somewhere between "yes" and "no"?

## 2. What We Are Building

### Learning objectives

After this tutorial you will be able to:

1. Explain the contract of `AuthenticationProvider`: `supports(...)` decides *whether* a provider is asked, `authenticate(...)` decides *what* it answers.
2. Name the three answers of `authenticate(...)`, an authenticated token, an `AuthenticationException` or `null`, and what the `ProviderManager` does with each.
3. Write an `Authentication` class of your own with an unauthenticated and an authenticated form.
4. Combine your provider with `DaoAuthenticationProvider` in one `ProviderManager`.
5. Connect the provider to HTTP with an `AuthenticationConverter` and Spring's `AuthenticationFilter`.
6. Store API keys as hashes and keep them out of the logs.

### Actors

| User | Password | Roles | Purpose |
| --- | --- | --- | --- |
| `alice` | `alice-password` | USER | a customer |
| `bob` | `bob-password` | USER, ADMIN | the administrator; may look inside the managers |
| `carol` | `carol-password` | USER, disabled | a switched-off account |
| `erin` | `bücher:2026` | USER | colon and umlaut in the password (01.05) |
| `partner` | `partner-password` | PARTNER | the script's old password account, kept during the migration |
| `frank` | `frank-password` | USER, locked | a locked account (01.07) |

| API client (new) | Key | Roles | State |
| --- | --- | --- | --- |
| `partner-reports` | `bks_reports_5f1c9a7e2d4b8036` | PARTNER | active: the script's new key |
| `partner-reports-2025` | `bks_reports_2025a1b2c3d4e5f6` | PARTNER | revoked: last year's key |

| Other caller | Credentials | In the story |
| --- | --- | --- |
| The report script | `X-API-Key: bks_reports_...` | The partner's nightly job, now with a key. |
| Another company's script | `X-API-Key: sk_live_...` | A key from somebody else's system, sent to us by mistake. |
| mallory | a made-up `bks_` key | Somebody guessing keys. |
| alice, bob, browsers | Basic header, JSON login, login form | Unchanged from 01.07. |

### Endpoints

No endpoint is new. What is new is a second way to authenticate on the API chain.

| Method | Path | Chain | Who may call it | Accepts |
| --- | --- | --- | --- | --- |
| GET | `/api/partner/report` | API | Role `PARTNER` | **New:** API key, or Basic as before |
| GET | `/api/public/whoami` | API | Everybody | Shows the client of a key and the token type |
| GET | `/api/hello`, `/api/user/profile` | API | Any login, role `USER` | API key or Basic |
| GET | `/api/admin/authentication-manager` | API | Role `ADMIN` | **Changed:** now lists two providers and three login filters |
| POST | `/api/auth/login` | API | Everybody | User name and password only (01.07) |
| GET | `/api/admin/report`, `/api/admin/users/{username}`, `/api/admin/filter-chains` | API | Role `ADMIN` | As in 01.07 |
| GET | `/`, `/account`, `/login`, `/logout` | web | People | Login form only; an API key is ignored |

### Expected behaviour, in plain words

- The script sends `X-API-Key: bks_reports_5f1c9a7e2d4b8036` and gets the partner report. The API sees it as the client `partner-reports` with the role `PARTNER`.
- The key authenticates, it does not authorize: on `/api/user/profile` the same key gets 403.
- An unknown key, a revoked key and a key from another system all get the same 401, with no body and no Basic challenge. Only the log says which one it was, and it shows a masked key like `bks_...dead`, never the key itself.
- Without the header everything works exactly as in 01.07: HTTP Basic, the JSON login, the login page.
- The web chain does not read API keys at all.

### Where this tutorial sits

|  | Tutorial | What it adds |
| --- | --- | --- |
| Previous | 01.07 AuthenticationManager | `AuthenticationManager`, `ProviderManager`, a JSON login endpoint, a manager per chain. |
| **This** | **01.08 AuthenticationProvider** | **What the manager delegates to: an `AuthenticationProvider` of our own, its token, and the filter that feeds it.** |
| Next | 01.09 SecurityContext and Current User | Where the result of a login is kept during a request, and how a controller reads who the caller is. |

### The reader's view

```mermaid
flowchart TB
    SCRIPT["Report script<br/>X-API-Key header"] --> Q{"Who can check<br/>this credential?"}
    APP["App, curl<br/>Basic header or JSON login"] --> Q
    Q -- "an API key" --> K{"Is the key known<br/>and not revoked?"}
    Q -- "a user name and password" --> P{"Is the password right<br/>and the account usable?"}
    Q -- "nobody" --> NO["401"]
    K -- "yes" --> OK["request continues as<br/>partner-reports, ROLE_PARTNER"]
    K -- "no" --> NO
    P -- "yes" --> OK2["request continues as the user"]
    P -- "no" --> NO2["401"]
```

*Figure 2.1 - Reader perspective. Two kinds of credential, two checks behind one door.*

The caller only sees the door, the API. Behind it, the first question is not "is it valid?" but "who can check this kind of credential at all?". That first question is the heart of this tutorial.

### High-level architecture

```mermaid
flowchart TB
    SCRIPT["Report script"] --> KF["API key filter<br/>reads X-API-Key"]
    CLIENTS["Apps, curl"] --> BF["HTTP Basic filter"]
    CLIENTS --> LC["JSON login endpoint"]
    KF --> AM["AuthenticationManager bean"]
    BF --> AM
    LC --> AM
    AM --> PP["password provider<br/>user store, BCrypt"]
    AM --> KP["API key provider<br/>key store, SHA-256"]
    BROWSER["Browser"] --> WF["login form, web chain"] --> WM["people-only manager<br/>password provider only"]
```

*Figure 2.2 - Architecture. One more filter, one more provider, the same manager.*

Everything from 01.07 stays. The new pieces are the API key filter at the top and the API key provider at the bottom, both connected to the manager bean we built in 01.07.

## 3. See the Final Result First

This is what the finished application does. You will run the same commands in Chapter 5; for now, read the answers.

### The script with its key

```bash
curl -i -H "X-API-Key: bks_reports_5f1c9a7e2d4b8036" http://localhost:8080/api/partner/report
HTTP/1.1 200
Content-Type: application/json

{"message":"Partner report: 42 orders shipped yesterday."}

# Who does the API think the caller is?
curl -H "X-API-Key: bks_reports_5f1c9a7e2d4b8036" http://localhost:8080/api/public/whoami
{"name":"partner-reports","authenticated":true,"authorities":["ROLE_PARTNER"],
 "type":"ApiKeyAuthenticationToken"}

# Authenticated is not authorized: the key has no ROLE_USER
curl -i -H "X-API-Key: bks_reports_5f1c9a7e2d4b8036" http://localhost:8080/api/user/profile
HTTP/1.1 403
```

The name is the client, not the key, and the type is a class we will write. There is no `FACTOR_PASSWORD` authority: no password was involved (Chapter 9).

### Keys that are refused

```bash
# A key nobody was given
curl -i -H "X-API-Key: bks_reports_000000000000dead" http://localhost:8080/api/partner/report
HTTP/1.1 401
Content-Length: 0

# Last year's key, revoked
curl -i -H "X-API-Key: bks_reports_2025a1b2c3d4e5f6" http://localhost:8080/api/partner/report
HTTP/1.1 401
Content-Length: 0

# A key from another company's system
curl -i -H "X-API-Key: sk_live_9a8b7c6d5e4f3a2b" http://localhost:8080/api/partner/report
HTTP/1.1 401
Content-Length: 0
```

Three different reasons, one identical answer: 401, an empty body and no `WWW-Authenticate` header. The log tells them apart:

```text
AUTHENTICATION failure: user=bks_...dead reason=BadCredentialsException
AUTHENTICATION failure: user=bks_...e5f6 reason=DisabledException
AUTHENTICATION failure: user=sk_l...3a2b reason=ProviderNotFoundException
```

Look at the `user=` values: four characters, three dots, four characters. The key itself is never written.

### No key: nothing changes

```bash
curl -i http://localhost:8080/api/partner/report
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"

curl -u partner:partner-password http://localhost:8080/api/partner/report
{"message":"Partner report: 42 orders shipped yesterday."}

# The web chain does not read the header
curl -i -H "X-API-Key: bks_reports_5f1c9a7e2d4b8036" http://localhost:8080/account
HTTP/1.1 302
Location: /login
```

### Inside: two providers

```bash
curl -u bob:bob-password http://localhost:8080/api/admin/authentication-manager
{"bean":{"id":"ProviderManager@45e4c06f",
         "providers":["DaoAuthenticationProvider(InMemoryUserDetailsManager)",
                      "ApiKeyAuthenticationProvider(ApiKeyStore)"], ...},
 "chains":[{"chain":1,"filter":"AuthenticationFilter","sameAsBean":true, ...},
           {"chain":1,"filter":"BasicAuthenticationFilter","sameAsBean":true, ...},
           {"chain":2,"filter":"UsernamePasswordAuthenticationFilter","sameAsBean":false,
            "manager":{"providers":["DaoAuthenticationProvider(PeopleOnlyUserDetailsService)"], ...}}]}
```

### The whole picture

| Caller | `/api/partner/report` | `/api/user/profile` | Log reason on failure |
| --- | --- | --- | --- |
| active key | 200 | 403 |  |
| unknown `bks_` key | 401, no challenge | 401, no challenge | BadCredentialsException |
| revoked key | 401, no challenge | 401, no challenge | DisabledException |
| foreign `sk_live_` key | 401, no challenge | 401, no challenge | ProviderNotFoundException |
| no key, no Basic | 401 + challenge | 401 + challenge |  |
| partner, Basic | 200 | 403 |  |

The first column is what the partner cares about. The last column is what the operations team cares about. The difference between "401, no challenge" and "401 + challenge" is a clue to which filter answered; Chapter 9 explains it.

> **Checkpoint #1**
>
> **Question.** The script's key gets 200 on `/api/partner/report` but 403 on `/api/user/profile`. Did the key "fail" on the second request?
>
> **Answer.** No. The key was checked and accepted on both requests: the caller is `partner-reports` both times. The 403 comes afterwards, from the authorization rule `hasRole("USER")`, exactly as for the partner's password account in 01.06. A provider answers "who is this?"; the rules answer "may they do this?" (01.02).

## Part 2 · Build

Build the application in eight small steps, see progress after each one, and check every row of the behaviour matrix.

## 4. Project Setup

The project starts from the end state of 01.07 and adds no dependency. `AuthenticationProvider` and `AbstractAuthenticationToken` live in `spring-security-core`, `AuthenticationFilter` and `AuthenticationConverter` in `spring-security-web`; the security starter brings both. The SHA-256 hash comes from the Java runtime (`java.security.MessageDigest`).

### Technology stack

| Technology | Version | Role in this tutorial |
| --- | --- | --- |
| Java | 21 | Language; records, `MessageDigest` and `HexFormat` for the key hashes. |
| Spring Boot | 4.2 | Application, auto-configuration, the default `AuthenticationEventPublisher`. |
| Spring Security | 7.2 (managed by Boot) | `AuthenticationProvider`, `ProviderManager`, `AuthenticationFilter`, both chains. |
| springdoc-openapi | 3.2.1 | Swagger UI, now with an API key in the *Authorize* dialog. |
| Maven wrapper | 3.9 | Build. |

### Dependencies

| Dependency | What it adds | Why we need it |
| --- | --- | --- |
| `spring-boot-starter-webmvc` | Spring MVC, Tomcat, Jackson | The endpoints, as in 01.07. |
| `spring-boot-starter-security` | Spring Security web, config, core and crypto | The provider contract, the generic `AuthenticationFilter`, both chains. |
| `springdoc-openapi-starter-webmvc-ui` | Swagger UI | Trying the key in the browser (Step 8). |
| `spring-boot-starter-webmvc-test` | JUnit 5, AssertJ, MockMvc | The tests of Step 8. `spring-security-test` arrives in 01.13. |

### Configuration

```properties
spring.application.name=tutorial-01-08-authentication-provider
# USERS: defined in code, in config/UserConfig.java, with BCrypt hashes.
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.api-docs.path=/v3/api-docs
logging.level.com.snncoding.security.authenticationprovider.events=INFO
#logging.level.org.springframework.security=TRACE
```

Nothing new: the provider, the keys and the filter are configured in Java. To watch the `ProviderManager` walk its providers, uncomment `logging.level.org.springframework.security.authentication=TRACE` (Chapter 9).

### Folder structure

```text
tutorial-01-08-AuthenticationProvider/
├── README.md                       this guide in Markdown (same chapters)
├── pom.xml                         same dependencies as 01.07
├── mvnw, mvnw.cmd, .mvn/           Maven wrapper
├── Dockerfile, docker-compose.yml  runtime image for the packaged jar
├── postman/
│   ├── collection.json             12 requests: keys, Basic, the managers
│   └── environment.json            baseUrl, the six users and four keys
├── docs/                           architecture, request flow, annotations, interview questions
├── database/schema/README.md       no database in this step
└── src/
    ├── main/java/com/snncoding/security/authenticationprovider/
    │   ├── AuthenticationProviderApplication.java
    │   ├── apikey/                                NEW package
    │   │   ├── ApiKeyAuthenticationToken.java     the question and the answer
    │   │   ├── ApiKeyAuthenticationProvider.java  the check
    │   │   ├── ApiKeyAuthenticationConverter.java X-API-Key header to token
    │   │   ├── ApiKeyStore.java                   clients by key hash
    │   │   └── ApiClient.java                     one client (record)
    │   ├── config/
    │   │   ├── ApiKeyConfig.java                  NEW: the two clients
    │   │   ├── AuthenticationConfig.java          CHANGED: two providers in the bean
    │   │   ├── SecurityConfig.java                CHANGED: the API key filter
    │   │   ├── OpenApiConfig.java                 CHANGED: API key in Swagger UI
    │   │   ├── UserConfig.java, PasswordConfig.java, PeopleOnlyUserDetailsService.java
    │   ├── events/                                SecurityEventsConfig, SecurityEventLogger
    │   ├── inspect/
    │   │   └── AuthenticationManagerInspector.java  CHANGED: knows the new filter and provider
    │   └── web/                                   controllers and DTOs as in 01.07
    └── test/java/com/snncoding/security/authenticationprovider/
        ├── ApiKeys.java                           NEW: the keys used by the tests
        ├── apikey/
        │   ├── ApiKeyAuthenticationProviderTests.java   NEW (no Spring context)
        │   ├── ProviderChainTests.java            NEW: how ProviderManager combines providers
        │   └── ApiKeyStoreTests.java              NEW
        ├── web/ApiKeyEndpointTests.java           NEW: the behaviour matrix of the key
        ├── web/SecurityEventsTests.java           CHANGED: + key events, no key in the log
        ├── web/RealServerStatusCodeTests.java     CHANGED: + key on a real server
        ├── manager/AuthenticationManagerTests.java, ManagerPerChainTests.java   CHANGED: two providers
        └── ... the other tests of 01.07, unchanged
```

## 5. Step-by-Step Implementation

Step 1 starts from 01.07. Steps 2 to 4 build the three pieces of a new credential type: a token, a store and a provider. Step 5 adds the provider to the manager, and Step 6 connects it to HTTP. Steps 7 and 8 look at the failures, the documentation and the tests.

### Step 1 · Create the project

- **Goal:** The end state of 01.07 under a new name, and a first look at what happens to an API key today.
- **Why it matters:** Users, chains and managers stay exactly as they were, so every difference you see comes from the provider.
- **Files created:** `pom.xml`, Maven wrapper, `AuthenticationProviderApplication.java`, and copies of the `config`, `events`, `inspect` and `web` packages of 01.07.
- **Files changed:** none

#### Code

Generate the project at [start.spring.io](https://start.spring.io): Maven, Java 21, Spring Boot 4.2.0, group `com.snncoding.security`, artifact `tutorial-01-08-authentication-provider`, package `com.snncoding.security.authenticationprovider`, dependencies *Spring Web* and *Spring Security*, then add springdoc as in 01.07. Copy the packages of 01.07 and change the package name.

#### Expected result

The application behaves exactly like 01.07. Send the header the partner wants to use:

```bash
curl -i -H "X-API-Key: bks_reports_5f1c9a7e2d4b8036" http://localhost:8080/api/partner/report
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
```

#### Explanation

No filter of the API chain reads `X-API-Key`. The request arrives without credentials, the `AnonymousAuthenticationFilter` makes it anonymous, and the HTTP Basic entry point answers with its challenge. The header is simply ignored.

#### Verification

```bash
./mvnw test        # all tests of 01.07 pass under the new package
```

#### Common mistakes

- Forgetting to rename the logger package in `application.properties`: the `AUTHENTICATION` lines disappear.

### Step 2 · A token for the question and the answer

- **Goal:** An `Authentication` class for API keys, with a "before" and an "after" form.
- **Why it matters:** The `ProviderManager` chooses a provider by the *class* of the token. A key needs a class of its own, so that it reaches our provider and nobody else.
- **Files created:** `apikey/ApiKeyAuthenticationToken.java`
- **Files changed:** none

#### Code

In 01.07 the question "is this password right?" was an unauthenticated `UsernamePasswordAuthenticationToken`, and the answer an authenticated one. We build the same pair for keys, on top of Spring's `AbstractAuthenticationToken`, which already handles the authorities, the details and the `authenticated` flag.

```java
public class ApiKeyAuthenticationToken extends AbstractAuthenticationToken {

    private final String principal;
    private String key;

    // The question: "is this key valid?" isAuthenticated() is false.
    public static ApiKeyAuthenticationToken unauthenticated(String key) {
        return new ApiKeyAuthenticationToken(mask(key), key, List.of(), false);
    }

    // The answer: the key belongs to this client, which has these authorities. No credentials.
    public static ApiKeyAuthenticationToken authenticated(String clientId,
                                                          Collection<? extends GrantedAuthority> authorities) {
        return new ApiKeyAuthenticationToken(clientId, null, authorities, true);
    }

    @Override public Object getCredentials() { return key; }
    @Override public Object getPrincipal()   { return principal; }

    // Only the provider may say "authenticated", by creating a new token.
    @Override
    public void setAuthenticated(boolean authenticated) {
        if (authenticated) {
            throw new IllegalArgumentException("Use ApiKeyAuthenticationToken.authenticated(...) instead");
        }
        super.setAuthenticated(false);
    }

    // Called by the ProviderManager after a successful check (01.07).
    @Override
    public void eraseCredentials() {
        super.eraseCredentials();
        this.key = null;
    }

    // "bks_...8036": enough to recognise a key in a log, too little to use it.
    static String mask(String key) {
        if (key == null || key.length() < 12) {
            return "****";
        }
        return key.substring(0, 4) + "..." + key.substring(key.length() - 4);
    }
}
```

#### Explanation

Three design decisions are hidden in these lines:

- **The principal of the question is a masked key.** `getName()` returns the principal as text, and Spring Security puts the name into events and logs. If the principal were the key, the key would be logged on every failure.
- **Nobody can flip the flag.** `setAuthenticated(true)` throws, exactly like `UsernamePasswordAuthenticationToken`. The only way to get an authenticated token is the factory method that the provider calls.
- **The key can be erased.** `AbstractAuthenticationToken` does not know our `key` field, so we clear it ourselves.

#### Expected result

Nothing visible yet: no code uses the token. The behaviour of Step 1 is unchanged.

#### Verification

```bash
./mvnw test -Dtest=ApiKeyAuthenticationProviderTests#theQuestionShowsOnlyAMaskedKeyAsItsName+nobodyCanSimplyDeclareATokenAuthenticated+erasingTheCredentialsRemovesTheKey
```

#### Common mistakes

- Making the raw key the principal "because it identifies the caller". It ends up in every failure log line.
- Reusing `UsernamePasswordAuthenticationToken` with the key as password. Then `DaoAuthenticationProvider` also tries to check it, as a user name it does not know.

### Step 3 · Store the keys as hashes

- **Goal:** A place that knows the API clients, without knowing their keys.
- **Why it matters:** For keys, the store plays the role the `UserDetailsService` plays for users: it finds the record, it decides nothing.
- **Files created:** `apikey/ApiClient.java`, `apikey/ApiKeyStore.java`, `config/ApiKeyConfig.java`
- **Files changed:** none

#### Code

```java
public record ApiClient(String clientId, String keyHash, List<String> roles, boolean revoked) {
}

public class ApiKeyStore {

    private final Map<String, ApiClient> clientsByKeyHash = new LinkedHashMap<>();

    public ApiKeyStore(List<ApiClient> clients) {
        clients.forEach(client -> clientsByKeyHash.put(client.keyHash(), client));
    }

    // The client the key belongs to, or empty when no client has this key.
    public Optional<ApiClient> findByKey(String key) {
        return Optional.ofNullable(clientsByKeyHash.get(sha256(key)));
    }

    public static String sha256(String key) {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hash);
    }
}
```

```java
@Configuration
public class ApiKeyConfig {

    // bks_reports_5f1c9a7e2d4b8036
    static final String REPORTS_KEY_HASH = "e118901132b63e9e9bd972aafaa1bb37d3f2d8558a00c325da36abfcb2931cef";
    // bks_reports_2025a1b2c3d4e5f6, the script's old key, withdrawn
    static final String OLD_REPORTS_KEY_HASH = "b4506eb7fafc4729861b92085d82f8e5974009736d9f5433770d1af53d20408d";

    @Bean
    ApiKeyStore apiKeyStore() {
        return new ApiKeyStore(List.of(
                new ApiClient("partner-reports", REPORTS_KEY_HASH, List.of("PARTNER"), false),
                new ApiClient("partner-reports-2025", OLD_REPORTS_KEY_HASH, List.of("PARTNER"), true)));
    }
}
```

#### Explanation

Why SHA-256 and not BCrypt, which 01.04 insisted on for passwords? A password is chosen by a person: short, often guessable, so its hash must be slow and salted to resist guessing. Our key is 28 characters long and random. Nobody can guess it from a fast hash, so the extra cost of BCrypt buys nothing, while it would be paid on *every* API request. There is a second reason: a BCrypt hash contains a random salt, so the same key gives a different hash each time and cannot be looked up in a map. With SHA-256 the hash of the incoming key *is* the lookup key.

The key is printed in a comment for the tutorial only. In production a key is shown once, when it is created, and only its hash is kept (module 28).

#### Expected result

One more bean, `apiKeyStore`. The API still ignores the header.

#### Verification

```text
printf %s bks_reports_5f1c9a7e2d4b8036 | sha256sum
e118901132b63e9e9bd972aafaa1bb37d3f2d8558a00c325da36abfcb2931cef  -

./mvnw test -Dtest=ApiKeyStoreTests
```

#### Common mistakes

- Storing the key itself "because it is not a password". Whoever reads the configuration or the database can then call the API.
- Using `echo` instead of `printf %s` to compute a hash: `echo` adds a newline, and the hash no longer matches.

### Step 4 · Write the AuthenticationProvider

- **Goal:** The class that answers "is this API key valid?".
- **Why it matters:** This is the topic of the tutorial: the object a `ProviderManager` delegates to, written by us.
- **Files created:** `apikey/ApiKeyAuthenticationProvider.java`, `test/.../apikey/ApiKeyAuthenticationProviderTests.java`
- **Files changed:** none

#### Code

The interface has two methods. `supports` is asked first: "can you check this kind of token at all?" Only if it says yes is `authenticate` called.

```java
public class ApiKeyAuthenticationProvider implements AuthenticationProvider {

    public static final String KEY_PREFIX = "bks_";

    private final ApiKeyStore apiKeyStore;

    public ApiKeyAuthenticationProvider(ApiKeyStore apiKeyStore) {
        this.apiKeyStore = apiKeyStore;
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return ApiKeyAuthenticationToken.class.isAssignableFrom(authentication);
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String key = (String) authentication.getCredentials();

        // 1. Not one of our keys: abstain, so that the next provider can try.
        if (key == null || !key.startsWith(KEY_PREFIX)) {
            return null;
        }

        // 2. Look the key up. Unknown: the same exception as a wrong password.
        ApiClient client = apiKeyStore.findByKey(key)
                .orElseThrow(() -> new BadCredentialsException("Unknown API key"));

        // 3. Known, but withdrawn: the key's "account status", like a disabled user.
        if (client.revoked()) {
            throw new DisabledException("API key of " + client.clientId() + " was revoked");
        }

        // 4. Valid: a NEW token that says who the caller is. No key inside.
        List<GrantedAuthority> authorities = AuthorityUtils.createAuthorityList(
                client.roles().stream().map(role -> "ROLE_" + role).toList());
        ApiKeyAuthenticationToken result = ApiKeyAuthenticationToken.authenticated(client.clientId(), authorities);
        result.setDetails(authentication.getDetails());
        return result;
    }
}
```

#### Explanation

`authenticate` has **three** possible answers, and our provider uses all of them:

| Answer | Meaning | Here |
| --- | --- | --- |
| an authenticated token | "Yes, and this is who it is." | a known, active key |
| an `AuthenticationException` | "No, and this is why." | unknown key (`BadCredentialsException`), revoked key (`DisabledException`) |
| `null` | "Not mine. Ask somebody else." | a key without our `bks_` prefix |

The prefix is how the bookshop marks the keys it issues. A key that starts with `sk_live_` was not issued by us. Calling it "wrong" would be a guess; maybe another provider of the same manager knows it. Returning `null` leaves that decision to the `ProviderManager`. This is the answer to the teaser of Chapter 1.

Notice what the provider does *not* do: it does not read HTTP headers, it does not write a response, it does not store anything. It answers one question about one token. That is why it can be tested without Spring at all.

#### Expected result

A plain class, still not used by the application. Its tests pass on their own:

```java
@Test
void aKeyInAnotherFormatIsNotOursSoTheProviderAbstains() {
    assertThat(provider.authenticate(ApiKeyAuthenticationToken.unauthenticated(FOREIGN))).isNull();
}
```

#### Verification

```bash
./mvnw test -Dtest=ApiKeyAuthenticationProviderTests     # 10 tests, no Spring context, well under a second
```

#### Common mistakes

- Returning the incoming token after setting a flag on it. Always build a new, authenticated token; the incoming one stays the question.
- Throwing for tokens of another type instead of saying no in `supports`. A provider must never be the reason another login method breaks.

> **Checkpoint #2**
>
> **Question.** Why does an unknown `bks_` key end in `BadCredentialsException`, while an `sk_live_` key ends in `null`? Both are keys we do not know.
>
> **Answer.** The prefix says who issued the key. For a `bks_` key our provider is the authority: if it is not in our store, it is wrong, and the provider can say so. An `sk_live_` key belongs to somebody else's system, so our provider has no opinion and abstains. The difference becomes visible when a manager has several providers: a `null` lets the next one decide (Step 7 and Chapter 9).

### Step 5 · Add the provider to the ProviderManager

- **Goal:** The manager bean of 01.07 gets a second provider.
- **Why it matters:** A provider only takes part in a login when a manager asks it.
- **Files created:** none
- **Files changed:** `config/AuthenticationConfig.java`, `inspect/AuthenticationManagerInspector.java`

#### Code

In 01.07 `providerManager(...)` built one `DaoAuthenticationProvider` inside. We split it: one helper builds the password provider, the other builds a manager from any list of providers.

```java
@Bean
AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                            UserDetailsPasswordService userDetailsPasswordService,
                                            PasswordEncoder passwordEncoder,
                                            AuthenticationEventPublisher authenticationEventPublisher,
                                            ApiKeyStore apiKeyStore) {
    return providerManager(authenticationEventPublisher,
            // Asked first for a user name and a password.
            daoProvider(userDetailsService, userDetailsPasswordService, passwordEncoder),
            // New in 01.08: asked for an API key.
            new ApiKeyAuthenticationProvider(apiKeyStore));
}

private static ProviderManager providerManager(AuthenticationEventPublisher authenticationEventPublisher,
                                               AuthenticationProvider... providers) {
    ProviderManager manager = new ProviderManager(List.of(providers));
    manager.setAuthenticationEventPublisher(authenticationEventPublisher);
    manager.setEraseCredentialsAfterAuthentication(true);
    return manager;
}
```

The web chain's manager stays as it was: one `DaoAuthenticationProvider` over the people-only user store. A browser never logs in with a key. The inspector learns to describe the new provider as `ApiKeyAuthenticationProvider(ApiKeyStore)`.

The provider is created with `new`, not published as a `@Bean`. That is deliberate: Chapter 10, mistake 1, shows what a single `AuthenticationProvider` bean does to Spring Security's defaults.

#### Expected result

```bash
curl -u bob:bob-password http://localhost:8080/api/admin/authentication-manager
{"bean":{"providers":["DaoAuthenticationProvider(InMemoryUserDetailsManager)",
                      "ApiKeyAuthenticationProvider(ApiKeyStore)"], ...}, ...}
```

And now the surprise. Send the key again:

```bash
curl -i -H "X-API-Key: bks_reports_5f1c9a7e2d4b8036" http://localhost:8080/api/partner/report
HTTP/1.1 401
WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"
```

#### Explanation

Still a Basic challenge, as if nothing had happened. The manager now *could* check a key, but nobody asks it to. A provider never sees an HTTP request; it only sees tokens that somebody hands to the manager. The `BasicAuthenticationFilter` only builds tokens from the `Authorization` header, and `LoginController` only from a JSON body. Nothing turns `X-API-Key` into an `ApiKeyAuthenticationToken` yet.

#### Verification

```bash
./mvnw test -Dtest=AuthenticationManagerTests#theBeanIsAProviderManagerWithDaoThenApiKeyProvider
```

#### Common mistakes

- Expecting the provider to "find" the header by itself. A provider has no access to the request.

> **Checkpoint #3**
>
> **Question.** After Step 5, alice logs in with HTTP Basic. Does the `ApiKeyAuthenticationProvider` run for her request?
>
> **Answer.** No. The `BasicAuthenticationFilter` builds a `UsernamePasswordAuthenticationToken`. The `ProviderManager` asks `DaoAuthenticationProvider.supports(...)`, gets yes, and the password provider answers. Even if it had failed, our provider's `supports(UsernamePasswordAuthenticationToken.class)` returns false, so its `authenticate` would never be called for alice. Two providers can live side by side without ever seeing each other's tokens.

### Step 6 · Read the key from the request

- **Goal:** Turn the `X-API-Key` header into an `ApiKeyAuthenticationToken` and hand it to the manager.
- **Why it matters:** This is the step that connects the provider to HTTP. After it, the script can log in.
- **Files created:** `apikey/ApiKeyAuthenticationConverter.java`
- **Files changed:** `config/SecurityConfig.java`, `inspect/AuthenticationManagerInspector.java`

#### Code

Spring Security has a general-purpose login filter for exactly this case, `AuthenticationFilter`. It needs two things: an `AuthenticationConverter` that reads the request, and a manager that checks the result. We only write the converter.

```java
public class ApiKeyAuthenticationConverter implements AuthenticationConverter {

    public static final String HEADER = "X-API-Key";

    @Override
    public Authentication convert(HttpServletRequest request) {
        String key = request.getHeader(HEADER);
        if (!StringUtils.hasText(key)) {
            return null;        // "this request does not use an API key"
        }
        return ApiKeyAuthenticationToken.unauthenticated(key.trim());
    }
}
```

In `SecurityConfig` the API chain gets the filter, right before HTTP Basic:

```text
.httpBasic(basic -> basic.realmName(REALM))
// New in 01.08: API keys are read before the Basic header.
.addFilterBefore(apiKeyFilter(authenticationManager), BasicAuthenticationFilter.class)
```

```text
static AuthenticationFilter apiKeyFilter(AuthenticationManager authenticationManager) {
    AuthenticationFilter filter = new AuthenticationFilter(authenticationManager,
            new ApiKeyAuthenticationConverter());
    // The default success handler would redirect like a login form. An API key is checked on every
    // request, so on success the request simply continues to the controller.
    filter.setSuccessHandler((request, response, authentication) -> {
    });
    return filter;
}
```

#### Explanation

For every request on `/api/**` the filter calls the converter. No header: the converter returns `null`, and the filter passes the request on untouched, so Basic and the JSON login work as before. A header: the filter calls `authenticationManager.authenticate(token)`. On success it puts the result into the `SecurityContext` for this request and calls the success handler, which does nothing, and the request continues. On failure it calls its failure handler, which answers 401 and stops the request.

Two details matter. The success handler must be replaced: the default one is made for login forms and would answer with a redirect instead of letting the request reach the controller. And the filter is *not* a bean: Spring Boot registers every `Filter` bean as a servlet filter for all requests, outside the security filter chain, so it would run twice.

#### Expected result

```bash
curl -H "X-API-Key: bks_reports_5f1c9a7e2d4b8036" http://localhost:8080/api/partner/report
{"message":"Partner report: 42 orders shipped yesterday."}

curl -H "X-API-Key: bks_reports_5f1c9a7e2d4b8036" http://localhost:8080/api/public/whoami
{"name":"partner-reports","authenticated":true,"authorities":["ROLE_PARTNER"],
 "type":"ApiKeyAuthenticationToken"}
```

The log shows the success event, published by the same manager as every password login:

```text
AUTHENTICATION success: user=partner-reports authorities=[ROLE_PARTNER]
```

The API chain now has 14 filters instead of 13; `GET /api/admin/filter-chains` lists `AuthenticationFilter` at position 7, just before `BasicAuthenticationFilter`.

#### Verification

```bash
./mvnw test -Dtest=ApiKeyEndpointTests
```

#### Common mistakes

- Keeping the default success handler: the first valid key answers with a redirect to `/` instead of the report.
- Registering the filter as a `@Bean` or `@Component`: it also runs outside the chain, on the web pages too.
- Adding the filter to the web chain as well. Browsers do not send keys; there it would only widen the attack surface.

> **Checkpoint #4**
>
> **Question.** In Step 5 the provider existed and the key was ignored. In Step 6 we did not touch the provider, and the key works. What exactly did Step 6 add?
>
> **Answer.** Somebody who asks the question. A provider answers questions about tokens; a filter turns a request into a token and asks the manager. The `AuthenticationFilter` with our converter is the first code that ever builds an `ApiKeyAuthenticationToken` from a request. The pattern is always the same: a filter (or our own controller, as in 01.07) builds the token, the manager picks the provider, the provider decides.

### Step 7 · Watch the rejected keys

- **Goal:** See what each kind of bad key does, from outside and in the log.
- **Why it matters:** The operations team wanted two things: a log that explains every refusal, and no key in that log.
- **Files created:** none
- **Files changed:** none: the events are published by the manager of 01.07, the log lines by the `SecurityEventLogger` of 01.02.

#### Code

No new code. Send the three bad keys:

```bash
curl -i -H "X-API-Key: bks_reports_000000000000dead" http://localhost:8080/api/partner/report
curl -i -H "X-API-Key: bks_reports_2025a1b2c3d4e5f6" http://localhost:8080/api/partner/report
curl -i -H "X-API-Key: sk_live_9a8b7c6d5e4f3a2b"     http://localhost:8080/api/partner/report
```

#### Expected result

Three times the same answer:

```text
HTTP/1.1 401
Content-Length: 0
```

Three different log lines:

```text
AUTHENTICATION failure: user=bks_...dead reason=BadCredentialsException
AUTHENTICATION failure: user=bks_...e5f6 reason=DisabledException
AUTHENTICATION failure: user=sk_l...3a2b reason=ProviderNotFoundException
```

#### Explanation

The first two exceptions come from our provider. The third does not: our provider returned `null`, the `DaoAuthenticationProvider` does not support API key tokens, and the manager has no parent. With nobody left to ask, the `ProviderManager` throws `ProviderNotFoundException` itself. It is an `AuthenticationException` like the others, so the filter answers 401 and the manager publishes a failure event.

The responses carry no body and no `WWW-Authenticate` header, unlike a missing Basic login. They come from the `AuthenticationFilter`'s default failure handler, which only sets the status. That is acceptable for a script, which reads the status code. Tutorial 01.11 (AuthenticationEntryPoint) shows how to give such answers a proper body and challenge.

The `user=` values are the masked principals of Step 2. The tests prove the full key never appears in the output.

#### Verification

```bash
./mvnw test -Dtest=SecurityEventsTests#eachRejectedKeyHasItsOwnReason+theKeyItselfNeverReachesTheLog
```

#### Common mistakes

- Sending the reason to the caller ("key revoked"). It tells an attacker which of their stolen keys used to be valid.
- Logging `authentication.getCredentials()` while debugging and forgetting to remove it.

> **Checkpoint #5**
>
> **Question.** A caller sends a wrong key *and* alice's correct Basic header. Will Basic "rescue" the request?
>
> **Answer.** No, it gets 401. The API key filter runs first, finds a header, asks the manager and gets an exception. Its failure handler answers 401 and does not call the rest of the chain, so `BasicAuthenticationFilter` never sees the request. A request that presents a bad credential is refused, even if it also carries a good one. The test `theKeyIsCheckedFirstAndAWrongKeyIsNotRescuedByBasic` proves it.

### Step 8 · Offer the key in Swagger UI and prove it with tests

- **Goal:** Let developers try the key in Swagger UI, and cover every row of the behaviour matrix with a test.
- **Why it matters:** The partner's developers will test with Swagger UI; the tests keep the behaviour from changing silently.
- **Files created:** `ApiKeys.java`, `apikey/ProviderChainTests.java`, `apikey/ApiKeyStoreTests.java`, `web/ApiKeyEndpointTests.java`
- **Files changed:** `config/OpenApiConfig.java`, `SecurityEventsTests`, `RealServerStatusCodeTests`, `AuthenticationManagerTests`, `ManagerPerChainTests`

#### Code

One more security scheme makes Swagger UI's *Authorize* dialog offer an `X-API-Key` field next to *basicAuth*. It changes the documentation only, not security.

```java
@SecurityScheme(name = OpenApiConfig.API_KEY, type = SecuritySchemeType.APIKEY, in = SecuritySchemeIn.HEADER,
        paramName = "X-API-Key")
```

The most instructive new test builds a `ProviderManager` by hand with our provider and a second, recording provider, and shows the manager's rules one by one:

```java
@Test
void nullMeansTheNextProviderDecides() {
    ProviderManager manager = new ProviderManager(ours, other);

    Authentication result = manager.authenticate(ApiKeyAuthenticationToken.unauthenticated(FOREIGN));

    assertThat(other.asked).hasSize(1);
    assertThat(result.getName()).isEqualTo("other-system-client");
}

@Test
void anAccountStatusExceptionStopsTheSearch() {
    ProviderManager manager = new ProviderManager(ours, other);

    assertThatThrownBy(() -> manager.authenticate(ApiKeyAuthenticationToken.unauthenticated(REVOKED)))
            .isInstanceOf(DisabledException.class);
    assertThat(other.asked).isEmpty();
}
```

#### Expected result

```bash
./mvnw test
[INFO] Tests run: 147, Failures: 0, Errors: 0, Skipped: 0
```

#### Explanation

The 110 tests of 01.07 still pass, except the four that counted providers and login filters; they now expect two providers and three login filters. 37 tests are new. The provider tests need no Spring context and run in milliseconds: a provider is a plain object. For Swagger UI, log in on the web chain as bob, click *Authorize*, paste the key into *apiKey*, and call `GET /api/partner/report`.

#### Verification

Run the Postman collection: twelve requests, from the valid key to the manager view.

#### Common mistakes

- Testing a provider only through HTTP. Its three answers are much easier to see, and to keep, in a plain unit test.

## 6. Verify the Behaviour

### Behaviour matrix

| # | Scenario / request | Expected | Observable evidence | Why |
| --- | --- | --- | --- | --- |
| 1 | active key, `GET /api/partner/report` | 200 | the report, no cookie; log `success: user=partner-reports` | our provider accepts the key; role PARTNER |
| 2 | active key, `GET /api/public/whoami` | 200 | `partner-reports`, `ROLE_PARTNER`, `ApiKeyAuthenticationToken` | the provider's answer is the caller |
| 3 | active key, `GET /api/hello` | 200 | greeting | `authenticated()` is enough |
| 4 | active key, `GET /api/user/profile` | 403 | log `AUTHORIZATION denied: user=partner-reports` | no ROLE_USER |
| 5 | unknown `bks_` key | 401 | empty body, no challenge; log `BadCredentialsException` | provider throws |
| 6 | revoked key | 401 | same; log `DisabledException` | provider throws |
| 7 | foreign `sk_live_` key | 401 | same; log `ProviderNotFoundException` | provider abstains, nobody else |
| 8 | unknown key on `/api/public/whoami` | 401 | no body | authentication before authorization |
| 9 | empty `X-API-Key` header | 401 | `WWW-Authenticate: Basic` | no key: anonymous, Basic entry point |
| 10 | wrong key and alice's Basic header | 401 | no challenge | key filter stops the request first |
| 11 | partner, Basic, `GET /api/partner/report` | 200 | the report | `DaoAuthenticationProvider`, as in 01.07 |
| 12 | active key on `GET /account` (web chain) | 302 | `Location: /login` | the web chain has no key filter |
| 13 | key as password on `POST /api/auth/login` | 401 | problem+json | the endpoint asks for passwords only |
| 14 | bob, `GET /api/admin/authentication-manager` | 200 | two providers; three login filters | the inspector |
| 15 | active key, same endpoint | 403 | role ADMIN required | authorization |

### Why did this happen?

**Rows 1 to 3.** The `AuthenticationFilter` found a header, the converter built an unauthenticated `ApiKeyAuthenticationToken`, and the `ProviderManager` skipped the `DaoAuthenticationProvider` (it does not support that class) and asked ours. Our provider found the hash and returned a new token with the client's name and role. From then on, the request is `partner-reports`.

**Row 4.** Authentication worked; the rule for `/api/user/**` needs ROLE_USER. A provider decides *who*, never *what they may do*.

**Rows 5 and 6.** Our provider threw. Note the different exception types: the log shows them, the caller does not. Revoked is an account status, like carol's disabled account.

**Row 7.** Our provider returned `null`. The manager had no other supporting provider and no parent, so it threw `ProviderNotFoundException`. Chapter 9 walks through the loop that decides this.

**Row 8.** The key filter runs before the `AuthorizationFilter`. A bad credential is refused even on a public endpoint, exactly like a wrong Basic password in 01.05.

**Row 9.** An empty header is "no key", not a wrong key: the converter returns `null`. The request continues anonymous, and the HTTP Basic entry point answers with its challenge. This is the difference between "401 + challenge" (nobody tried) and "401, no challenge" (somebody tried a key and failed).

**Row 10.** See Checkpoint #5.

**Rows 11 to 13.** Everything that is not an API key on the API chain still goes to the password provider. The web chain and the JSON login endpoint never build an API key token.

**Rows 14 and 15.** The inspector of 01.07, extended. The API chain has two login filters, and both call the same manager bean.

> **Checkpoint #6**
>
> **Question.** Rows 5 and 9 both end in 401. How can a client tell, from the response alone, whether its key was refused or whether it sent no credentials at all?
>
> **Answer.** By the `WWW-Authenticate` header. Row 9 has it: nobody tried to authenticate, so the entry point invites the client to use HTTP Basic. Row 5 has none and an empty body: the `AuthenticationFilter` tried the key, the manager refused it, and its failure handler only set the status. The difference is about *which component* answered, not about how wrong the request was.

## Part 3 · Understand

Now that the application works, name the concepts, read the code as a whole, and look inside Spring Security.

## 7. Core Concepts

**Reused from earlier tutorials:** authentication before authorization (01.02), the user store and `UserDetailsService` (01.03), hashes (01.04), the HTTP Basic filter and its entry point (01.05), filter chains and filter order (01.06), `AuthenticationManager`, `ProviderManager`, events and credential erasure (01.07). **Met here, taught later:** the `SecurityContext` that holds the result during the request (01.09), shaping 401 answers with an `AuthenticationEntryPoint` (01.11), a second factor as a provider (module 13), key design, scopes and rotation (module 28).

#### AuthenticationProvider

- **You see:** An interface with two methods, `supports(Class)` and `authenticate(Authentication)`. Our `ApiKeyAuthenticationProvider` implements it.
- **Spring stores:** A list of providers inside each `ProviderManager`, in the order you gave it. The bean's list is `[DaoAuthenticationProvider, ApiKeyAuthenticationProvider]`.
- **Why it matters:** It is where a login is really checked. A new kind of credential means a new provider; the manager, the filters and the events stay the same.
- **Mistakes:** Reading the request inside a provider. A provider sees tokens, never HTTP (Step 5).

#### supports(Class)

- **You see:** `ApiKeyAuthenticationToken.class.isAssignableFrom(authentication)`.
- **Spring stores:** Nothing. The `ProviderManager` calls it for every provider and every login, before anything else.
- **Why it matters:** It routes the question. Because of it, alice's password never reaches our provider, and the script's key never reaches the `DaoAuthenticationProvider` (Checkpoint #3).
- **Mistakes:** Returning true for every class "to be safe". Then `authenticate` receives tokens it cannot read and has to cast blindly.

#### The three answers of authenticate(...)

- **You see:** `return result;`, `throw new BadCredentialsException(...)`, `return null;`.
- **Spring stores:** The first non-null result ends the search. An exception is remembered as the last one, or, for an account status exception, ends the search at once. `null` is forgotten: the next provider is asked.
- **Why it matters:** It lets several providers share one manager without knowing each other. "Not mine" and "wrong" are different statements, and the manager treats them differently (Chapter 6, rows 5 to 7).
- **Mistakes:** Returning `null` for a key you issued but cannot find. That hides a wrong key behind `ProviderNotFoundException`, or lets a later, weaker provider accept it.

The same contract as a table, with the manager's reaction:

| The provider | The ProviderManager | In this project |
| --- | --- | --- |
| returns an authenticated token | stops, erases credentials, publishes success, returns it | active key; alice's password |
| throws `BadCredentialsException` (or another non-status exception) | remembers it, asks the next supporting provider | unknown `bks_` key |
| throws an `AccountStatusException` (`DisabledException`, `LockedException`, ...) | stops at once, publishes failure, rethrows | revoked key; carol; frank |
| returns `null` | asks the next supporting provider | `sk_live_` key |
| is skipped (`supports` false) | never calls it | our provider for alice |
| nobody gave a result, nobody threw | asks the parent, or throws `ProviderNotFoundException` | `sk_live_` key |

#### A custom Authentication token

- **You see:** `ApiKeyAuthenticationToken`, with `unauthenticated(key)` and `authenticated(clientId, authorities)`.
- **Spring stores:** The authenticated one in the `SecurityContext` of the request; controllers and rules read it from there (01.09). `/api/public/whoami` shows its class.
- **Why it matters:** Its class is the routing key for `supports`. Its principal decides what `getName()`, the events and the logs show.
- **Mistakes:** A raw key as principal (it is logged); a public `setAuthenticated(true)` (anyone can "authenticate" a token).

#### AuthenticationConverter and AuthenticationFilter

- **You see:** `ApiKeyAuthenticationConverter.convert(request)` and `new AuthenticationFilter(manager, converter)` in the API chain.
- **Spring stores:** The filter in the chain at position 7, with the manager, the converter, a success handler and a failure handler.
- **Why it matters:** It is the bridge between HTTP and the provider: request in, token out, manager asked. `BasicAuthenticationFilter` follows exactly the same idea with its own converter for the `Authorization` header.
- **Mistakes:** The default success handler (a redirect) on an API; a filter registered as a bean (it runs twice).

#### API key

- **You see:** `X-API-Key: bks_reports_5f1c9a7e2d4b8036`: a long random string with a prefix that names the issuer.
- **Spring stores:** Nothing: Spring Security has no built-in API key support. We store the SHA-256 hash in our own `ApiKeyStore`.
- **Why it matters:** It identifies a program. It can be issued, revoked and replaced without touching a person's account.
- **Mistakes:** Storing or logging it in clear text; sending it over plain HTTP; giving it to a browser.

### A state diagram of a key

```mermaid
flowchart TB
    I["issued<br/>key shown once, hash stored"] --> A["active<br/>provider returns a token"]
    A --> R["revoked<br/>provider throws DisabledException"]
    R --> X["deleted<br/>provider throws BadCredentialsException"]
    A -. "rotation: a new key is issued first" .-> I
```

*Figure 7.1 - The life of an API key, as our provider sees it.*

The project contains one key in each of the two middle states. A deleted key is the "unknown key" of row 5. Rotation, issuing the new key before revoking the old one, is what the partner did when `partner-reports` replaced `partner-reports-2025`; module 28 automates it.

> **Checkpoint #7**
>
> **Question.** A colleague proposes: "Let the API key provider support `UsernamePasswordAuthenticationToken` too, and treat the password as a key when the user name is `apikey`." What would go wrong?
>
> **Answer.** Both providers would now support the same token class, so every password login would be shown to both, their order would decide who answers, and a failure of one would be hidden by the other. The key would also travel as a "password": the JSON login endpoint, which only knows user names and passwords, would suddenly accept keys, and every client would appear in the events under the same name, `apikey`. A credential of a new kind deserves a token of its own; that is what keeps the providers independent.

## 8. Source Code Deep Dive

### Component diagram

```mermaid
flowchart TB
    SC["SecurityConfig<br/>API chain + web chain"] --> AF["AuthenticationFilter<br/>(not a bean)"]
    AF --> CV["ApiKeyAuthenticationConverter"]
    AF --> AM["AuthenticationManager bean"]
    AC["AuthenticationConfig"] --> AM
    AM --> DAO["DaoAuthenticationProvider"]
    AM --> AK["ApiKeyAuthenticationProvider<br/>(not a bean)"]
    AK --> KS["ApiKeyStore bean"]
    KC["ApiKeyConfig"] --> KS
    KS --> CL["ApiClient records"]
    CV --> TK["ApiKeyAuthenticationToken"]
    AK --> TK
    INS["AuthenticationManagerInspector"] -.-> AF
    INS -.-> AM
```

*Figure 8.1 - Components of 01.08. Only the key store is a new bean.*

#### ApiKeyAuthenticationProvider

- **Purpose:** Checks API keys.
- **Responsibilities:** Say which tokens it supports; for a `bks_` key, look up the client, refuse unknown and revoked keys, build the authenticated token; abstain for other keys.
- **Dependencies:** `ApiKeyStore`, given in the constructor.
- **Lifecycle:** Created once, in `AuthenticationConfig.authenticationManager(...)`, when the manager bean is built at startup. Called on every request that carries a key.
- **Relationships:** Held by the manager bean's `ProviderManager`, second in its list. Never seen by the web chain.
- **Methods:** `supports`: a class check, no state. `authenticate`: the four numbered steps of Step 4. `getApiKeyStore`: only for the inspector.
- **Design decisions:** Stateless and thread-safe: one instance serves all requests at once. No logging of the key, only of the masked name (debug level). Unknown keys get the same exception type as wrong passwords.

#### ApiKeyAuthenticationToken

- **Purpose:** The question and the answer of an API key login.
- **Responsibilities:** Carry the key before the check, the client and its authorities after it; mask the key in its name; erase the key on request.
- **Dependencies:** `AbstractAuthenticationToken` (authorities, details, the authenticated flag, `getName()`).
- **Lifecycle:** Unauthenticated: created by the converter, lives for one call of `authenticate`. Authenticated: created by the provider, lives in the `SecurityContext` until the end of the request.
- **Relationships:** Built by `ApiKeyAuthenticationConverter` and `ApiKeyAuthenticationProvider`; read by the rules, the events and `whoami`.
- **Methods:** `unauthenticated`, `authenticated` (factories, private constructor); `getCredentials`, `getPrincipal`; `setAuthenticated` (only false); `eraseCredentials`; `mask`.
- **Design decisions:** Factory methods with telling names instead of public constructors, like Spring's own tokens since 5.x. The masked principal is computed once, when the token is created.

#### ApiKeyAuthenticationConverter

- **Purpose:** Reads the `X-API-Key` header.
- **Responsibilities:** No header or blank: `null`. Otherwise: an unauthenticated token with the trimmed key.
- **Dependencies:** None.
- **Lifecycle:** Created with the filter at startup; called once per request on `/api/**`.
- **Relationships:** Used only by the `AuthenticationFilter`.
- **Methods:** `convert(HttpServletRequest)`.
- **Design decisions:** It never throws and never checks: a request without a key must pass untouched so that HTTP Basic still works.

#### ApiKeyStore, ApiClient, ApiKeyConfig

- **Purpose:** The API clients and the hashes of their keys.
- **Responsibilities:** Find a client by key (via its SHA-256 hash); list the clients.
- **Dependencies:** `MessageDigest`, `HexFormat`.
- **Lifecycle:** A bean, created at startup by `ApiKeyConfig`; read-only afterwards.
- **Relationships:** Read by the provider; describes itself to the inspector.
- **Methods:** `findByKey`, `clients`, `sha256`.
- **Design decisions:** A class, not an interface, to keep the step small; module 28 replaces it with a database-backed store behind the same method.

#### AuthenticationConfig (changed)

- **Purpose:** Builds both managers.
- **Responsibilities:** The bean: password provider first, key provider second. The web chain's manager: password provider over the people-only store.
- **Dependencies:** `UserDetailsService`, `UserDetailsPasswordService`, `PasswordEncoder`, `AuthenticationEventPublisher`, and now `ApiKeyStore`.
- **Lifecycle:** At startup.
- **Relationships:** Its bean is used by the API chain's two login filters and by `LoginController`.
- **Methods:** `authenticationManager`, `webAuthenticationManager`, `daoProvider`, `providerManager(publisher, providers...)`.
- **Design decisions:** The 01.07 helper is split so that the "manager settings" (publisher, erasure) are written once for any list of providers.

#### SecurityConfig (changed)

- **Purpose:** The two chains.
- **Responsibilities:** New: build the API key filter and place it before `BasicAuthenticationFilter` in the API chain.
- **Dependencies:** The manager bean.
- **Lifecycle:** At startup.
- **Relationships:** The web chain is unchanged.
- **Methods:** `apiSecurityFilterChain`, `apiKeyFilter` (static helper, not a bean), `webSecurityFilterChain`.
- **Design decisions:** The key filter runs first, so that a request with a key is decided by the key. The rules are untouched: `/api/partner/**` still needs PARTNER, whatever the credential.

> **Checkpoint #8**
>
> **Question.** Two scripts call the API at exactly the same moment with different keys. Both requests reach the same `ApiKeyAuthenticationProvider` instance. Is that a problem?
>
> **Answer.** No. The provider has no fields that change: it only reads the key store and returns new objects. Everything that differs between the requests travels in the token argument and in the returned token. That is why providers are written stateless, and why a provider must never keep "the current client" in a field.

## 9. Spring Security Internals

### The security flow

```mermaid
flowchart TB
    R["GET /api/partner/report<br/>X-API-Key: bks_..."] --> F["FilterChainProxy picks the API chain (01.06)"]
    F --> AF["7 AuthenticationFilter"]
    AF --> C{"converter:<br/>header present?"}
    C -- "no" --> BF["8 BasicAuthenticationFilter (01.05)"]
    C -- "yes" --> PM["ProviderManager.authenticate(token)"]
    PM -- "token" --> SCX["SecurityContext for this request"]
    SCX --> AZ["14 AuthorizationFilter<br/>hasRole PARTNER?"]
    PM -- "AuthenticationException" --> FH["failure handler<br/>401, chain stops"]
    BF --> AZ
    AZ -- "yes" --> CTRL["PartnerController"]
    AZ -- "no" --> D["403, or 401 + challenge if anonymous"]
```

*Figure 9.1 - Security flow. The key is decided at filter 7; the rules at filter 14 do not care how the caller authenticated.*

### The filter chain

The web chain is unchanged from 01.07. The API chain has one more filter:

| # | Filter |
|---|---|
| 1 | `DisableEncodeUrlFilter` |
| 2 | `WebAsyncManagerIntegrationFilter` |
| 3 | `SecurityContextHolderFilter` |
| 4 | `HeaderWriterFilter` |
| 5 | `CsrfFilter` |
| 6 | `LogoutFilter` |
| 7 | **`AuthenticationFilter`** |
| 8 | **`BasicAuthenticationFilter`** |
| 9 | `RequestCacheAwareFilter` |
| 10 | `SecurityContextHolderAwareRequestFilter` |
| 11 | `AnonymousAuthenticationFilter` |
| 12 | `SessionManagementFilter` |
| 13 | `ExceptionTranslationFilter` |
| 14 | `AuthorizationFilter` |

*API chain, 14 filters. Green: the two filters that call the AuthenticationManager bean. The AuthenticationFilter (7) is new: it reads X-API-Key and runs before HTTP Basic (8). Bold: the filters used in this tutorial.*

*Figure 9.2 - The API chain of 01.08. addFilterBefore(..., BasicAuthenticationFilter.class) put the new filter at position 7.*

### Inside ProviderManager.authenticate

This is the loop that decides every row of the behaviour matrix. Simplified from Spring Security 7.2:

```text
Class<?> toTest = authentication.getClass();
AuthenticationException lastException = null;
Authentication result = null;
for (AuthenticationProvider provider : getProviders()) {
    if (!provider.supports(toTest)) {
        continue;                                       // skipped: Checkpoint #3
    }
    try {
        result = provider.authenticate(authentication);
        if (result != null) {
            copyDetails(authentication, result);
            break;                                      // first answer wins
        }
    }
    catch (AccountStatusException | InternalAuthenticationServiceException ex) {
        prepareException(ex, authentication);         // publish failure event
        throw ex;                                       // revoked key: stop at once
    }
    catch (AuthenticationException ex) {
        lastException = ex;                             // unknown key: remember, go on
    }
}
if (result == null && parent != null) {
    result = parent.authenticate(authentication);       // none in our managers
}
if (result != null) {
    if (eraseCredentialsAfterAuthentication && result instanceof CredentialsContainer container) {
        container.eraseCredentials();
    }
    eventPublisher.publishAuthenticationSuccess(result);
    return result;
}
if (lastException == null) {
    lastException = new ProviderNotFoundException("No AuthenticationProvider found for " + toTest.getName());
}
prepareException(lastException, authentication);       // publish failure event
throw lastException;
```

Follow the three bad keys through it. The unknown key: `DaoAuthenticationProvider` is skipped, ours throws `BadCredentialsException`, which is remembered; no more providers, no parent, so it is thrown. The revoked key: ours throws `DisabledException`, an `AccountStatusException`, which leaves the loop at once. The foreign key: ours returns `null`, nothing is remembered, so `lastException` is still null and the manager creates a `ProviderNotFoundException`. The `DefaultAuthenticationEventPublisher` maps each exception to its event class: `AuthenticationFailureBadCredentialsEvent`, `AuthenticationFailureDisabledEvent`, `AuthenticationFailureProviderNotFoundEvent`.

### Sequence of a valid key

```mermaid
sequenceDiagram
    participant S as Script
    participant AF as AuthenticationFilter
    participant CV as Converter
    participant PM as ProviderManager
    participant DAO as DaoAuthenticationProvider
    participant AK as ApiKeyAuthenticationProvider
    participant AZ as AuthorizationFilter
    S->>AF: GET /api/partner/report + X-API-Key
    AF->>CV: convert(request)
    CV-->>AF: unauthenticated token (bks_...8036)
    AF->>PM: authenticate(token)
    PM->>DAO: supports(ApiKeyAuthenticationToken)?
    DAO-->>PM: false
    PM->>AK: supports(...)? true
    PM->>AK: authenticate(token)
    AK-->>PM: authenticated token (partner-reports)
    PM->>PM: eraseCredentials, publish success
    PM-->>AF: result
    AF->>AF: SecurityContext for this request
    AF->>AZ: chain.doFilter (no-op success handler)
    AZ-->>S: 200
```

*Figure 9.3 - Sequence diagram of a valid key.*

### What AuthenticationFilter does

`AuthenticationFilter` is a small, generic filter in `spring-security-web`. Per request it:

1. checks its request matcher (by default: every request of its chain);
2. calls the converter; on `null` it calls the next filter and is done;
3. asks its `AuthenticationManagerResolver` for a manager (with our constructor: always the bean) and calls `authenticate`;
4. on success: creates an empty `SecurityContext`, puts the result into it, stores it in the `SecurityContextHolder` and in its `SecurityContextRepository` (by default only as a request attribute, so nothing outlives the request), then calls the success handler; the success handler's default form `onAuthenticationSuccess(request, response, chain, authentication)` calls our empty handler and then `chain.doFilter(...)`;
5. on `AuthenticationException`: clears the context and calls the failure handler, by default `AuthenticationEntryPointFailureHandler` with an `HttpStatusEntryPoint(401)`, which sets the status and nothing else. The chain does not continue.

The defaults are made for login pages, which is why the success handler had to change. The `SecurityContext` and its repository are the topic of 01.09.

### Why the two 401s look different

```mermaid
flowchart TB
    A["request on /api/**"] --> K{"X-API-Key?"}
    K -- "yes, refused" --> FH["AuthenticationFilter failure handler<br/>HttpStatusEntryPoint: 401, nothing else"]
    K -- "no" --> B{"Basic header?"}
    B -- "yes, refused" --> BE["BasicAuthenticationEntryPoint<br/>401 + WWW-Authenticate"]
    B -- "no" --> AN["anonymous"] --> AZ{"rule allows anonymous?"}
    AZ -- "no" --> ET["ExceptionTranslationFilter<br/>BasicAuthenticationEntryPoint: 401 + WWW-Authenticate"]
    AZ -- "yes" --> OK["controller"]
```

*Figure 9.4 - Request flow. Three components can answer 401, and each answers its own way.*

HTTP Basic uses one entry point for both its own failures and anonymous requests, so they look alike. Our key filter has its own failure handler. Making all of them answer in one consistent way, with a JSON body, is exactly what tutorial 01.11 does with an `AuthenticationEntryPoint`.

### Where FACTOR_PASSWORD comes from

alice's and bob's tokens carry an authority `FACTOR_PASSWORD`; the script's token does not. In Spring Security 7, `DaoAuthenticationProvider` adds a `FactorGrantedAuthority` to every successful password login, recording *how* the user proved their identity. Our provider adds none, because an API key is not one of Spring's built-in factors. Module 13 uses these factor authorities for multi-factor authentication.

### Watching it with TRACE

With `logging.level.org.springframework.security.authentication=TRACE` the `ProviderManager` logs each provider it tries, for example `Authenticating request with ApiKeyAuthenticationProvider (2/2)`. For an `sk_live_` key you see the provider tried and then the failure, with nothing in between: that is the `null`.

## Part 4 · Produce

What goes wrong with custom providers, what changes in production, and how to explain it in an interview.

## 10. Common Mistakes

### 1 · Publishing the provider as a bean

> **❌ Wrong approach**
>
> ```java
@Component
public class ApiKeyAuthenticationProvider implements AuthenticationProvider { ... }
```

**Why it happens.** It feels natural to let Spring create every class. Many blog posts do it. **Risk.** In an application without its own manager (like 01.06), Spring Security's global manager is built from that single `AuthenticationProvider` bean *instead of* a `DaoAuthenticationProvider` over your `UserDetailsService`. Every password login stops working, and the only hint is a warning at startup: `Global AuthenticationManager configured with an AuthenticationProvider bean. UserDetailsService beans will not be used ...`. With two or more provider beans the opposite happens: none of them is added to the global manager.

> **✅ Correct approach**
>
> ```text
new ProviderManager(List.of(daoProvider(...), new ApiKeyAuthenticationProvider(apiKeyStore)))
```

**Verification.** `GET /api/admin/authentication-manager` lists both providers; `theBeanIsAProviderManagerWithDaoThenApiKeyProvider`; no such warning in the startup log.

### 2 · A provider without a filter

> **❌ Wrong approach**
>
> ```java
// Step 5 only: the provider is in the manager, nobody builds its token
return providerManager(publisher, daoProvider(...), new ApiKeyAuthenticationProvider(apiKeyStore));
```

**Why it happens.** The provider is the interesting part, so it is easy to believe it is the whole job. **Risk.** The key is silently ignored; requests fall back to Basic and get its challenge (Step 5). Nothing fails at startup.

> **✅ Correct approach**
>
> ```text
.addFilterBefore(apiKeyFilter(authenticationManager), BasicAuthenticationFilter.class)
```

**Verification.** `GET /api/admin/filter-chains` lists `AuthenticationFilter`; `theScriptReadsThePartnerReportWithItsKey`.

### 3 · The default success handler on an API

> **❌ Wrong approach**
>
> ```text
return new AuthenticationFilter(authenticationManager, new ApiKeyAuthenticationConverter());
```

**Why it happens.** `AuthenticationFilter` looks complete out of the box. **Risk.** Its default success handler is the one of login forms. A valid key gets `302 Location: /` instead of the report. Scripts that follow redirects end up on the web chain's home page.

> **✅ Correct approach**
>
> ```text
filter.setSuccessHandler((request, response, authentication) -> { });
```

**Verification.** Remove the line and call `/api/partner/report` with the key: 302. Put it back: 200.

### 4 · "Not mine" answered as "wrong" (or the reverse)

> **❌ Wrong approach**
>
> ```text
ApiClient client = apiKeyStore.findByKey(key).orElse(null);
if (client == null) {
    return null;       // an unknown bks_ key "is not mine"
}
```

**Why it happens.** `null` looks like the polite answer to "I could not find it". **Risk.** The decision moves to whoever comes next. Today that is nobody, so the log says `ProviderNotFoundException`, which hides a guessing attack. Tomorrow a second provider is added that accepts more keys, and it gets a chance to accept a key we should have refused.

> **✅ Correct approach**
>
> ```text
if (!key.startsWith(KEY_PREFIX)) return null;                      // really not ours
ApiClient client = apiKeyStore.findByKey(key)
        .orElseThrow(() -> new BadCredentialsException("Unknown API key"));   // ours, and wrong
```

**Verification.** `anUnknownKeyIsBadCredentials`; the log reason for row 5 is `BadCredentialsException`.

### 5 · Logging or storing the key in clear text

> **❌ Wrong approach**
>
> ```text
return new ApiKeyAuthenticationToken(key, key, List.of(), false);   // principal = key
new ApiClient("partner-reports", "bks_reports_5f1c9a7e2d4b8036", ...); // stored as is
```

**Why it happens.** The key "identifies the caller", so it seems a natural principal; and it is "not a password", so hashing seems unnecessary. **Risk.** Every failed request writes a working credential into the log. Every copy of the configuration or database is a set of working keys.

> **✅ Correct approach**
>
> ```text
new ApiKeyAuthenticationToken(mask(key), key, List.of(), false);   // name "bks_...8036"
new ApiClient("partner-reports", ApiKeyStore.sha256(key), ...);    // hash only
```

**Verification.** `theKeyItselfNeverReachesTheLog`, `noKeyIsStoredInClearText`.

### 6 · Returning the incoming token as the result

> **❌ Wrong approach**
>
> ```text
authentication.setAuthenticated(true);
return authentication;
```

**Why it happens.** It is the shortest code. **Risk.** With our token it throws, by design. With a token that allows it, the result has no authorities, still carries the raw key as credential and the masked key as name: `whoami` would show `bks_...8036` instead of the client, and every rule based on roles would deny.

> **✅ Correct approach**
>
> ```text
return ApiKeyAuthenticationToken.authenticated(client.clientId(), authorities);
```

**Verification.** `nobodyCanSimplyDeclareATokenAuthenticated`, `aValidKeyReturnsANewAuthenticatedTokenForTheClient`.

### 7 · Comparing keys in a controller

> **❌ Wrong approach**
>
> ```java
@GetMapping("/report")
MessageResponse report(@RequestHeader("X-API-Key") String key) {
    if (!key.equals(expectedKey)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    ...
}
```

**Why it happens.** It works for one endpoint in five minutes. **Risk.** The rules of `SecurityConfig` never see the caller, so `hasRole("PARTNER")` cannot apply; there are no events; the next endpoint forgets the check; and the request is still anonymous for everything else.

> **✅ Correct approach**
>
> Token, provider, converter and filter, as in this tutorial. The controller stays free of security code.

**Verification.** `theKeyMakesTheCallerTheClientWithItsRole`: the request is authenticated before any controller runs.

## 11. Production Considerations

### Security risks and best practices

- **HTTPS only.** An API key is a bearer credential: whoever has it is the client. Never accept it over plain HTTP.
- **Generate, do not invent.** Use at least 128 bits from a `SecureRandom`, encoded, behind a prefix that names the issuer and maybe the environment (`bks_live_`, `bks_test_`). The prefix also lets secret scanners on code hosting sites recognise a leaked key.
- **Hash with SHA-256, compare by lookup.** As in Step 3. If you ever compare a key with a stored value directly, use `MessageDigest.isEqual`, which takes the same time whatever the input, instead of `String.equals`.
- **One key per client and purpose,** with the smallest role that works. Module 28 adds scopes per key.
- **Same answer for every failure.** Unknown, revoked and foreign keys already get the same 401 (row 5 to 7).
- **Brute force.** Random keys cannot be guessed, but a flood of guesses still costs CPU and log space. Rate-limit failed key attempts per IP address (module 12).

### Performance

The provider runs on every request with a key: one SHA-256 hash (microseconds) and one map lookup. With a database store, cache the lookup for a short time, and remember that a cached key stays valid until the cache entry expires, which delays revocation. A BCrypt check per request would cost tens of milliseconds of CPU each time; that is why passwords are checked once per session or login, not per request.

### Scalability

The API chain stays stateless: nothing is stored between requests, so any number of instances can serve the script. The key store, on the other hand, must be shared. An in-memory store like ours only works because the keys are in the code; a real store lives in a database or a secrets service, so that a revocation reaches every instance.

### Observability, logging and monitoring

- Log the client id on success and the masked key and the reason on failure, as the `SecurityEventLogger` does. Never the key, never the hash.
- Alert on `DisabledException` for API keys: somebody is still using a revoked key, either a forgotten script or a stolen key.
- Count `ProviderNotFoundException`: many of them mean clients send keys of another system to you, often a configuration mix-up on their side.
- Record the last use of each key; unused keys are candidates for revocation.

### Containerization and cloud deployment

Nothing changes in the image. In front of the application, a gateway or load balancer must pass the `X-API-Key` header through and must not log it; check the access log format of every hop. Some API gateways validate keys themselves; then the application should still authenticate the caller, for example by a header the gateway sets and only the gateway can reach.

### Configuration and secrets

Only hashes belong in configuration, and even those are better in a database, where keys can be added and revoked without a deployment. The clear key is shown to the client once, through a secure channel, and then exists only on the client's side, in its own secrets store.

### Maintenance and upgrades

`AuthenticationProvider` has not changed in many years, and `AuthenticationFilter` is stable. Two things to watch on upgrades: the default handlers of `AuthenticationFilter`, and Spring Security's growing factor support (`FactorGrantedAuthority`, `setMfaEnabled` on the filter), which may give API keys a factor of their own one day. The tests of this tutorial pin the behaviour, so a change shows up as a failing test.

> **About the header name**
>
> `X-API-Key` is the name most APIs use, so clients and tools expect it. RFC 6648 recommends against new `X-` header names in general; if you design a new standard header, choose a name without the prefix. For a private API, consistency with what clients know usually wins.

## 12. Interview Preparation

### Beginner questions

**1. What is an AuthenticationProvider?**

**Short answer:** The component that checks one kind of credential: `supports(Class)` and `authenticate(Authentication)`.

**Detailed explanation:** A `ProviderManager` holds a list of providers. For each login it asks the providers that support the token's class until one of them answers.

**Real-world context:** `DaoAuthenticationProvider` checks user names and passwords; this project adds one for API keys.

**2. What is the difference between an AuthenticationManager and an AuthenticationProvider?**

**Short answer:** The manager is the single entry point that callers use; providers do the actual checks behind it.

**Detailed explanation:** Filters and our own code only know `AuthenticationManager.authenticate`. The `ProviderManager` picks a provider by token type and combines their answers.

**Real-world context:** Adding API keys did not change a single caller of the manager.

**3. What does supports() do?**

**Short answer:** It tells the manager whether the provider can check this class of token at all.

**Detailed explanation:** Providers whose `supports` returns false are skipped without being called, so each provider only receives the tokens it understands.

**Real-world context:** alice's password never reaches the API key provider.

### Intermediate questions

**4. What does it mean when authenticate() returns null?**

**Short answer:** "I cannot decide this one": the manager asks the next provider.

**Detailed explanation:** If every supporting provider returns null and there is no parent, the manager throws `ProviderNotFoundException`. Null is for credentials of a supported type that belong to somebody else.

**Real-world context:** Our provider abstains for keys without the `bks_` prefix.

**5. A provider throws BadCredentialsException. Can a later provider still succeed?**

**Short answer:** Yes. Only account status exceptions stop the search.

**Detailed explanation:** `ProviderManager` remembers the last exception and keeps going. `AccountStatusException` (disabled, locked, expired) and `InternalAuthenticationServiceException` are thrown at once.

**Real-world context:** A database provider and an LDAP provider for the same user names: a wrong password in one does not stop the other.

**6. How does a custom credential get from the HTTP request to the provider?**

**Short answer:** An `AuthenticationConverter` builds the token, an `AuthenticationFilter` hands it to the manager.

**Detailed explanation:** Providers never see the request. The filter also decides what happens after the answer: continue the chain on success, call the failure handler on an exception.

**Real-world context:** The API key filter at position 7 of our API chain.

### Senior questions

**7. Why should a custom AuthenticationProvider usually not be a bean?**

**Short answer:** A single provider bean replaces the default `DaoAuthenticationProvider` in Spring Security's global manager.

**Detailed explanation:** `InitializeAuthenticationProviderBeanManagerConfigurer` uses exactly one `AuthenticationProvider` bean for the global manager, after which `InitializeUserDetailsBeanManagerConfigurer` no longer adds the password provider, and logs a warning. With two or more provider beans, none of them is used for the global manager.

**Real-world context:** "After adding API keys nobody can log in with a password" is a classic support ticket.

**8. How do you design the Authentication class for a new credential?**

**Short answer:** Two forms, factory methods, a safe principal, erasable credentials.

**Detailed explanation:** Extend `AbstractAuthenticationToken`; unauthenticated form with the credential, authenticated form with the identity and authorities; forbid `setAuthenticated(true)`; choose a principal that is safe to log; clear the credential in `eraseCredentials`.

**Real-world context:** Spring's own `UsernamePasswordAuthenticationToken` and `BearerTokenAuthenticationToken` follow the same pattern.

**9. Why hash API keys with SHA-256 when passwords need BCrypt?**

**Short answer:** High-entropy random keys cannot be guessed from a fast hash, and a fast, unsalted hash can be looked up.

**Detailed explanation:** Slow, salted hashes protect low-entropy secrets chosen by people. For a 128-bit random key, brute force is impossible anyway; SHA-256 makes the per-request check cheap and the hash usable as an index.

**Real-world context:** Large API providers store keys this way and show the clear key only once.

### Architect questions

**10. How would you order providers in a manager with several of them?**

**Short answer:** Most specific and most trusted first; providers that accept broadly last; separate token types where possible.

**Detailed explanation:** Order matters only between providers that support the same token type. Because a `BadCredentialsException` does not stop the search, a later, weaker provider can still accept a credential an earlier one refused. Distinct token classes remove that interaction entirely.

**Real-world context:** Our two providers support different classes, so their order does not change any result.

**11. API keys, HTTP Basic for technical accounts, or OAuth 2 client credentials?**

**Short answer:** Keys are simple and revocable; OAuth 2 client credentials add expiring tokens and a central authorization server.

**Detailed explanation:** Basic for machines mixes programs with people. API keys separate them but are long-lived bearer secrets. Client credentials issue short-lived tokens, so a leaked token expires; they need an authorization server (module 10) and client support.

**Real-world context:** Many companies start with keys for partners and move large partners to OAuth 2 later (module 28).

**12. Where would you validate API keys in a system with an API gateway?**

**Short answer:** At the edge for rate limiting and rejection, and still in the service for identity and authorization.

**Detailed explanation:** If only the gateway checks keys, every service behind it must trust that nothing else can reach it. Passing a verified identity (a signed header or a token) from gateway to service, and checking it there with a provider like ours, keeps each service secure on its own.

**Real-world context:** Zero-trust networks assume internal traffic can be hostile too.

## Part 5 · Practice

Change, break, fix and extend the project, then look back and ahead.

## 13. Hands-On Exercises

Each exercise starts from the finished project. Run `./mvnw test` before and after; undo the changes of an exercise before starting the next one.

#### Exercise 1 · The provider bean trap (Break)

**Goal.** See mistake 1 of Chapter 10 with your own eyes.

**Hints.** Open the 01.06 project (it has no manager of its own). Copy `ApiKeyAuthenticationToken`, `ApiKeyStore`, `ApiClient` and `ApiKeyAuthenticationProvider` into it and annotate the provider with `@Component`, with a constructor that creates a store with one client. Start it and call `/api/hello` as alice with Basic.

**Expected result.** 401 for alice's correct password, and the startup warning `Global AuthenticationManager configured with an AuthenticationProvider bean ...`. The global manager now contains only the API key provider, which does not support user names and passwords. Remove `@Component` and alice is back.

#### Exercise 2 · Forget the success handler (Break)

**Goal.** Understand why `AuthenticationFilter`'s defaults are made for login pages.

**Hints.** Remove `filter.setSuccessHandler(...)` in `SecurityConfig.apiKeyFilter`. Call `/api/partner/report` with the valid key, with `curl -i`.

**Expected result.** `302`, `Location: /`. The key was accepted (the log shows the success event), but the default handler redirected like after a form login. `theScriptReadsThePartnerReportWithItsKey` fails.

#### Exercise 3 · Abstain on unknown keys (Break)

**Goal.** See why "not mine" and "wrong" are different answers.

**Hints.** In the provider, replace the `orElseThrow` with `orElse(null)` and return `null` when no client is found. Send the unknown `bks_` key.

**Expected result.** Still 401, but the log reason changes from `BadCredentialsException` to `ProviderNotFoundException`. The status code hides the mistake; the events and `anUnknownKeyIsBadCredentials` show it. Now imagine a second provider that accepts any key: it would accept this one.

#### Exercise 4 · Rotate the key (Modify)

**Goal.** Issue a new key for the script and revoke the current one.

**Hints.** Choose a new key with the `bks_` prefix, compute its hash with `printf %s ... | sha256sum`, add a client `partner-reports-2027` in `ApiKeyConfig`, and set `revoked` to true for `partner-reports`.

**Expected result.** The new key gets 200 as `partner-reports-2027`; the old one gets 401 with `DisabledException` in the log. Update `ApiKeys` in the tests and the Postman environment, and the tests pass again.

#### Exercise 5 · Retire the password account (Fix)

**Goal.** Finish the migration the partner asked for: the script uses only its key.

**Hints.** Remove the `partner` user from `UserConfig`. Fix every test that used `BasicAuth.partner()` by sending the key instead, or by expecting 401. Look at `PeopleOnlyUserDetailsService`: is it still needed?

**Expected result.** `curl -u partner:partner-password .../api/partner/report` gets 401; the key still gets 200. The people-only view has no technical account left to hide, but keeping it protects against the next one.

#### Exercise 6 · A second key provider (Extend)

**Goal.** Let two providers share the same token type, and watch `null` pass the question on.

**Hints.** The bookshop takes over a small shop whose scripts send keys like `legacy_...`. Write `LegacyApiKeyAuthenticationProvider`: it supports `ApiKeyAuthenticationToken`, returns `null` for keys without the `legacy_` prefix, accepts one hard-coded hash with the role `PARTNER`. Add it as the third provider of the bean.

**Expected result.** A `legacy_` key gets 200; with TRACE logging you see the manager ask `ApiKeyAuthenticationProvider (2/3)`, which returns null, then `LegacyApiKeyAuthenticationProvider (3/3)`. An `sk_live_` key still ends in `ProviderNotFoundException`. `ProviderChainTests.nullMeansTheNextProviderDecides` shows the same thing without HTTP.

#### Exercise 7 · A key in the query string? (Extend)

**Goal.** Decide, with arguments, where a key may travel.

**Hints.** Change the converter so that it also reads `?api_key=...` when the header is missing. Call the API with the key in the URL, then look at the access log of any proxy, your shell history and the browser history.

**Expected result.** It works, and the key is now everywhere URLs are recorded. Revert the change and write one sentence in `docs/architecture.md` about why keys travel only in headers.

### Solutions

**Exercise 1:** the provider bean is picked up by `InitializeAuthenticationProviderBeanManagerConfigurer` for the global manager, and the user store is no longer used for password logins. **Exercise 3:** put the `orElseThrow` back. **Exercise 6:** the third provider is a copy of ours with another prefix and store; the important line is `return null;` for foreign keys in *both* providers. **Exercise 7:** keys in URLs end up in logs, caches and `Referer` headers; keep them in a header.

## 14. Summary

### Back to the bookshop

The partner's script now sends one header, `X-API-Key`, and is known to the API as `partner-reports`, a program with a role and not a person with a password. Last year's key is revoked and stops working at once. The operations team sees every refusal in the log, with its reason and a masked key, and never the key itself. Nothing else changed for anybody: alice, bob, the app and the browsers log in exactly as in 01.07.

### What was learned

- An `AuthenticationProvider` is where a credential is really checked; the `ProviderManager` only chooses and combines.
- `supports(...)` routes by token class; `authenticate(...)` answers with a token, an exception, or `null`.
- A new credential needs four pieces: a token, a provider, a converter and a filter.
- `ProviderManager` remembers bad credentials and goes on, stops at account status exceptions, and throws `ProviderNotFoundException` when nobody decided.
- Random keys are stored as SHA-256 hashes and logged only masked.

### Key takeaways

- Providers check, filters ask, the manager routes.
- "Not mine" is `null`; "wrong" is an exception.
- One token class per kind of credential.
- Build providers inside the manager, not as beans.

### Important classes

`AuthenticationProvider`, `ProviderManager`, `AbstractAuthenticationToken`, `AuthenticationFilter`, `AuthenticationConverter`, `DaoAuthenticationProvider`, `BadCredentialsException`, `DisabledException`, `ProviderNotFoundException`, `AuthorityUtils`, and our `ApiKeyAuthenticationProvider`, `ApiKeyAuthenticationToken`, `ApiKeyAuthenticationConverter`, `ApiKeyStore`.

### Important annotations

No new Spring annotation: providers, tokens and converters are plain classes. `@SecurityScheme` with `type = APIKEY` for Swagger UI, and from earlier tutorials `@Bean`, `@Configuration`, `@Order`, `@EventListener`.

### Important design patterns

- **Chain of responsibility:** the `ProviderManager` passes the token along its providers until one answers.
- **Strategy:** each provider is one way to authenticate, chosen by `supports`.
- **Adapter:** the converter adapts an HTTP request to the authentication model.
- **Static factory methods:** `unauthenticated(...)` and `authenticated(...)` make the two states impossible to confuse.

## 15. Further Reading

### Official Spring documentation

- AuthenticationProvider in the authentication architecture: [docs.spring.io/spring-security/reference/servlet/authentication/architecture.html#servlet-authentication-authenticationprovider](https://docs.spring.io/spring-security/reference/servlet/authentication/architecture.html#servlet-authentication-authenticationprovider)
- ProviderManager: [docs.spring.io/spring-security/reference/servlet/authentication/architecture.html#servlet-authentication-providermanager](https://docs.spring.io/spring-security/reference/servlet/authentication/architecture.html#servlet-authentication-providermanager)
- AuthenticationFilter (Javadoc): [docs.spring.io/spring-security/reference/api/java/org/springframework/security/web/authentication/AuthenticationFilter.html](https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/web/authentication/AuthenticationFilter.html)
- Authentication events: [docs.spring.io/spring-security/reference/servlet/authentication/events.html](https://docs.spring.io/spring-security/reference/servlet/authentication/events.html)

### OWASP

- REST Security Cheat Sheet, API Keys: [cheatsheetseries.owasp.org/cheatsheets/REST_Security_Cheat_Sheet.html#api-keys](https://cheatsheetseries.owasp.org/cheatsheets/REST_Security_Cheat_Sheet.html#api-keys)
- Logging Cheat Sheet (data to exclude from logs): [cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html)
- API Security Top 10, API2:2023 Broken Authentication: [owasp.org/API-Security/editions/2023/en/0xa2-broken-authentication/](https://owasp.org/API-Security/editions/2023/en/0xa2-broken-authentication/)

### RFCs

- RFC 6648, Deprecating the "X-" Prefix: [www.rfc-editor.org/rfc/rfc6648](https://www.rfc-editor.org/rfc/rfc6648)
- RFC 9110, HTTP Semantics, 401 and WWW-Authenticate: [www.rfc-editor.org/rfc/rfc9110#name-401-unauthorized](https://www.rfc-editor.org/rfc/rfc9110#name-401-unauthorized)

## 16. Next Tutorial

### 01.09 SecurityContext and Current User

In this tutorial the `AuthenticationFilter` put the provider's answer "into the `SecurityContext` for this request", and `/api/public/whoami` read it back with a static call to `SecurityContextHolder`. We used both without asking what they are.

Tutorial 01.09 opens that box: what the `SecurityContext` and the `SecurityContextHolder` are, why the API's login is forgotten after each request while the browser's survives in the session, how the `SecurityContextRepository` decides that, and the clean ways for a controller to get the current caller: `Authentication` and `Principal` parameters and `@AuthenticationPrincipal`.

```mermaid
flowchart TB
    A["01.01 Default Security"] --> B["01.02 Authentication vs Authorization"] --> C["01.03 InMemoryUserDetailsManager"] --> D["01.04 PasswordEncoder"] --> E["01.05 HTTP Basic"] --> F["01.06 SecurityFilterChain"] --> G["01.07 AuthenticationManager"] --> H["01.08 AuthenticationProvider"] --> I["01.09 SecurityContext and Current User"]
    style H fill:#5fa035,color:#fff
    style I fill:#eef3ef,stroke:#5fa035,stroke-width:3px
```

*Figure 16.1 - The road ahead in module 01.*

> **A problem this project cannot handle yet**
>
> The partner report should say *which* client asked for it: "Report for partner-reports". Today `PartnerController` has no clean way to know who the caller is, and copying `SecurityContextHolder.getContext().getAuthentication()` into every method is exactly the kind of code 01.09 replaces.

## Appendix A: Annotation Reference

#### @SecurityScheme (type = APIKEY)

- **Purpose:** OpenAPI: declares that the API accepts a key in a header named `X-API-Key`.
- **Lifecycle:** Read by springdoc when `/v3/api-docs` is generated.
- **Example:** `@SecurityScheme(name = "apiKey", type = SecuritySchemeType.APIKEY, in = SecuritySchemeIn.HEADER, paramName = "X-API-Key")`
- **Common mistake:** Thinking it makes the API accept keys. It only documents them; the filter and the provider do the work.
- **Related:** `@SecurityRequirement`, `@OpenAPIDefinition`.

#### @Configuration, @Bean

- **Purpose:** `ApiKeyConfig` publishes the `ApiKeyStore`; `AuthenticationConfig` the manager.
- **Lifecycle:** At startup; the parameters of a `@Bean` method are other beans (the manager receives the key store).
- **Example:** `@Bean ApiKeyStore apiKeyStore()`.
- **Common mistake:** Putting `@Bean` on a method that returns an `AuthenticationProvider` or a `Filter` (Chapter 10, mistake 1; Step 6).
- **Related:** `@Component`, `@Order`.

#### @Order

- **Purpose:** Orders the two `SecurityFilterChain` beans (01.06).
- **Lifecycle:** Read when `FilterChainProxy` is built.
- **Example:** `@Order(1)` on the API chain.
- **Common mistake:** Thinking it orders providers or filters inside a chain. Providers follow the list you pass to `ProviderManager`; filters follow `addFilterBefore`/`addFilterAfter`.
- **Related:** `Ordered`.

#### @Component, @EventListener

- **Purpose:** `SecurityEventLogger` receives the authentication events, now also for API keys.
- **Lifecycle:** Called synchronously when the manager publishes.
- **Example:** `@EventListener void onAuthenticationFailure(AbstractAuthenticationFailureEvent event)`.
- **Common mistake:** Logging `event.getAuthentication().getCredentials()`: that is the key.
- **Related:** `AuthenticationEventPublisher`.

#### @SpringBootTest, @AutoConfigureMockMvc, @RecordApplicationEvents, @ExtendWith(OutputCaptureExtension.class), @Test

- **Purpose:** Integration tests through the real filters; recording events; capturing the log. Plain `@Test` classes for the provider.
- **Lifecycle:** Per test class (context cached) and per test method.
- **Example:** `ApiKeyEndpointTests`, `SecurityEventsTests.theKeyItselfNeverReachesTheLog`, `ApiKeyAuthenticationProviderTests`.
- **Common mistake:** Starting a Spring context to test a provider's three answers; a plain unit test is faster and clearer.
- **Related:** `spring-security-test` from 01.13.

## Appendix B: Class Reference

#### AuthenticationProvider

- **Purpose:** Checks one kind of `Authentication`.
- **Methods:** `authenticate(Authentication)`, `supports(Class)`.
- **Relationships:** Held and called by `ProviderManager`.
- **Usage:** `class ApiKeyAuthenticationProvider implements AuthenticationProvider`

#### ProviderManager

- **Purpose:** The standard `AuthenticationManager`: asks its providers in order, then its parent.
- **Methods:** `authenticate`, `getProviders`, `setAuthenticationEventPublisher`, `setEraseCredentialsAfterAuthentication`.
- **Relationships:** Holds providers; called by filters and `LoginController`.
- **Usage:** `new ProviderManager(List.of(daoProvider, apiKeyProvider))`

#### AbstractAuthenticationToken

- **Purpose:** Base class for `Authentication` implementations.
- **Methods:** `getAuthorities`, `getName`, `isAuthenticated`, `setAuthenticated`, `getDetails`, `setDetails`, `eraseCredentials`.
- **Relationships:** Extended by `UsernamePasswordAuthenticationToken` and our `ApiKeyAuthenticationToken`.
- **Usage:** `class ApiKeyAuthenticationToken extends AbstractAuthenticationToken`

#### AuthenticationFilter

- **Purpose:** Generic login filter: converter, manager, success and failure handlers.
- **Methods:** Constructors with a manager or a resolver and a converter; `setSuccessHandler`, `setFailureHandler`, `setRequestMatcher`, `setSecurityContextRepository`.
- **Relationships:** Placed in the API chain with `addFilterBefore`; calls the manager bean.
- **Usage:** `new AuthenticationFilter(authenticationManager, new ApiKeyAuthenticationConverter())`

#### AuthenticationConverter

- **Purpose:** Turns a request into an unauthenticated `Authentication`, or `null`.
- **Methods:** `convert(HttpServletRequest)`.
- **Relationships:** Used by `AuthenticationFilter`; Spring's `BasicAuthenticationConverter` is the HTTP Basic equivalent.
- **Usage:** `ApiKeyAuthenticationConverter`

#### ProviderNotFoundException, BadCredentialsException, DisabledException

- **Purpose:** The three failures of an API key: nobody decided, wrong, revoked.
- **Methods:** Constructors with a message.
- **Relationships:** Subclasses of `AuthenticationException`; `DisabledException` is an `AccountStatusException`. Mapped to failure events by `DefaultAuthenticationEventPublisher`.
- **Usage:** `throw new BadCredentialsException("Unknown API key")`

#### AuthorityUtils

- **Purpose:** Helpers for `GrantedAuthority` lists.
- **Methods:** `createAuthorityList`, `authorityListToSet`.
- **Relationships:** Builds the authorities of the authenticated token.
- **Usage:** `AuthorityUtils.createAuthorityList("ROLE_PARTNER")`

#### ApiKeyAuthenticationProvider, ApiKeyAuthenticationToken, ApiKeyAuthenticationConverter (project)

- **Purpose:** The API key login: check, token, request reader.
- **Methods:** `supports`, `authenticate`; `unauthenticated`, `authenticated`, `eraseCredentials`, `mask`; `convert`.
- **Relationships:** Provider in the manager bean; token between converter, manager and provider; converter in the `AuthenticationFilter`.
- **Usage:** `X-API-Key: bks_reports_5f1c9a7e2d4b8036`

#### ApiKeyStore, ApiClient (project)

- **Purpose:** The API clients and the SHA-256 hashes of their keys.
- **Methods:** `findByKey`, `clients`, `sha256`; record components `clientId`, `keyHash`, `roles`, `revoked`.
- **Relationships:** Bean from `ApiKeyConfig`; read by the provider.
- **Usage:** `apiKeyStore.findByKey(key)`

#### AuthenticationManagerInspector (project)

- **Purpose:** Shows which manager each login filter calls and which providers it holds.
- **Methods:** `bean`, `chains`, `managerOf`, `describe`.
- **Relationships:** Reads the filter chains and the manager bean; used by `AuthenticationManagerController`.
- **Usage:** `GET /api/admin/authentication-manager`
