# Annotations - Tutorial 01.04 PasswordEncoder

Hashing passwords needs no annotation: one `PasswordEncoder` bean is enough. The only new annotation is
`@Profile` on the hash tool, so that it runs only when asked for.

## Spring Boot, Spring and Spring MVC

| Annotation | Where | What it does |
|---|---|---|
| `@SpringBootApplication` | `PasswordEncoderApplication` | Component scanning and auto-configuration. |
| `@Configuration` | `PasswordConfig`, `UserConfig`, `SecurityConfig`, `SecurityEventsConfig`, `OpenApiConfig` | Classes that contribute beans or configuration. |
| `@Bean` | `PasswordConfig.passwordEncoder`, `UserConfig.userDetailsService`, `SecurityConfig.securityFilterChain`, `SecurityEventsConfig.authorizationEventPublisher` | Registers the return value as a bean. The `InMemoryUserDetailsManager` bean makes `UserDetailsServiceAutoConfiguration` back off. |
| `@Component` | `SecurityEventLogger`, `EncodePasswordRunner` | Registers the class as a bean found by component scanning. |
| `@Profile("encode-password")` | `EncodePasswordRunner` | Creates the bean only when the profile `encode-password` is active. |
| `@EventListener` | `SecurityEventLogger` methods | Called when an event of the parameter type is published. |
| `@RestController` | `AccessController`, `AdminUserController` | Controller whose return values are written as JSON. |
| `@RequestMapping` | both controllers | Common path prefix (`/api`, `/api/admin/users`). |
| `@GetMapping` | controller methods | Maps `GET` + path to a method. |
| `@PathVariable` | `AdminUserController.findUser` | Binds `{username}` from the URL to the method parameter. |

## OpenAPI

| Annotation | Where | What it does |
|---|---|---|
| `@OpenAPIDefinition`, `@Info` | `OpenApiConfig` | Title, description with the three users, global security requirement. |
| `@SecurityScheme`, `@SecurityRequirement` | `OpenApiConfig` | Declares HTTP Basic for Swagger UI. Documentation only. |
| `@Tag`, `@Operation`, `@ApiResponse` | both controllers | Group, describe and document 200 / 401 / 403 / 404. |

## Tests

| Annotation | Where | What it does |
|---|---|---|
| `@SpringBootTest` | integration test classes | Starts the full application context. |
| `@SpringBootTest(properties = ...)` | `SpringBootBacksOffTests` | Adds `spring.security.user.*` to prove they are ignored. |
| `@SpringBootTest(webEnvironment = RANDOM_PORT)` | `RealServerStatusCodeTests` | Starts a real Tomcat on a free port. |
| `@LocalServerPort` | `RealServerStatusCodeTests` | Injects that port. |
| `@AutoConfigureMockMvc` | `AccessMatrixTests`, `SecurityEventsTests`, `SpringBootBacksOffTests` | `MockMvc` with the real security filters. |
| `@RecordApplicationEvents` | `SecurityEventsTests` | Records every application event published during a test. |
| `@ExtendWith(OutputCaptureExtension.class)` | `SecurityEventsTests` | Captures log output. |
| `@BeforeEach`, `@AfterEach` | `InMemoryUserDetailsManagerTests` | Fresh manager before each test, empty `SecurityContextHolder` after it. |
| `@Autowired`, `@Test` | all test classes | Injection and JUnit 5 test methods. |

## User builder methods (not annotations, but the core of this step)

| Method | Effect |
|---|---|
| `User.withUsername("bob")` | Starts a builder. |
| `.password("{noop}bob-password")` | Stored password; `{noop}` = plain text (01.04 replaces it). |
| `.roles("USER", "ADMIN")` | Authorities `ROLE_USER`, `ROLE_ADMIN`. Rejects names starting with `ROLE_`. |
| `.authorities("report:read")` | Authorities exactly as written. Replaces earlier `roles(...)`. |
| `.disabled(true)`, `.accountLocked(true)`, `.accountExpired(true)`, `.credentialsExpired(true)` | Account flags; each makes the login fail with its own exception. |
| `.build()` | Creates the immutable `User`. |
