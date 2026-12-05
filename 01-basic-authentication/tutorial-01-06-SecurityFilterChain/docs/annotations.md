# Annotations - Tutorial 01.06 SecurityFilterChain

## New in 01.06

| Annotation | Where | What it does |
|---|---|---|
| `@Order` | `SecurityConfig.apiSecurityFilterChain` (`1`), `SecurityConfig.webSecurityFilterChain` (`2`) | Sorts the `SecurityFilterChain` beans. `FilterChainProxy` asks them in this order; a lower number comes first. |
| `@Hidden` | `WebController` | Keeps the web pages out of the OpenAPI document; they are not part of the API. |

## Spring Boot, Spring and Spring MVC

| Annotation | Where | What it does |
|---|---|---|
| `@SpringBootApplication` | `FilterChainApplication` | Component scanning and auto-configuration. |
| `@Configuration` | `PasswordConfig`, `UserConfig`, `SecurityConfig`, `SecurityEventsConfig`, `OpenApiConfig` | Classes that contribute beans or configuration. |
| `@Bean` | both chain methods, `passwordEncoder`, `userDetailsService`, `authorizationEventPublisher` | Registers the return value as a bean. Our `SecurityFilterChain` beans make Spring Boot's default chain back off. |
| `@Component` | `SecurityEventLogger` | Registers the class as a bean found by component scanning. |
| `@EventListener` | `SecurityEventLogger` methods | Called when an event of the parameter type is published. |
| `@RestController` | all controllers | Controller whose return values are written to the response body. |
| `@RequestMapping` | `AdminUserController`, `PartnerController`, `FilterChainController`, `AccessController` | Common path prefix. |
| `@GetMapping` | controller methods | Maps `GET` + path to a method; `produces = TEXT_PLAIN_VALUE` for the web pages. |
| `@PathVariable` | `AdminUserController.findUser` | Binds `{username}` from the URL. |

## OpenAPI

| Annotation | Where | What it does |
|---|---|---|
| `@OpenAPIDefinition`, `@Info` | `OpenApiConfig` | Title and description: the two chains and the five users. |
| `@SecurityScheme`, `@SecurityRequirement` | `OpenApiConfig` | Declares HTTP Basic, so "Authorize" sends the header to the API chain. |
| `@Tag`, `@Operation`, `@ApiResponse` | API controllers | Groups and documents the endpoints. |

## Tests

| Annotation | Where | What it does |
|---|---|---|
| `@SpringBootTest` | all integration tests | Starts the full application context with both chains. |
| `@AutoConfigureMockMvc` | MockMvc tests | Wires `MockMvc` through `FilterChainProxy`. |
| `@RecordApplicationEvents` | `SecurityEventsTests` | Records authentication events. |
| `@LocalServerPort` | `RealServerStatusCodeTests` | The random port of the real server. |

## `HttpSecurity` methods used

| Method | Chain | What it does |
|---|---|---|
| `securityMatcher("/api/**")` | API | Limits the chain to these requests. |
| `authorizeHttpRequests(...)` | both | The access rules inside the chain. |
| `httpBasic(basic -> basic.realmName(...))` | API | HTTP Basic with the realm `Bookshop API`. |
| `sessionManagement(... STATELESS)` | API | No session is created or read. |
| `formLogin(Customizer.withDefaults())` | web | Login form at `/login`. |
| `logout(Customizer.withDefaults())` | web | Logout at `/logout`. |
