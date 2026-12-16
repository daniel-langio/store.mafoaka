package com.mafoaka.store.endpoint.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import com.mafoaka.store.exception.ApiException;
import org.springframework.boot.webmvc.autoconfigure.error.ErrorViewResolver;
import org.springframework.boot.webmvc.error.ErrorAttributes;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.servlet.ModelAndView;

/** Renders every error status in the site layout with a title, one sentence and a way back to the store. */
@Component
class ErrorPages implements ErrorViewResolver {
    private final Layout layout;
    private final ErrorAttributes errorAttributes;

    ErrorPages(Layout layout, ErrorAttributes errorAttributes) { this.layout = layout; this.errorAttributes = errorAttributes; }

    @Override
    public ModelAndView resolveErrorView(HttpServletRequest request, HttpStatus status, Map<String, Object> model) {
        Model page = new ExtendedModelMap();
        layout.fill(page, request.getSession(), request.getUserPrincipal());
        page.addAttribute("title", title(status));
        page.addAttribute("message", errorAttributes.getError(new ServletWebRequest(request)) instanceof ApiException e ? e.getMessage() : message(status));
        return new ModelAndView("error", page.asMap(), status);
    }

    private String title(HttpStatus status) {
        if (status == HttpStatus.BAD_REQUEST) return "Request not valid";
        if (status == HttpStatus.UNAUTHORIZED) return "Sign in required";
        if (status == HttpStatus.CONFLICT) return "Conflict";
        if (status == HttpStatus.GONE) return "No longer available";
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
