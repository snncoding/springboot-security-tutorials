# Database Schema - Tutorial 01.08

This step has no database. Users live in the `InMemoryUserDetailsManager` (`config/UserConfig.java`),
and API clients in the `ApiKeyStore` (`config/ApiKeyConfig.java`): `partner-reports` (active) and
`partner-reports-2025` (revoked), each stored as the SHA-256 hash of its key.

Users are first stored in a database in tutorial 02.07 (JPA Users); API keys in module 28 (API Keys and
Service-to-Service Security). Moving either store does not change the providers' contract: only the store they read.
