# Interview Questions - Tutorial 01.03 InMemoryUserDetailsManager

1. **What is a `UserDetailsService`?**
   The single-method interface Spring Security uses to load a user by name: `loadUserByUsername(String)`. It returns a `UserDetails` or throws `UsernameNotFoundException`. It does not check passwords; `DaoAuthenticationProvider` does.

2. **What is the difference between `UserDetailsService` and `UserDetailsManager`?**
   `UserDetailsManager` extends `UserDetailsService` with write operations: `createUser`, `updateUser`, `deleteUser`, `changePassword`, `userExists`. `InMemoryUserDetailsManager` and `JdbcUserDetailsManager` implement it.

3. **Why does `spring.security.user.*` stop working when you define an `InMemoryUserDetailsManager` bean?**
   `UserDetailsServiceAutoConfiguration` is conditional on a missing `UserDetailsService` (and `AuthenticationManager`, `AuthenticationProvider`) bean. Our bean makes it back off, so the properties are never read.

4. **What does `roles("ADMIN")` store, and what does `authorities("ADMIN")` store?**
   `roles` stores `ROLE_ADMIN`; `authorities` stores `ADMIN` exactly. `roles("ROLE_ADMIN")` is rejected. Whichever of the two is called last wins.

5. **What are the four account flags of `UserDetails`?**
   `isEnabled`, `isAccountNonLocked`, `isAccountNonExpired`, `isCredentialsNonExpired`. If one is false, the login fails with `DisabledException`, `LockedException`, `AccountExpiredException` or `CredentialsExpiredException`: all 401.

6. **Are the account flags checked before or after the password?**
   Disabled, locked and expired account are checked before the password (pre-authentication checks); expired credentials after it (post-authentication checks). A disabled user therefore gets `DisabledException` even with a wrong password.

7. **Why does an unknown user name produce `BadCredentialsException`?**
   `DaoAuthenticationProvider` hides `UsernameNotFoundException` (`hideUserNotFoundExceptions = true`) so that clients cannot find out which user names exist.

8. **Is `InMemoryUserDetailsManager` case-sensitive?**
   For user names, no: it stores and looks them up in lower case. Passwords are always compared exactly.

9. **When is `InMemoryUserDetailsManager` a good choice in production?**
   Rarely: a fixed set of technical accounts (an actuator or monitoring user) in a small service. Users disappear on restart, every instance has its own copy, and changing a user needs a redeploy. Real user bases go to a database or an identity provider.

10. **What happens if a `UsernameNotFoundException` escapes a controller?**
    It is an `AuthenticationException`, so `ExceptionTranslationFilter` treats it as a failed authentication and answers 401, even for a logged-in caller. Check with `userExists` or catch it and return 404.
