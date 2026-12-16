package com.mafoaka.store.exception;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

/** The pages answer an uncaught business error with its status; the error page shows its message. */
@ControllerAdvice(basePackages = "com.mafoaka.store.endpoint.web")
public class WebExceptionHandler {
    @ExceptionHandler(ApiException.class)
    void handle(ApiException e, HttpServletResponse response) throws IOException {
        response.sendError(e.status().value(), e.getMessage());
    }
}
