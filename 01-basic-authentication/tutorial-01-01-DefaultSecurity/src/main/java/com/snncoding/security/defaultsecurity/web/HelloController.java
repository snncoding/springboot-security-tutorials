package com.snncoding.security.defaultsecurity.web;

import com.snncoding.security.defaultsecurity.web.dto.EchoRequest;
import com.snncoding.security.defaultsecurity.web.dto.GreetingResponse;
import com.snncoding.security.defaultsecurity.web.dto.StatusResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A plain controller with no security code in it.
 * <p>
 * All three endpoints are protected anyway, because the default security of Spring Boot
 * requires an authenticated user for every request.
 */
@RestController
@RequestMapping("/api")
@Tag(name = "Hello", description = "Endpoints protected by the default security")
public class HelloController {

    @GetMapping("/hello")
    @Operation(summary = "Returns a greeting", description = "Requires an authenticated user.")
    @ApiResponse(responseCode = "200", description = "Greeting returned")
    @ApiResponse(responseCode = "401", description = "No or wrong credentials")
    public GreetingResponse hello() {
        return new GreetingResponse("Hello, you are authenticated!");
    }

    @GetMapping("/public/status")
    @Operation(summary = "Returns the application status",
            description = "Named 'public', but still protected: the default security does not know "
                    + "which endpoints should be public. Tutorial 01.06 opens it with a SecurityFilterChain.")
    @ApiResponse(responseCode = "200", description = "Status returned")
    @ApiResponse(responseCode = "401", description = "No or wrong credentials")
    public StatusResponse status() {
        return new StatusResponse("UP");
    }

    @PostMapping("/echo")
    @Operation(summary = "Echoes the posted text",
            description = "Rejected even with valid credentials, because the default security requires "
                    + "a CSRF token for POST requests. The CsrfFilter answers 403; on a real server the error "
                    + "is then forwarded to /error, which is protected too, so the client sees 401.")
    @ApiResponse(responseCode = "200", description = "Text echoed")
    @ApiResponse(responseCode = "401", description = "No or wrong credentials")
    @ApiResponse(responseCode = "403", description = "Missing CSRF token (seen as 401 after the /error forward)")
    public GreetingResponse echo(@RequestBody EchoRequest request) {
        return new GreetingResponse("You said: " + request.text());
    }
}
