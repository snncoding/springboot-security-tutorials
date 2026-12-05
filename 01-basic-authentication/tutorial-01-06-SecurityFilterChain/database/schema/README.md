# Database Schema - Tutorial 01.06

This step has no database. Both security filter chains use the same user store: the users
`alice`, `bob`, `carol` (disabled), `erin` and `partner` are defined in code
(`config/UserConfig.java`) as BCrypt hashes and held in memory by an `InMemoryUserDetailsManager`.

Users are first stored in a database in tutorial 02.07 (JPA Users). Splitting the application into
several filter chains does not change that: every chain asks the same `UserDetailsService` through
the same `AuthenticationManager` (tutorial 01.07).
