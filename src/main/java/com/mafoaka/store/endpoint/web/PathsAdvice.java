package com.mafoaka.store.endpoint.web;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** `${paths.product(p)}` in the templates: Thymeleaf forbids bean references (`@paths`) in link attributes. */
@ControllerAdvice(basePackages = "com.mafoaka.store.endpoint.web")
class PathsAdvice {
    private final Paths paths;

    PathsAdvice(Paths paths) { this.paths = paths; }

    @ModelAttribute("paths")
    Paths paths() { return paths; }
}
