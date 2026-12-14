package com.mafoaka.store.config;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class LoginRedirectTest {
    private final LoginRedirect redirect = new LoginRedirect();

    @Test void followsASameOriginRelativePath() {
        for (String next : List.of("/", "/profile", "/articles/5?tab=x&q=a:b", "/products/new#top", "/loginx", "/registered")) assertTrue(redirect.safe(next), next);
    }

    @Test void refusesEveryOpenRedirectShape() {
        for (String next : List.of("//evil.com", "///evil.com", "/\\evil.com", "\\\\evil.com", "https://evil.com", "http:evil.com", "javascript:alert(1)", "evil.com", "profile", "", "/\t/evil.com", "/\n/evil.com", "/%0d", "/a\rb"))
            assertFalse(redirect.safe(next), next.replace("\t", "\\t"));
        assertFalse(redirect.safe(null));
    }

    @Test void refusesTheAuthenticationPages() {
        for (String next : List.of("/login", "/login?error", "/login/", "/Login", "/register", "/register?next=/", "/logout", "/logout#x")) assertFalse(redirect.safe(next), next);
    }

    @Test void aBouncedGetCarriesItsPathAndQuery() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/profile");
        request.setQueryString("tab=articles&q=a b");
        assertEquals("/login?next=%2Fprofile%3Ftab%3Darticles%26q%3Da%20b", redirect.loginUrlFor(request));
        assertEquals("/login", redirect.loginUrlFor(new MockHttpServletRequest("POST", "/products")));
    }

    @Test void anHtmxBounceReadsTheBrowserUrlAndIgnoresAnUnreadableOne() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/profile");
        request.addHeader("HX-Request", "true");
        assertEquals("/login", redirect.loginUrlFor(request));
        MockHttpServletRequest page = new MockHttpServletRequest("GET", "/profile");
        page.addHeader("HX-Request", "true");
        page.addHeader("HX-Current-URL", "http://localhost:8080/articles/new");
        assertEquals("/login?next=%2Farticles%2Fnew", redirect.loginUrlFor(page));
        MockHttpServletRequest broken = new MockHttpServletRequest("GET", "/profile");
        broken.addHeader("HX-Request", "true");
        broken.addHeader("HX-Current-URL", "http://[bad");
        assertEquals("/login", redirect.loginUrlFor(broken));
    }

    @Test void aWrongPasswordKeepsTheSafeNextOnly() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/login");
        assertEquals("/login?error", redirect.failureUrlFor(request));
        request.setParameter("next", "/articles/new");
        assertEquals("/login?error&next=%2Farticles%2Fnew", redirect.failureUrlFor(request));
        request.setParameter("next", "//evil.com");
        assertEquals("/login?error", redirect.failureUrlFor(request));
    }
}
