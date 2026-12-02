# Database Schema - Tutorial 01.02

This step has no database. The only user, `alice`, is defined with `spring.security.user.*` in
`application.properties` and held in memory by Spring Boot (`InMemoryUserDetailsManager`).

Users are first stored in a database in tutorial 02.07 (JPA Users). From then on this folder
holds the Flyway migrations and an ER diagram.
