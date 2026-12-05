# Database Schema - Tutorial 01.05

This step has no database. HTTP Basic only transports the credentials; it does not store anything.
The users `alice`, `bob`, `carol` (disabled) and `erin` are defined in code
(`config/UserConfig.java`) as BCrypt hashes and held in memory by an `InMemoryUserDetailsManager`.

Users are first stored in a database in tutorial 02.07 (JPA Users). From then on this folder
holds the Flyway migrations and an ER diagram. `BasicAuthenticationFilter` does not change when
that happens; only the `UserDetailsService` behind the `AuthenticationManager` does.
User names must not contain a colon: HTTP Basic splits the credentials at the first colon.
