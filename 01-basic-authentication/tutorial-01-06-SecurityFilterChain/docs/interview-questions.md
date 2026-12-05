# Interview Questions - Tutorial 01.06 SecurityFilterChain

1. **What is a `SecurityFilterChain`?** A request matcher plus an ordered list of security filters. `HttpSecurity` builds one per `@Bean` method.
2. **What is `FilterChainProxy`?** The single servlet filter (`springSecurityFilterChain`) that holds all security filter chains and passes each request to the first chain that matches it.
3. **How does Spring Security choose a chain?** It asks the chains in `@Order` order and uses the first one whose `securityMatcher` matches. Only one chain runs per request.
4. **What happens without `securityMatcher`?** The chain matches any request. It must be the last chain; if another chain comes after it, startup fails with `UnreachableFilterChainException`.
5. **What is the difference between `securityMatcher` and `requestMatchers` in `authorizeHttpRequests`?** `securityMatcher` decides whether the chain handles the request at all; `requestMatchers` decides which rule applies inside the chain.
6. **Why two chains instead of one?** Different clients need different, incompatible settings: a stateless API with HTTP Basic and 401 answers, and web pages with a login form, a session and redirects.
7. **Does a form login session work on the API?** No. The API chain is `STATELESS` and never reads the session; the request is anonymous and gets the Basic challenge.
8. **Do both chains share the users?** Yes. Both use the same `UserDetailsService` and `PasswordEncoder` beans unless a chain is given its own `AuthenticationManager` (tutorial 01.07).
9. **Why does the web chain still need `/error` as `permitAll()` when only the API chain sends 401 and 403?** The error dispatch goes to `/error`, which is outside `/api/**` and therefore handled by the web chain.
10. **How can you see the chains of a running application?** Log at `DEBUG`: Spring Security prints every chain at startup ("Will secure ... with filters: ..."). This project also lists them at `/api/admin/filter-chains`.
11. **What is the difference between a `SecurityFilterChain` and `WebSecurityCustomizer.ignoring()`?** An ignored request bypasses Spring Security completely: no headers, no CSRF, no context. A chain with `permitAll()` still runs all filters. Prefer `permitAll()`.
