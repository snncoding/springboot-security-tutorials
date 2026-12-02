# Annotations - Tutorial 01.01 Default Security

This step uses no Spring Security annotation. That is the lesson: security is active without any.

## Spring Boot and Spring MVC

| Annotation | Where | What it does |
|---|---|---|
| `@SpringBootApplication` | `DefaultSecurityApplication` | Turns on component scanning and auto-configuration. Auto-configuration is what creates the default security. |
| `@Configuration` | `OpenApiConfig` | Marks a class that contributes Spring configuration. |
| `@RestController` | `HelloController` | A controller whose return values are written as JSON. |
| `@RequestMapping("/api")` | `HelloController` | Common path prefix of all endpoints in the class. |
| `@GetMapping` / `@PostMapping` | `HelloController` | Maps an HTTP method and path to a method. |
| `@RequestBody` | `HelloController.echo` | Reads the JSON body into `EchoRequest`. |

## OpenAPI (springdoc / swagger-annotations)

| Annotation | Where | What it does |
|---|---|---|
| `@OpenAPIDefinition` | `OpenApiConfig` | Title, version and description of the API, plus a global security requirement. |
| `@SecurityScheme` | `OpenApiConfig` | Declares an `http` / `basic` scheme named `basicAuth`. Swagger UI shows an "Authorize" button for it. It does **not** secure anything. |
| `@SecurityRequirement` | inside `@OpenAPIDefinition` | Tells Swagger UI to send the `basicAuth` credentials with every request. |
| `@Tag` | `HelloController` | Groups the endpoints in Swagger UI. |
| `@Operation` | controller methods | Summary and description of an endpoint. |
| `@ApiResponse` | controller methods | Documents the possible status codes (200, 401, 403). |

## Tests

| Annotation | Where | What it does |
|---|---|---|
| `@SpringBootTest` | both test classes | Starts the full application context, including the default security. |
| `@AutoConfigureMockMvc` | `HelloControllerSecurityTests` | Creates a `MockMvc` that runs requests through the real security filters. In Boot 4 it lives in `org.springframework.boot.webmvc.test.autoconfigure`. |
| `@Autowired` | test fields | Injects `MockMvc`, `SecurityProperties`, `UserDetailsService`, `SecurityFilterChain`. |
| `@Test` | test methods | JUnit 5 test. |

## Properties

| Property | Value | Meaning |
|---|---|---|
| `spring.application.name` | `tutorial-01-01-default-security` | Name shown in log lines. |
| `springdoc.swagger-ui.path` | `/swagger-ui.html` | Address of Swagger UI (redirects to `/swagger-ui/index.html`). |
| `springdoc.api-docs.path` | `/v3/api-docs` | Address of the OpenAPI JSON document. |
| `logging.level.org.springframework.security` | `TRACE` (commented out) | Logs every filter decision. Turn it on to follow a request. |
| `spring.security.user.name` / `.password` / `.roles` | *not set on purpose* | Would replace the generated user. Covered in 01.03. |
