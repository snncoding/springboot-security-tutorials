# Annotations - Tutorial 01.05 HTTP Basic

HTTP Basic needs no annotation: it is switched on and configured in the `SecurityFilterChain` bean.
This tutorial introduces no new annotation.

## Spring Boot, Spring and Spring MVC

| Annotation | Where | What it does |
|---|---|---|
| `@SpringBootApplication` | `HttpBasicApplication` | Component scanning and auto-configuration. |
| `@Configuration` | `PasswordConfig`, `UserConfig`, `SecurityConfig`, `SecurityEventsConfig`, `OpenApiConfig` | Classes that contribute beans or configuration. |
| `@Bean` | `PasswordConfig.passwordEncoder`, `UserConfig.userDetailsService`, `SecurityConfig.securityFilterChain`, `SecurityEventsConfig.authorizationEventPublisher` | Registers the return value as a bean. The `InMemoryUserDetailsManager` bean makes `UserDetailsServiceAutoConfiguration` back off. |
| `@Component` | `SecurityEventLogger` | Registers the class as a bean found by component scanning. |
| `@EventListener` | `SecurityEventLogger` methods | Called when an event of the parameter type is published. |
| `@RestController` | `AccessController`, `AdminUserController` | Controller whose return values are written as JSON. |
| `@RequestMapping` | both controllers | Common path prefix (`/api`, `/api/admin/users`). |
| `@GetMapping` | controller methods | Maps `GET` + path to a method. |
| `@PathVariable` | `AdminUserController.findUser` | Binds `{username}` from the URL to the method parameter. |

## OpenAPI

| Annotation | Where | What it does |
|---|---|---|
| `@OpenAPIDefinition`, `@Info` | `OpenApiConfig` | Title, description with the four users, global security requirement. |
| `@SecurityScheme`, `@SecurityRequirement` | `OpenApiConfig` | Declares HTTP Basic for Swagger UI. Documentation only. |
| `@Tag`, `@Operation`, `@ApiResponse` | both controllers | Group, describe and document 200 / 401 / 403 / 404. |

## Tests

| Annotation | Where | What it does |
|---|---|---|
| `@SpringBootTest` | integration test classes | Starts the full application context. |
| `@SpringBootTest(properties = ...)` | `SpringBootBacksOffTests` | Adds `spring.security.user.*` to prove they are ignored. |
| `@SpringBootTest(webEnvironment = RANDOM_PORT)` | `RealServerStatusCodeTests` | Starts a real Tomcat on a free port. |
| `@LocalServerPort` | `RealServerStatusCodeTests` | Injects that port. |
| `@AutoConfigureMockMvc` | `AccessMatrixTests`, `HttpBasicHeaderTests`, `SecurityEventsTests`, `SpringBootBacksOffTests` | `MockMvc` with the real security filters. |
| `@RecordApplicationEvents` | `SecurityEventsTests` | Records every application event published during a test. |
| `@ExtendWith(OutputCaptureExtension.class)` | `SecurityEventsTests` | Captures log output. |
| `@Autowired`, `@Test` | all test classes | Injection and JUnit 5 test methods. |

## HttpSecurity methods (not annotations, but the core of this step)

| Method | Effect |
|---|---|
| `.httpBasic(basic -> basic.realmName("Bookshop API"))` | Adds `BasicAuthenticationFilter` and the Basic entry point; the realm appears in every challenge. |
| `.httpBasic(Customizer.withDefaults())` | The same with the realm `Realm`. |
| (no `.formLogin(...)`) | No login page: every anonymous 401 is a Basic challenge. |
| `.sessionManagement(s -> s.sessionCreationPolicy(STATELESS))` | No HTTP session is created or used, and the request cache is switched off. |
