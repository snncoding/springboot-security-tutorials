# Interview Questions - Tutorial 04.01 Refresh Tokens

1. **Why two tokens instead of one long-lived access token?** The access token is checked without asking anybody, so it cannot be taken back: keep it short (15 minutes). The refresh token is checked against the database on every use, so it can be revoked: it may live long (7 days). Together: a stateless API and a revocable login.
2. **Why is the refresh token not a JWT?** Nothing needs to read it except our own server, which looks it up anyway. A random string has no claims to leak, no algorithm to attack, and only means something while its row exists.
3. **Why store a hash of the refresh token, and why SHA-256 and not BCrypt?** A copy of the table (backup, support query, SQL injection) must not let anybody refresh. The token has 256 bits of randomness, so nobody can guess it and a slow hash buys nothing; a fast unsalted hash can be looked up with an index.
4. **What is refresh token rotation?** Every refresh returns a new refresh token and uses up the old one. A token works exactly once.
5. **What is reuse detection, and why revoke the whole family?** A used token that comes back means a copy exists. The server cannot tell whether the thief or the user is sending it, so it ends the session for both: the thief loses access, the user logs in again (OAuth 2.0 Security BCP, RFC 9700).
6. **Why an absolute session lifetime?** Without it, rotation lets a stolen and regularly refreshed token live forever. 30 days after the login the password is needed again.
7. **How does logout work with a stateless access token?** The refresh session is revoked in the database, and the still-valid access tokens of that session go on a denylist by `jti` until their `exp`.
8. **Why does the denylist stay small?** An entry is only needed until the token's own expiry, at most 15 minutes. A cleanup job deletes older rows.
9. **Why is the denylist check after the signature check?** A forged or expired token is refused without a database query; only genuine tokens cost a lookup.
10. **Why does the refresh endpoint load the user again?** A disabled or locked account must not get new tokens, and new or removed roles must reach the next access token.
11. **What happens if two tabs refresh with the same token at the same moment?** One wins (the atomic `update ... where used_at is null`), the other one looks like reuse and ends the session. Clients must serialise refreshes; some servers allow a few seconds of grace.
12. **Why does a failed refresh always answer `400 invalid_grant`?** RFC 6749 section 5.2. Whatever the reason, the client can only log in again; the real reason (expired, reused, revoked) goes to the log.
13. **Why is `@Transactional(noRollbackFor = ...)` needed?** The reuse path revokes the session and then throws. The default rollback would undo the revocation and leave the thief's session alive.
14. **Where should a browser keep a refresh token?** Not in `localStorage`. In memory, or better in an `HttpOnly`, `Secure`, `SameSite` cookie scoped to the refresh path, or behind a backend for the frontend. A cookie brings CSRF back (modules 15, 17).
15. **Redis or the database for the denylist?** Any store with a fast key lookup and expiry. Redis with a TTL equal to the token's remaining life is common; the database is enough for one instance and moderate traffic.
16. **What does the `sid` claim give you?** The access token knows its login session: the session list can mark "this device", logout can name the session, and logs connect access tokens to logins.
