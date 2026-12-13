# Database Schema - Tutorial 01.09

This step has no database. Users live in the `InMemoryUserDetailsManager` (`config/UserConfig.java`):
alice, bob, carol, erin, partner, frank and, new in 01.09, dave. API clients live in the `ApiKeyStore`
(`config/ApiKeyConfig.java`), each stored as the SHA-256 hash of its key.

Users move to a database in module 02 (02.07 JPA Users, 02.08 Database Authentication); roles and permissions
stored in tables follow in modules 05 and 06. None of this changes how the current user is read: the
SecurityContext holds whatever the provider returned.
