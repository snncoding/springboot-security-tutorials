# Database Schema - Tutorial 01.04

This step has no database. The users `alice`, `bob`, `carol` and `dave` are defined in code
(`config/UserConfig.java`) and held in memory by an `InMemoryUserDetailsManager`.
alice, bob and carol are stored as BCrypt hashes (`{bcrypt}$2a$10$...`); dave starts with a
legacy `{noop}` value that is upgraded to BCrypt at his first successful login. That upgrade
lives only in memory and is lost on restart.

Users are first stored in a database in tutorial 02.07 (JPA Users). From then on this folder
holds the Flyway migrations and an ER diagram. The `password` column keeps the encoder prefix
together with the hash and is wide enough (`VARCHAR(500)`) for future algorithms.
