package com.mafoaka.store.endpoint.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.boot.autoconfigure.web.servlet.error.ErrorViewResolver;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.web.servlet.ModelAndView;

/** Renders every error status in the site layout with a title, one sentence and a way back to the store. */
@Component
class ErrorPages implements ErrorViewResolver {
    private final Layout layout;

    ErrorPages(Layout layout) { this.layout = layout; }

    @Override
    public ModelAndView resolveErrorView(HttpServletRequest request, HttpStatus status, Map<String, Object> model) {
        Model page = new ExtendedModelMap();
        layout.fill(page, request.getSession(), request.getUserPrincipal());
        page.addAttribute("title", title(status));
        page.addAttribute("message", message(status));
        return new ModelAndView("error", page.asMap(), status);
    }

    private String title(HttpStatus status) {
        if (status == HttpStatus.NOT_FOUND) return "Page not found";
        if (status == HttpStatus.FORBIDDEN) return "Access denied";
        return "Something went wrong";
    }

    private String message(HttpStatus status) {
        if (status == HttpStatus.NOT_FOUND) return "This page does not exist or was removed.";
        if (status == HttpStatus.FORBIDDEN) return "You do not have access to this page.";
        return "The store could not complete your request. Please try again in a moment.";
    }
}
