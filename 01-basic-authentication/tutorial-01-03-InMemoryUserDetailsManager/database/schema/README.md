# Database Schema - Tutorial 01.03

This step has no database. The users `alice`, `bob` and `carol` are defined in code
(`config/UserConfig.java`) and held in memory by an `InMemoryUserDetailsManager`.
They are created again on every start, and every change made at runtime is lost on restart.

Users are first stored in a database in tutorial 02.07 (JPA Users). From then on this folder
holds the Flyway migrations and an ER diagram.
