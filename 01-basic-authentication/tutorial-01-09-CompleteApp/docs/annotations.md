# Annotations - Tutorial 01.09 Complete App

| Annotation | Where | Purpose |
|---|---|---|
| `@AuthenticationPrincipal` | on `@CurrentUser` | Resolves a controller parameter from `Authentication.getPrincipal()`. A principal of another type gives null. |
| `@CurrentUser` | `MeController`, `WebController` | New. Our meta-annotation for `@AuthenticationPrincipal`. |
| `@WithMockUser` | tests | Puts a `UsernamePasswordAuthenticationToken` with a `User` principal into the SecurityContext before the test. No password is checked, the user need not exist. Defaults: `user`, `password`, `ROLE_USER`. |
| `@WithUserDetails` | tests | Loads the user from the `UserDetailsService` bean and puts it into the SecurityContext. Real authorities and flags, no password check. |
| `@WithAnonymousUser` | tests | An `AnonymousAuthenticationToken`. |
| `@ParameterizedTest`, `@CsvSource` | `ModuleMatrixTests` | One test, one row per caller of the module matrix. |
| `@SpringBootTest`, `@AutoConfigureMockMvc` | tests | Full context and a MockMvc that runs through the real `FilterChainProxy`; spring-security-test's MockMvc support is applied automatically. |
| `@Configuration`, `@Bean`, `@Order` | config | Since 01.01 and 01.06. |
| `@Component`, `@Service` | `CurrentCaller`, `ProblemResponses`, `ReportService` | Ordinary Spring beans. |
| `@RestController`, `@GetMapping`, `@PostMapping`, `@RequestMapping` | controllers | Spring MVC. |
| `@Tag`, `@Operation`, `@ApiResponse`, `@Parameter(hidden = true)` | controllers | Swagger UI. `hidden` keeps `Authentication` and `@CurrentUser` parameters out of the documentation. |

Request post processors and builders of spring-security-test (not annotations, but used the same way):
`httpBasic(user, password)`, `user(name).roles(...)`, `anonymous()`, `csrf()`, `csrf().useInvalidToken()`,
`formLogin()`, `logout()`, and the result matchers `authenticated()` and `unauthenticated()`.
