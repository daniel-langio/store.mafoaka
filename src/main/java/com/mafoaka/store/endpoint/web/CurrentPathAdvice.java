package com.mafoaka.store.endpoint.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** The path and query of the page being rendered, so the LOG IN link can bring the visitor back to it. */
@ControllerAdvice(basePackages = "com.mafoaka.store.endpoint.web")
class CurrentPathAdvice {
    @ModelAttribute("currentPath")
    String currentPath(HttpServletRequest request) { return request.getRequestURI() + (request.getQueryString() == null ? "" : "?" + request.getQueryString()); }
}
