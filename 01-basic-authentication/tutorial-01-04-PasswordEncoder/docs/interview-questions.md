# Interview Questions - Tutorial 01.04 PasswordEncoder

1. **Why are passwords hashed and not encrypted?**
   Encryption can be reversed with the key; whoever gets the key gets every password. A hash is one-way: the application can check a password but cannot recover it.

2. **Why not SHA-256?**
   SHA-256 is fast by design. An attacker with the hash table can try billions of guesses per second on a GPU. Password hashes must be slow and salted: BCrypt, SCrypt, PBKDF2, Argon2.

3. **What is a salt, and where does BCrypt store it?**
   A random value mixed into each hash, so equal passwords get different hashes and precomputed tables are useless. BCrypt stores it inside the hash string (22 characters after the cost).

4. **What does `$2a$10$` mean?**
   `2a` is the BCrypt version, `10` the cost factor: 2^10 rounds. Each +1 doubles the work. Spring's default is 10.

5. **What does `DelegatingPasswordEncoder` do?**
   Reads the `{id}` prefix of a stored password and delegates `matches` to that encoder; encodes new passwords with the default (`bcrypt`). It lets one application hold several formats and migrate between them.

6. **How does Spring Security upgrade old hashes?**
   After a successful login `DaoAuthenticationProvider` asks `upgradeEncoding`. If true and a `UserDetailsPasswordService` bean exists, it encodes the presented password with the current default and calls `updatePassword`.

7. **Why does a login for an unknown user take as long as for a known one?**
   `DaoAuthenticationProvider` runs a BCrypt compare against a dummy hash when the user is not found, so response time does not reveal which user names exist.

8. **Where should the BCrypt hash be created?**
   Where the password is chosen: at registration or password change (module 02), or offline with a tool. Never by putting the plain text in code and hashing at startup (`withDefaultPasswordEncoder`).
