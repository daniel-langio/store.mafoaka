package com.mafoaka.store.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.error.ErrorAttributeOptions;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

class ApiErrorAttributesTest {
    private final ApiErrorAttributes attributes = new ApiErrorAttributes();

    private Map<String, Object> attributesOf(String path, int status) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setAttribute("jakarta.servlet.error.status_code", status);
        request.setAttribute("jakarta.servlet.error.request_uri", path);
        return attributes.getErrorAttributes(new ServletWebRequest(request), ErrorAttributeOptions.defaults());
    }

    @Test void anErrorUnderV1TakesTheErrorModelWithASpecificMessage() {
        assertEquals(Map.of("status", 404, "message", "This resource does not exist."), attributesOf("/v1/nothing", 404));
        assertEquals(Map.of("status", 405, "message", "This method is not allowed on this path."), attributesOf("/v1/products", 405));
        assertEquals(Map.of("status", 415, "message", "This content type is not supported."), attributesOf("/v1/orders", 415));
        assertEquals(Map.of("status", 403, "message", "The CSRF token is missing or invalid. Reload the page and try again."), attributesOf("/v1/orders", 403));
        assertEquals(Map.of("status", 401, "message", "Sign in to continue."), attributesOf("/v1/orders", 401));
        assertEquals(Map.of("status", 400, "message", "The request is malformed."), attributesOf("/v1/orders", 400));
        assertEquals(Map.of("status", 406, "message", "The response cannot be produced in the format that was asked."), attributesOf("/v1", 406));
        assertEquals(Map.of("status", 500, "message", "Something went wrong on our side. Try again later."), attributesOf("/v1/orders", 500));
        assertEquals(Map.of("status", 599, "message", "Something went wrong on our side. Try again later."), attributesOf("/v1/orders", 599));
    }

    @Test void anErrorOutsideV1KeepsTheDefaultAttributes() {
        Map<String, Object> page = attributesOf("/nothing", 404);
        assertEquals(404, page.get("status"));
        assertEquals("/nothing", page.get("path"));
        assertEquals("Not Found", page.get("error"));
        assertEquals("/v10", attributesOf("/v10", 404).get("path"));
    }
}
