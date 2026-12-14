package com.mafoaka.store.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import org.mockito.ArgumentCaptor;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;

class RememberMeConfigTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(RememberMeConfig.class)
            .withBean(UserDetailsService.class, () -> mock(UserDetailsService.class));

    @Test void withoutAKeyRememberMeIsNotConfiguredAndTheContextStarts() {
        runner.run(context -> assertTrue(context.getBeansOfType(TokenBasedRememberMeServices.class).isEmpty()));
        runner.withPropertyValues("app.remember-me-key=").run(context -> assertTrue(context.getBeansOfType(TokenBasedRememberMeServices.class).isEmpty()));
    }

    @Test void withAKeyTheCookieLastsThirtyDaysAndIsHttpOnlySecureAndLax() {
        runner.withPropertyValues("app.remember-me-key=a-long-random-key").run(context -> {
            TokenBasedRememberMeServices services = context.getBean(TokenBasedRememberMeServices.class);
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/login");
            request.setParameter("remember-me", "on");
            MockHttpServletResponse response = new MockHttpServletResponse();
            services.loginSuccess(request, response, UsernamePasswordAuthenticationToken.authenticated("hery@x.io", "x", java.util.List.of()));
            String cookie = response.getHeader("Set-Cookie");
            assertNotNull(cookie);
            assertTrue(cookie.startsWith("remember-me="), cookie);
            assertTrue(cookie.contains("Max-Age=2592000"), cookie);
            assertTrue(cookie.contains("HttpOnly"), cookie);
            assertTrue(cookie.contains("Secure"), cookie);
            HttpServletResponse capturing = mock(HttpServletResponse.class);
            services.loginSuccess(request, capturing, UsernamePasswordAuthenticationToken.authenticated("hery@x.io", "x", java.util.List.of()));
            ArgumentCaptor<Cookie> sent = ArgumentCaptor.forClass(Cookie.class);
            verify(capturing).addCookie(sent.capture());
            assertEquals("Lax", sent.getValue().getAttribute("SameSite"));
            assertTrue(sent.getValue().isHttpOnly());
            assertTrue(sent.getValue().getSecure());
        });
    }

    @Test void theCookieIsOnlySetWhenTheVisitorTicksTheBox() {
        runner.withPropertyValues("app.remember-me-key=k").run(context -> {
            MockHttpServletResponse response = new MockHttpServletResponse();
            context.getBean(TokenBasedRememberMeServices.class).loginSuccess(new MockHttpServletRequest("POST", "/login"), response,
                    UsernamePasswordAuthenticationToken.authenticated("hery@x.io", "x", java.util.List.of()));
            assertNull(response.getHeader("Set-Cookie"));
        });
    }

    @Test void logoutClearsTheCookie() {
        runner.withPropertyValues("app.remember-me-key=k").run(context -> {
            MockHttpServletResponse response = new MockHttpServletResponse();
            context.getBean(TokenBasedRememberMeServices.class).logout(new MockHttpServletRequest("POST", "/logout"), response, null);
            assertTrue(response.getHeader("Set-Cookie").contains("Max-Age=0"), response.getHeader("Set-Cookie"));
        });
    }
}
