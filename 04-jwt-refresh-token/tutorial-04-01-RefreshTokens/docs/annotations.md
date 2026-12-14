# Annotations - Tutorial 04.01 Refresh Tokens

New in module 04 first, then the ones known from module 03.

| Annotation | Where | Purpose |
|---|---|---|
| `@Transactional(noRollbackFor = InvalidRefreshTokenException.class)` | `RefreshTokenService`, `TokenPairService` | the revocation after a reuse is saved although the refresh then fails |
| `@Modifying`, `@Query` (update) | `StoredRefreshTokenRepository.markUsed` | one SQL statement marks a token used only if nobody did before: two parallel refreshes cannot both win |
| `@Query` (select, delete) | the session, token and denylist repositories | active sessions, live access tokens of a session, cleanup |
| `@ManyToOne`, `@JoinColumn` | `StoredRefreshToken.session` | every refresh token belongs to one session (token family) |
| `@Enumerated(EnumType.STRING)` | `RefreshSession.revokeReason`, `DeniedAccessToken.reason` | the reason as readable text in the table |
| `@EnableScheduling`, `@Scheduled(cron = ...)` | `RefreshTokensApplication`, `TokenCleanupJob` | the hourly cleanup of expired denylist rows and old sessions |
| `@ConfigurationProperties("bookshop.refresh")` | `RefreshProperties` | token validity, session lifetime, retention |
| `@DeleteMapping`, `@PathVariable` | `SessionController` | end one session, revoke a user's sessions |
| `@JsonProperty("refresh_token")` | `TokenResponse`, `RefreshRequest` | the OAuth 2.0 names in requests and answers |
| `@SpringBootApplication`, `@ConfigurationPropertiesScan` | `RefreshTokensApplication` | as in 03.01 |
| `@ConfigurationProperties("bookshop.jwt")`, `("bookshop.cors")` | `JwtProperties`, `CorsProperties` | as in 03.01 |
| `@Configuration`, `@Bean` | `SecurityConfig`, `JwtConfig`, `CorsConfig`, ... | as in 03.01 |
| `@Service`, `@Component` | services, `TokenCleanupJob`, `ProblemResponses` | beans found by the component scan |
| `@RestController`, `@PostMapping`, `@GetMapping`, `@RequestBody`, `@Valid`, `@NotBlank` | controllers, DTOs | the REST endpoints and their validation |
| `@ExceptionHandler` | `AuthController` | one 401 for a failed login, one 400 `invalid_grant` for a refused refresh |
| `@AuthenticationPrincipal` | `MeController`, `ShopController` | the user name from `sub` |
| `@Entity`, `@Table`, `@Column`, `@Id`, `@GeneratedValue` | `UserAccount`, `RefreshSession`, `StoredRefreshToken`, `DeniedAccessToken` | the tables |
| `@EventListener` | `SecurityEventLogger` | one log line per login and refusal |
| `@OpenAPIDefinition`, `@SecurityScheme`, `@SecurityRequirements`, `@Operation` | `OpenApiConfig`, controllers | Swagger UI |
| `@SpringBootTest`, `@AutoConfigureMockMvc`, `@ActiveProfiles`, `@Import`, `@TestConfiguration`, `@Primary` | tests | the whole application with a movable clock |
| `@ParameterizedTest`, `@CsvSource` | `LifecycleMatrixTests`, `AccessMatrixTests` | one test per row of the behaviour matrix |
