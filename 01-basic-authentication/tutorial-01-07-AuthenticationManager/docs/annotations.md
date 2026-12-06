# Annotations - Tutorial 01.07 AuthenticationManager

## New in 01.07

| Annotation | Where | What it does |
|---|---|---|
| `@PostMapping` | `LoginController.login` | Maps `POST /api/auth/login` to the method. The first `POST` of the series. |
| `@RequestBody` | `LoginController.login` | Reads the JSON body into a `LoginRequest` record. No body: 400. |
| `@ExceptionHandler` | `LoginController.loginFailed` | Turns every `AuthenticationException` thrown in this controller into the same 401 `ProblemDetail`, before the `ExceptionTranslationFilter` can answer with a Basic challenge. |
| `@SecurityRequirements` (empty) | `LoginController.login` | Tells Swagger UI that this endpoint needs no Basic header. |

## Spring Boot, Spring and Spring MVC

| Annotation | Where | What it does |
|---|---|---|
| `@SpringBootApplication` | `AuthenticationManagerApplication` | Component scanning and auto-configuration. |
| `@Configuration` | `AuthenticationConfig`, `PasswordConfig`, `UserConfig`, `SecurityConfig`, `SecurityEventsConfig`, `OpenApiConfig` | Classes that contribute beans or configuration. |
| `@Bean` | `authenticationManager`, both chain methods, `passwordEncoder`, `userDetailsService`, `authorizationEventPublisher` | Registers the return value as a bean. |
| `@Order` | both chain methods | The order in which `FilterChainProxy` asks the chains (01.06). |
| `@Component` | `SecurityEventLogger`, `AuthenticationManagerInspector` | Beans found by component scanning. |
| `@EventListener` | `SecurityEventLogger` methods | Called for authentication and authorization events. |
| `@RestController`, `@RequestMapping`, `@GetMapping`, `@PathVariable` | controllers | Unchanged from 01.06. |

## OpenAPI

| Annotation | Where | What it does |
|---|---|---|
| `@OpenAPIDefinition`, `@Info` | `OpenApiConfig` | Title and description: one manager, the login endpoint, six users. |
| `@SecurityScheme`, `@SecurityRequirement` | `OpenApiConfig` | HTTP Basic for the API by default. |
| `@Tag`, `@Operation`, `@ApiResponse` | API controllers | Groups and documents the endpoints. |

## Tests

| Annotation | Where | What it does |
|---|---|---|
| `@SpringBootTest` | integration tests | Starts the full application context. |
| `@AutoConfigureMockMvc` | MockMvc tests | Wires `MockMvc` through `FilterChainProxy`. |
| `@RecordApplicationEvents` | `SecurityEventsTests`, `HandBuiltManagerPitfallsTests` | Records authentication events. |
| `@ParameterizedTest`, `@CsvSource` | `LoginEndpointTests` | One test method, six failure rows. |
| `@ExtendWith(OutputCaptureExtension.class)` | `LoginEndpointTests`, `SecurityEventsTests` | Captures the log lines of the `SecurityEventLogger`. |
| `@LocalServerPort` | `RealServerStatusCodeTests` | The random port of the real server. |
