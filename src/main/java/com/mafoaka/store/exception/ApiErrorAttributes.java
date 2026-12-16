package com.mafoaka.store.exception;

import java.util.Map;
import org.springframework.boot.web.error.ErrorAttributeOptions;
import org.springframework.boot.webmvc.error.DefaultErrorAttributes;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.WebRequest;

/** The errors that never reach a controller (unknown path, wrong method, wrong content type, missing CSRF token) take the Error model of doc/api.yml under /v1. */
@Component
class ApiErrorAttributes extends DefaultErrorAttributes {
    @Override
    public Map<String, Object> getErrorAttributes(WebRequest request, ErrorAttributeOptions options) {
        Map<String, Object> attributes = super.getErrorAttributes(request, options);
        Object path = attributes.get("path");
        if (!(path instanceof String uri && (uri.equals("/v1") || uri.startsWith("/v1/")))) return attributes;
        int status = (Integer) attributes.get("status");
        return Map.of("status", status, "message", message(status));
    }

    private String message(int status) {
        return switch (HttpStatus.resolve(status) == null ? HttpStatus.INTERNAL_SERVER_ERROR : HttpStatus.resolve(status)) {
            case UNAUTHORIZED -> "Sign in to continue.";
            case FORBIDDEN -> "The CSRF token is missing or invalid. Reload the page and try again.";
            case NOT_FOUND -> "This resource does not exist.";
            case METHOD_NOT_ALLOWED -> "This method is not allowed on this path.";
            case NOT_ACCEPTABLE -> "The response cannot be produced in the format that was asked.";
            case UNSUPPORTED_MEDIA_TYPE -> "This content type is not supported.";
            case BAD_REQUEST -> "The request is malformed.";
            default -> "Something went wrong on our side. Try again later.";
        };
    }
}
