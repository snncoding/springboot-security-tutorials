# Annotations - Tutorial 01.02 Authentication vs Authorization

Spring Security is configured with a `@Bean` method, not with security annotations. Method-level annotations
such as `@PreAuthorize` follow in module 07.

## Spring Boot, Spring and Spring MVC

| Annotation | Where | What it does |
|---|---|---|
| `@SpringBootApplication` | `AuthenticationVsAuthorizationApplication` | Component scanning and auto-configuration. |
| `@Configuration` | `SecurityConfig`, `SecurityEventsConfig`, `OpenApiConfig` | Classes that contribute beans or configuration. |
| `@Bean` | `SecurityConfig.securityFilterChain`, `SecurityEventsConfig.authorizationEventPublisher` | Registers the return value as a Spring bean. The `SecurityFilterChain` bean replaces Spring Boot's default chain. |
| `@Component` | `SecurityEventLogger` | Registers the class as a bean found by component scanning. |
| `@EventListener` | `SecurityEventLogger` methods | Calls the method when an application event of the parameter type is published. |
| `@RestController` | `AccessController` | Controller whose return values are written as JSON. |
| `@RequestMapping("/api")` | `AccessController` | Common path prefix. |
| `@GetMapping` | `AccessController` methods | Maps `GET` + path to a method. |

## OpenAPI

| Annotation | Where | What it does |
|---|---|---|
| `@OpenAPIDefinition`, `@Info` | `OpenApiConfig` | Title, version, description, global security requirement. |
| `@SecurityScheme` | `OpenApiConfig` | Declares HTTP Basic for Swagger UI. Documentation only. |
| `@SecurityRequirement` | `OpenApiConfig` | Swagger UI sends the Basic credentials with every call. |
| `@Tag`, `@Operation`, `@ApiResponse` | `AccessController` | Group, describe and document 200 / 401 / 403. |

## Tests

| Annotation | Where | What it does |
|---|---|---|
| `@SpringBootTest` | all test classes | Starts the full application context. |
| `@SpringBootTest(webEnvironment = RANDOM_PORT)` | `RealServerStatusCodeTests` | Starts a real Tomcat on a free port. |
| `@LocalServerPort` | `RealServerStatusCodeTests` | Injects that port. |
| `@AutoConfigureMockMvc` | `AccessMatrixTests`, `SecurityEventsTests` | `MockMvc` with the real security filters. |
| `@RecordApplicationEvents` | `SecurityEventsTests` | Records every application event published during a test (`ApplicationEvents`). |
| `@ExtendWith(OutputCaptureExtension.class)` | `SecurityEventsTests` | Captures log output (`CapturedOutput`). |
| `@Autowired`, `@Test` | all test classes | Injection and JUnit 5 test methods. |

## Properties

| Property | Value | Phase |
|---|---|---|
| `spring.security.user.name` | `alice` | authentication |
| `spring.security.user.password` | `alice-password` | authentication |
| `spring.security.user.roles` | `USER` | authorization data (becomes `ROLE_USER`) |
