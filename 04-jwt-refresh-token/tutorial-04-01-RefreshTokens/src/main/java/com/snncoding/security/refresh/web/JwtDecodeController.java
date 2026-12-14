package com.snncoding.security.refresh.web;

import com.snncoding.security.refresh.token.JwtInspector;
import com.snncoding.security.refresh.web.dto.DecodeRequest;
import com.snncoding.security.refresh.web.dto.DecodedToken;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 03.01 JWT Fundamentals: {@code POST /api/public/jwt/decode} shows what is inside a token.
 * <p>
 * Public on purpose: it does nothing an attacker cannot do with any Base64 decoder. It never verifies.
 */
@RestController
public class JwtDecodeController {

    static final String WARNING = "Decoded, NOT verified. Anybody can read a JWT; only the signature check "
            + "of the server can tell whether it is genuine.";

    private final JwtInspector inspector;

    public JwtDecodeController(JwtInspector inspector) {
        this.inspector = inspector;
    }

    @Operation(summary = "Decode a JWT without verifying it (what everybody can see)")
    @SecurityRequirements
    @PostMapping("/api/public/jwt/decode")
    public DecodedToken decode(@Valid @RequestBody DecodeRequest request) {
        JwtInspector.Parts parts = inspector.inspect(request.token());
        return new DecodedToken(parts.header(), parts.payload(), parts.signatureBytes(), false, WARNING);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail notAJwt(IllegalArgumentException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }
}
