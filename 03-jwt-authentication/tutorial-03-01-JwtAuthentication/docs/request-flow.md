# Request Flow - Tutorial 03.01 JWT Authentication

## 1. Login: password in, token out

```mermaid
flowchart TB
    A["POST /api/auth/login<br/>{username, password}"] --> B["Filter chain: permitAll, no token needed"]
    B --> C["AuthController.login"]
    C --> D["AuthenticationManager.authenticate"]
    D --> E{"Password and<br/>account OK?"}
    E -- "no" --> F["401 problem+json<br/>Invalid username or password."]
    E -- "yes" --> G["AccessTokenService.issue<br/>iss, sub, aud, iat, exp, jti, roles"]
    G --> H["NimbusJwtEncoder signs with HS256"]
    H --> I["200 {access_token, token_type: Bearer, expires_in: 900}"]
```

## 2. Every later request: token in, user out

```mermaid
flowchart TB
    R["GET /api/orders<br/>Authorization: Bearer eyJ..."] --> CF["CorsFilter"]
    CF --> JF{"JwtAuthenticationFilter:<br/>Bearer header?"}
    JF -- "no" --> AN["AnonymousAuthenticationFilter"]
    JF -- "yes" --> V{"AccessTokenVerifier:<br/>alg, signature, exp,<br/>iss, aud, sub"}
    V -- "refused" --> E401["401 invalid_token<br/>expired or invalid"]
    V -- "verified" --> SC["SecurityContext = JwtAuthentication<br/>ROLE_ from the roles claim"]
    SC --> AZ{"AuthorizationFilter:<br/>hasRole(USER)?"}
    AN --> AZ
    AZ -- "anonymous" --> N401["401 Bearer challenge"]
    AZ -- "wrong role" --> N403["403 problem+json"]
    AZ -- "yes" --> CTRL["ShopController.myOrders(@AuthenticationPrincipal username)"]
    CTRL --> CLR["SecurityContextHolderFilter clears the context"]
```

## 3. A browser on another origin (CORS preflight)

```mermaid
flowchart TB
    P["OPTIONS /api/orders<br/>Origin: http://localhost:5173<br/>Access-Control-Request-Headers: authorization"] --> CF{"CorsFilter:<br/>origin allowed?"}
    CF -- "no" --> X["403 Invalid CORS request"]
    CF -- "yes" --> OK["200 with Access-Control-Allow-*<br/>no token needed, nothing else runs"]
    OK --> REAL["The browser sends the real POST<br/>with the Bearer header"]
```
