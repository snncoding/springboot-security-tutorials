# Annotations - Tutorial 01.08 AuthenticationProvider

01.08 adds no new Spring annotation: an `AuthenticationProvider`, a token and a converter are plain
classes. What is new is an annotation attribute on the OpenAPI side and the decision to keep the
provider and the filter *out* of the bean container.

## New in 01.08

| Annotation | Where | What it does |
|---|---|---|
| `@SecurityScheme(type = APIKEY, in = HEADER, paramName = "X-API-Key")` | `OpenApiConfig` | Swagger UI's *Authorize* dialog offers the API key next to HTTP Basic. Documentation only. |
| `@Bean` (on `apiKeyStore`) | `ApiKeyConfig` | The key store is a bean; the provider that reads it is deliberately not (a single `AuthenticationProvider` bean would replace the `DaoAuthenticationProvider` in Spring Security's global manager). |

## Spring Boot, Spring and Spring MVC

| Annotation | Where | What it does |
|---|---|---|
| `@SpringBootApplication` | `AuthenticationProviderApplication` | Component scanning and auto-configuration. |
| `@Configuration` | `ApiKeyConfig`, `AuthenticationConfig`, `PasswordConfig`, `UserConfig`, `SecurityConfig`, `SecurityEventsConfig`, `OpenApiConfig` | Classes that contribute beans or configuration. |
| `@Bean` | `apiKeyStore`, `authenticationManager`, both chain methods, `passwordEncoder`, `userDetailsService`, `authorizationEventPublisher` | Registers the return value as a bean. |
| `@Order` | both chain methods | The order in which `FilterChainProxy` asks the chains (01.06). |
| `@Component` | `SecurityEventLogger`, `AuthenticationManagerInspector` | Beans found by component scanning. |
| `@EventListener` | `SecurityEventLogger` methods | Called for authentication and authorization events, now also for API keys. |
| `@RestController`, `@RequestMapping`, `@GetMapping`, `@PostMapping`, `@RequestBody`, `@ExceptionHandler` | controllers | Unchanged from 01.07. |

## Tests

| Annotation | Where | What it does |
|---|---|---|
| `@Test` | `ApiKeyAuthenticationProviderTests`, `ProviderChainTests` | Plain unit tests: a provider needs no Spring context. |
| `@SpringBootTest`, `@AutoConfigureMockMvc` | `ApiKeyEndpointTests` and the other integration tests | Full context; `MockMvc` through `FilterChainProxy`. |
| `@RecordApplicationEvents`, `@ExtendWith(OutputCaptureExtension.class)` | `SecurityEventsTests` | Records the events and captures the log, to prove the raw key is never logged. |
| `@LocalServerPort` | `RealServerStatusCodeTests` | The random port of the real server. |
