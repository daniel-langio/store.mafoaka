package com.mafoaka.store.endpoint.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.ModelAndView;

class ErrorPagesTest extends WebTestSupport {
    private final ErrorPages pages = new ErrorPages(layout);

    private ModelAndView resolve(HttpStatus status) { return pages.resolveErrorView(new MockHttpServletRequest(), status, Map.of()); }

    @Test void notFoundSaysThePageDoesNotExist() {
        ModelAndView view = resolve(HttpStatus.NOT_FOUND);
        assertEquals("error", view.getViewName());
        assertEquals(HttpStatus.NOT_FOUND, view.getStatus());
        assertEquals("Page not found", view.getModel().get("title"));
        assertEquals("This page does not exist or was removed.", view.getModel().get("message"));
    }

    @Test void forbiddenSaysAccessIsDenied() {
        assertEquals("Access denied", resolve(HttpStatus.FORBIDDEN).getModel().get("title"));
        assertEquals("You do not have access to this page.", resolve(HttpStatus.FORBIDDEN).getModel().get("message"));
    }

    @Test void otherStatusesSaySomethingWentWrong() {
        ModelAndView view = resolve(HttpStatus.INTERNAL_SERVER_ERROR);
        assertEquals("Something went wrong", view.getModel().get("title"));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, view.getStatus());
        assertEquals(site.get(), view.getModel().get("site"));
    }
}
