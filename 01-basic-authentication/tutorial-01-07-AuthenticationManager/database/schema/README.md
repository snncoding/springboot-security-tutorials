# Database Schema - Tutorial 01.07

This step has no database. The `AuthenticationManager` asks a `DaoAuthenticationProvider`, which
loads users from the `InMemoryUserDetailsManager` defined in code (`config/UserConfig.java`):
`alice`, `bob`, `carol` (disabled), `erin`, `partner` and `frank` (locked), all stored as BCrypt hashes.

Users are first stored in a database in tutorial 02.07 (JPA Users). Moving them there does not change
the `AuthenticationManager`: only the `UserDetailsService` given to the `DaoAuthenticationProvider` changes.
