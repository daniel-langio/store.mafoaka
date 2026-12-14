package com.mafoaka.store.config;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/** After a login, goes to the safe `next` page, else to the request that was bounced, else to the home page. */
@Component
class NextPageSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {
    private final LoginRedirect redirect;

    NextPageSuccessHandler(LoginRedirect redirect) { this.redirect = redirect; }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication) throws IOException, ServletException {
        String next = request.getParameter("next");
        if (!redirect.safe(next)) {
            super.onAuthenticationSuccess(request, response, authentication);
            return;
        }
        clearAuthenticationAttributes(request);
        getRedirectStrategy().sendRedirect(request, response, next);
    }
}
