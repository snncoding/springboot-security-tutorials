# Architecture - Tutorial 01.01 Default Security

This step has no security code. Everything below is created by Spring Boot auto-configuration
because `spring-boot-starter-security` is on the classpath.

## Components

```mermaid
flowchart LR
    Client[Client<br/>browser, curl, Postman] -->|HTTP| Tomcat[Embedded Tomcat]
    Tomcat --> DFP[DelegatingFilterProxy<br/>springSecurityFilterChain]
    DFP --> FCP[FilterChainProxy]
    FCP --> SFC[Default SecurityFilterChain<br/>16 filters]
    SFC -->|authenticated| DS[DispatcherServlet]
    DS --> HC[HelloController]
    DS --> SD[springdoc<br/>Swagger UI, /v3/api-docs]

    SFC -. loads user .-> UDS[InMemoryUserDetailsManager<br/>user / generated password]
```

## What Spring Boot creates for you

| Bean / object | Created by | Purpose |
|---|---|---|
| `SecurityFilterChain` | `SecurityAutoConfiguration` (default web security) | Requires an authenticated user for every request, enables form login and HTTP Basic |
| `InMemoryUserDetailsManager` | `UserDetailsServiceAutoConfiguration` | Holds one user named `user` with a random UUID password (stored as `{noop}...`) |
| `SecurityProperties` | `@ConfigurationProperties("spring.security")` | Holds the user name, password and roles of that default user |
| `DelegatingFilterProxy` | `SecurityFilterAutoConfiguration` | Bridges the servlet container to the Spring bean `springSecurityFilterChain` |
| `AuthenticationManager` | Spring Security global configuration | Checks credentials against the `UserDetailsService` |

## Default filter order

Logged at startup with `logging.level.org.springframework.security.web.DefaultSecurityFilterChain=DEBUG`:

```
DisableEncodeUrlFilter
WebAsyncManagerIntegrationFilter
SecurityContextHolderFilter
HeaderWriterFilter
CsrfFilter
LogoutFilter
UsernamePasswordAuthenticationFilter
DefaultResourcesFilter
DefaultLoginPageGeneratingFilter
DefaultLogoutPageGeneratingFilter
BasicAuthenticationFilter
RequestCacheAwareFilter
SecurityContextHolderAwareRequestFilter
AnonymousAuthenticationFilter
ExceptionTranslationFilter
AuthorizationFilter
```

You do not need to memorise this list now. Tutorial 01.06 builds this chain yourself,
and module 20 (Spring Security Internals) goes through each filter.

## Package structure

```
com.snncoding.security.defaultsecurity
├── DefaultSecurityApplication      @SpringBootApplication, no security code
├── config
│   └── OpenApiConfig               Swagger documentation only (declares HTTP Basic for the Authorize button)
└── web
    ├── HelloController             /api/hello, /api/public/status, /api/echo
    └── dto                         GreetingResponse, StatusResponse, EchoRequest
```
