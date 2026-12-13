package com.mafoaka.store.endpoint.rest.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.exception.ApiExceptionHandler;
import com.mafoaka.store.exception.UnauthorizedException;
import com.mafoaka.store.model.user.AppUser;
import java.security.Principal;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Standalone MockMvc with the REST error advice and a mocked current user. */
abstract class RestTestSupport {
    protected final CurrentUser currentUser = mock(CurrentUser.class);
    protected final Principal principal = () -> "me@x.io";

    protected RestTestSupport() {
        when(currentUser.require(null)).thenThrow(new UnauthorizedException("Sign in to continue."));
    }

    protected void signIn(AppUser user) {
        when(currentUser.require(principal)).thenReturn(user);
        when(currentUser.find(principal)).thenReturn(java.util.Optional.of(user));
    }

    protected MockMvc mvc(Object controller) {
        return MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new ApiExceptionHandler()).build();
    }
}
