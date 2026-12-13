# Architecture - Tutorial 01.09 Complete App

Tutorial 01.09 is the last step of module 01. It merges the planned steps SecurityContext and Current User,
Roles, AuthenticationEntryPoint, AccessDeniedHandler, Testing Secured Endpoints and Complete App into one
application.

## What changed compared to 01.08

| | 01.08 | 01.09 |
|---|---|---|
| Current user | only `GET /api/public/whoami` with a static `SecurityContextHolder` call | `GET /api/me` (`Authentication` parameter), `GET /api/me/account` (`@CurrentUser`), `CurrentCaller` for services |
| Roles and authorities | `hasRole` only | `hasRole`, `hasAnyRole("SUPPORT", "ADMIN")`, `hasAuthority("REPORT_EXPORT")`; new user `dave` (SUPPORT); bob also holds `REPORT_EXPORT` |
| 401 on the API | three shapes: Boot's `/error` JSON, an empty body (API keys), problem+json (login endpoint) | one shape: `ProblemDetailsAuthenticationEntryPoint`, problem+json plus the Basic challenge |
| 403 on the API | Boot's `/error` JSON | `ProblemDetailsAccessDeniedHandler`, problem+json; also for a missing CSRF token |
| Web chain | redirect to `/login`, Boot's error page for 403 | redirect to `/login` (unchanged), access-denied page for 403, `/admin` page, `POST /account/newsletter` |
| Tests | hand-built Basic headers | `spring-security-test`: `@WithMockUser`, `@WithUserDetails`, `httpBasic()`, `csrf()`, `formLogin()`, the module matrix as a parameterized test |
| New classes | | `CurrentUser`, `CurrentCaller`, `Roles`, `ReportService`, `MeController`, `SupportController`, `ReportExportController`, `ProblemResponses`, `ProblemDetailsAuthenticationEntryPoint`, `ProblemDetailsAccessDeniedHandler` |

## The complete application

```mermaid
flowchart TB
    subgraph API["API chain /api/** (stateless)"]
        AK["API key filter"] --> BA["HTTP Basic filter"] --> AZ["AuthorizationFilter<br/>hasRole, hasAnyRole, hasAuthority"]
        EP["ProblemDetailsAuthenticationEntryPoint<br/>401 problem+json"]
        AD["ProblemDetailsAccessDeniedHandler<br/>403 problem+json"]
    end
    subgraph WEB["Web chain (session)"]
        FL["form login"] --> WZ["AuthorizationFilter"]
        LP["redirect to /login"]
        DP["/access-denied page"]
    end
    AZ --> C["controllers<br/>Authentication, Principal, @CurrentUser"]
    C --> S["ReportService"] --> CC["CurrentCaller<br/>SecurityContextHolder"]
    WZ --> WC["WebController"]
```

## Who answers which error

| Situation | API chain | Web chain |
|---|---|---|
| Nobody logged in, protected resource | entry point: 401 problem+json, `detail` "Authentication is required..." | entry point of form login: 302 to `/login` |
| Wrong password, locked or disabled account, wrong or revoked key | entry point: 401 problem+json, `detail` "The credentials were refused." | login form: 302 to `/login?error` |
| Logged in, missing role or authority | access denied handler: 403 problem+json | forward to `/access-denied`, 403 |
| POST without CSRF token | access denied handler: 403 problem+json, CSRF detail | forward to `/access-denied`, 403 |

## Components

| Class | Role |
|---|---|
| `MeController` | New. `GET /api/me` and `GET /api/me/account`: the caller as the SecurityContext holds it. |
| `CurrentUser` | New. Meta-annotation for `@AuthenticationPrincipal`. |
| `CurrentCaller` | New. Reads the `SecurityContextHolder` for code that is not a controller. |
| `ReportService` | New. Writes the partner report and the order export for the current caller. |
| `Roles` | New. Role and authority names as constants. |
| `SupportController`, `ReportExportController` | New. `hasAnyRole` and `hasAuthority` endpoints. |
| `ProblemResponses` | New. Writes an RFC 9457 body into the servlet response. |
| `ProblemDetailsAuthenticationEntryPoint`, `ProblemDetailsAccessDeniedHandler` | New. The API chain's 401 and 403. |
| `SecurityConfig` | New rules, entry point, access denied handler, failure handler of the key filter, access-denied page of the web chain. |
| `UserConfig` | New user `dave`; bob's authorities include `REPORT_EXPORT`. |
| `WebController` | `/account` uses `@CurrentUser`; new `/admin`, `/access-denied`, `POST /account/newsletter`. |
| `PartnerController` | The report now names the caller, through `ReportService`. |
| other classes | Unchanged from 01.08. |
