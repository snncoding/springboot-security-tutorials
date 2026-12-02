# Interview Questions - Tutorial 01.02 Authentication vs Authorization

1. **What is the difference between authentication and authorization?**
   Authentication establishes who the caller is; authorization decides what that caller may do. Authentication always comes first, because you cannot decide permissions for an unknown identity.

2. **Which HTTP status belongs to which failure?**
   `401 Unauthorized` means authentication is missing or failed (despite its name). `403 Forbidden` means the caller is authenticated but not allowed.

3. **Why does an anonymous caller get 401 on an admin endpoint, not 403?**
   `AuthorizationFilter` throws `AccessDeniedException` in both cases. `ExceptionTranslationFilter` checks whether the caller is anonymous; if so it starts authentication through the `AuthenticationEntryPoint` (401). Only an authenticated caller goes to the `AccessDeniedHandler` (403).

4. **Why does a wrong password fail on a `permitAll()` endpoint?**
   Authentication filters run before `AuthorizationFilter`. `BasicAuthenticationFilter` rejects bad credentials immediately with 401; `permitAll()` is never evaluated.

5. **What is the difference between a role and an authority?**
   An authority is any string granted to a user. A role is an authority with the prefix `ROLE_`. `hasRole("ADMIN")` checks for the authority `ROLE_ADMIN`; `spring.security.user.roles=USER` creates `ROLE_USER`.

6. **What is `FACTOR_PASSWORD`?**
   Since Spring Security 7, a successful authentication adds a factor authority that records how the user proved their identity. Multi-factor rules can require several factors (module 13).

7. **What is `AnonymousAuthenticationToken` good for?**
   It gives every request a non-null `Authentication`, so authorization rules and code never have to handle `null`. It is not "authenticated" in the sense of `authenticated()` rules.

8. **Why permit `/error`?**
   Error responses are forwarded to `/error`. If it is protected, a 403 or 400 can turn into 401 and hide the real cause.

9. **How do you observe authorization decisions?**
   Register an `AuthorizationEventPublisher` (for example `SpringAuthorizationEventPublisher`) and listen for `AuthorizationDeniedEvent`. Authentication events are published by Spring Boot by default.

10. **Should a 403 or a 404 be returned for resources a user may not see?**
    403 tells the caller the resource exists. For sensitive resources (for example another tenant's order) many systems return 404 to avoid information disclosure. That is a design decision per resource.
