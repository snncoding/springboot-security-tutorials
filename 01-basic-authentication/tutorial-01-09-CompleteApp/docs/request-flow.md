# Request Flow - Tutorial 01.09 Complete App

## Where the SecurityContext lives during a request

```mermaid
flowchart TB
    R["Request"] --> SCHF["SecurityContextHolderFilter<br/>loads the context from the SecurityContextRepository"]
    SCHF --> LF["login filters<br/>API key, Basic, form login"]
    LF -- "success" --> SET["SecurityContextHolder.setContext(...)<br/>web chain also saves it in the session"]
    SET --> AF["AuthorizationFilter"]
    AF --> MVC["controller and services<br/>read the same context"]
    MVC --> CLR["finally: SecurityContextHolderFilter clears the ThreadLocal"]
```

- API chain (`STATELESS`): nothing is loaded and nothing is saved. Every request logs in again.
- Web chain: after a form login the context is saved in the HTTP session under
  `SPRING_SECURITY_CONTEXT`; the next request with the `JSESSIONID` cookie loads it again.

## How a 401 and a 403 are produced on the API chain

```mermaid
flowchart TB
    R["GET /api/admin/report"] --> CS["CsrfFilter<br/>POST without token: AccessDeniedHandler"]
    CS --> KF["API key filter<br/>bad key: failure handler -> entry point"]
    KF --> BF["BasicAuthenticationFilter<br/>bad header: entry point"]
    BF --> AN["AnonymousAuthenticationFilter"]
    AN --> ETF["ExceptionTranslationFilter"]
    ETF --> AZ["AuthorizationFilter"]
    AZ -- "denied" --> ETF
    ETF -- "anonymous caller" --> EP["AuthenticationEntryPoint<br/>401 problem+json"]
    ETF -- "logged-in caller" --> AD["AccessDeniedHandler<br/>403 problem+json"]
```

## Examples

```bash
# Anonymous: 401 from the entry point
curl -i http://localhost:8080/api/me

# alice: 200, principal is a User (UserDetails)
curl -u alice:alice-password http://localhost:8080/api/me

# the script's key: 200, principal is a String
curl -H "X-API-Key: bks_reports_5f1c9a7e2d4b8036" http://localhost:8080/api/me

# alice on the admin report: 403 from the access denied handler
curl -i -u alice:alice-password http://localhost:8080/api/admin/report

# dave (SUPPORT) on the support area: 200
curl -u dave:dave-password http://localhost:8080/api/support/tickets

# bob holds REPORT_EXPORT: 200
curl -u bob:bob-password http://localhost:8080/api/reports/export
```
