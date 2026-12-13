package com.snncoding.security.completeapp.errors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * New in 01.09: writes an RFC 9457 "problem details" body straight into the servlet response.
 * <p>
 * The entry point and the access denied handler run inside the security filters, BEFORE Spring MVC. There is
 * no {@code @RestController} and no {@code @ExceptionHandler} at that point, so they write the response
 * themselves. This class gives both the same shape the controllers use (LoginController, 01.07):
 * <pre>
 * {"type":"about:blank","title":"Unauthorized","status":401,"detail":"...","instance":"/api/hello"}
 * </pre>
 */
@Component
public class ProblemResponses {

    private final JsonMapper jsonMapper;

    public ProblemResponses(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String detail)
            throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "about:blank");
        body.put("title", status.getReasonPhrase());
        body.put("status", status.value());
        body.put("detail", detail);
        body.put("instance", request.getRequestURI());

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        jsonMapper.writeValue(response.getOutputStream(), body);
    }
}
