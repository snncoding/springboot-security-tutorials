# Interview Questions - Tutorial 01.09 Complete App

1. **What is the SecurityContext, and where is it stored during a request?** An object that holds the `Authentication` of the current caller. The `SecurityContextHolder` keeps it in a `ThreadLocal` for the thread that handles the request; the `SecurityContextHolderFilter` loads it at the start and clears it at the end.
2. **Why is the API's login forgotten after each request, while the browser's survives?** The API chain is `STATELESS`: its `SecurityContextRepository` saves nothing. The web chain saves the context in the HTTP session and loads it again when the session cookie comes back.
3. **Three ways for a controller to get the current user?** An `Authentication` parameter, a `Principal` parameter, and `@AuthenticationPrincipal` (here as `@CurrentUser`) for the principal itself.
4. **Why is `@AuthenticationPrincipal UserDetails user` null for an API key client?** The principal is a `String` (the client id); it does not fit the parameter type, so Spring resolves null.
5. **Role versus authority?** Both are `GrantedAuthority` strings. A role is an authority that starts with `ROLE_`; `hasRole("ADMIN")` checks `ROLE_ADMIN`, `hasAuthority("REPORT_EXPORT")` checks the exact string.
6. **What does `User.withUsername(...).roles("A").authorities("B")` produce?** Only `B`: both methods replace the authority list.
7. **AuthenticationEntryPoint versus AccessDeniedHandler?** The entry point answers "you are not authenticated" (401, or a redirect to a login page). The handler answers "you are authenticated but not allowed" (403).
8. **Who calls the entry point?** The `ExceptionTranslationFilter` for anonymous callers, `BasicAuthenticationFilter` for a bad Basic header, and here the API key filter's `AuthenticationEntryPointFailureHandler`.
9. **Why should a 401 body never say "account locked"?** It tells an attacker that the account exists and that the password was right.
10. **Why can't an `@ExceptionHandler` in a `@RestControllerAdvice` shape the 401 and 403 of the filters?** The filters run before the `DispatcherServlet`; the exceptions never reach Spring MVC.
11. **`@WithMockUser` versus `httpBasic()`?** `@WithMockUser` sets the SecurityContext directly: tests authorization only. `httpBasic()` sends a real header: the filter, the manager, the provider and the password encoder run.
12. **Why do POST tests need `csrf()`?** The `CsrfFilter` refuses a POST without a valid token with 403, before the controller runs. `csrf()` adds a valid token to the test request.
