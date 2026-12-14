# Annotations - Tutorial 03.01 JWT Authentication

| Annotation | Where | Purpose |
|---|---|---|
| `@SpringBootApplication` | `JwtAuthenticationApplication` | component scan, auto-configuration, configuration class |
| `@ConfigurationPropertiesScan` | `JwtAuthenticationApplication` | finds `JwtProperties` and `CorsProperties` |
| `@ConfigurationProperties("bookshop.jwt")` | `JwtProperties` | binds issuer, audience, secret, validity and clock skew |
| `@ConfigurationProperties("bookshop.cors")` | `CorsProperties` | binds the allowed origins and the preflight max age |
| `@Configuration`, `@Bean` | `SecurityConfig`, `JwtConfig`, `CorsConfig`, `AuthenticationConfig`, `ClockConfig`, `PasswordConfig` | define the filter chain, the key, the encoder and decoder, the CORS rules, the manager, the clock |
| `@Service`, `@Component` | `AccessTokenService`, `AccessTokenVerifier`, `JwtInspector`, `JpaUserDetailsService`, `ProblemResponses` | beans found by the component scan |
| `@RestController`, `@PostMapping`, `@GetMapping`, `@RequestBody` | controllers | the REST endpoints |
| `@Valid`, `@NotBlank`, `@Min`, `@Max` | `LoginRequest`, `OrderRequest` | a request without user name or password is a 400 before any security code runs |
| `@ExceptionHandler` | `AuthController`, `JwtDecodeController` | turns a failed login into one 401 problem, a non-JWT into a 400 |
| `@AuthenticationPrincipal` | `MeController`, `ShopController` | injects the principal of the `JwtAuthentication`: the user name from `sub` |
| `@JsonProperty` | `TokenResponse` | writes the OAuth 2.0 names `access_token`, `token_type`, `expires_in` |
| `@Entity`, `@Table`, `@Column`, `@ElementCollection` | `UserAccount` | the users table (since 02.07) |
| `@Transactional` | `JpaUserDetailsService`, `ShopController.users` | reads users in a transaction |
| `@EventListener` | `SecurityEventLogger` | one log line per login success, failure and authorization refusal |
| `@OpenAPIDefinition`, `@SecurityScheme`, `@SecurityRequirements`, `@Operation` | `OpenApiConfig`, controllers | Swagger UI with an "Authorize" button for the Bearer token |
| `@SpringBootTest`, `@AutoConfigureMockMvc`, `@ActiveProfiles`, `@Import`, `@TestConfiguration`, `@Primary` | tests | the whole application with a movable clock |
| `@ParameterizedTest`, `@CsvSource` | `AccessMatrixTests`, `LoginApiTests` | one test per row of the behaviour matrix |
