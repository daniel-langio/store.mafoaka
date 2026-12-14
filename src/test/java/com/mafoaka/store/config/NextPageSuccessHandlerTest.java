package com.mafoaka.store.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class NextPageSuccessHandlerTest {
    private final NextPageSuccessHandler handler = new NextPageSuccessHandler(new LoginRedirect());

    private String landing(String next) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/login");
        if (next != null) request.setParameter("next", next);
        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(request, response, null);
        return response.getRedirectedUrl();
    }

    @Test void returnsToTheVisitedPage() throws Exception {
        assertEquals("/articles/new?x=1", landing("/articles/new?x=1"));
    }

    @Test void fallsBackToTheHomePageForAMissingOrUnsafeNext() throws Exception {
        for (String next : new String[]{null, "", "//evil.com", "https://evil.com", "/\\evil.com", "/login", "/register", "/logout"}) assertEquals("/", landing(next), String.valueOf(next));
    }
}
