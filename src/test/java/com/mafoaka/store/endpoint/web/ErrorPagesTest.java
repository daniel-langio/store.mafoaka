package com.mafoaka.store.endpoint.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mafoaka.store.exception.ConflictException;
import com.mafoaka.store.exception.ForbiddenException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.error.ErrorAttributes;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.ModelAndView;

class ErrorPagesTest extends WebTestSupport {
    private final ErrorAttributes errorAttributes = mock(ErrorAttributes.class);
    private final ErrorPages pages = new ErrorPages(layout, errorAttributes);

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

    @Test void eachClientErrorHasItsTitle() {
        assertEquals("Request not valid", resolve(HttpStatus.BAD_REQUEST).getModel().get("title"));
        assertEquals("Sign in required", resolve(HttpStatus.UNAUTHORIZED).getModel().get("title"));
        assertEquals("Conflict", resolve(HttpStatus.CONFLICT).getModel().get("title"));
        assertEquals("No longer available", resolve(HttpStatus.GONE).getModel().get("title"));
    }

    @Test void aBusinessErrorShowsItsOwnMessage() {
        when(errorAttributes.getError(any())).thenReturn(new ForbiddenException("Only the seller or an admin can delete this product."));
        ModelAndView view = resolve(HttpStatus.FORBIDDEN);
        assertEquals("Access denied", view.getModel().get("title"));
        assertEquals("Only the seller or an admin can delete this product.", view.getModel().get("message"));
        when(errorAttributes.getError(any())).thenReturn(new ConflictException("That email is already registered."));
        assertEquals("That email is already registered.", resolve(HttpStatus.CONFLICT).getModel().get("message"));
    }
}
