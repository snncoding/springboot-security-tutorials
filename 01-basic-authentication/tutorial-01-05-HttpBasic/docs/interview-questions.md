# Interview Questions - Tutorial 01.05 HTTP Basic

1. **What does an HTTP Basic header contain?** `Basic ` followed by Base64 of `username:password`. Base64 is an encoding, not encryption.
2. **What is the `WWW-Authenticate` header for?** It is the challenge of a 401: it names the scheme (`Basic`), the realm and the character set the server expects.
3. **What is a realm?** The name of a protected area. Browsers show it in the login dialog and cache credentials per realm.
4. **Why does a 403 carry no `WWW-Authenticate` header?** The caller is already authenticated; sending other credentials would not help, so there is nothing to challenge.
5. **Why does Spring Security leave out the challenge for `X-Requested-With: XMLHttpRequest`?** So that the browser does not show its native dialog in the middle of a JavaScript application.
6. **Can a username contain a colon? A password?** The username cannot: the server splits at the first colon. The password can.
7. **Why must HTTP Basic always run over HTTPS?** The password travels in every request and can be read by anybody who sees the traffic.
8. **Does HTTP Basic create a session?** Spring Security stores the login only for the current request. With `STATELESS` no session is created at all, not even for rejected requests.
9. **Why is HTTP Basic expensive with BCrypt?** Every request is a full login and pays the hash cost.
10. **How do you log out of HTTP Basic?** You cannot, from the server. The browser keeps sending cached credentials until it is closed. That is one reason browser applications use form login (module 02) or tokens (module 03).
11. **When is HTTP Basic a good choice?** Server-to-server calls, internal tools, actuator endpoints and tests, always over TLS.
