package com.mafoaka.store.config;

import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.apikey.ApiKeyService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** A `/v1` call with `Authorization: Bearer <key>` acts as the user of the key, with that user's role and no session; a wrong or revoked key is a 401. */
@Component
class BearerKeyFilter extends OncePerRequestFilter {
    private static final String BEARER = "Bearer ";
    private final ApiKeyService keys;

    BearerKeyFilter(ApiKeyService keys) { this.keys = keys; }

    /** Such a call needs no CSRF token: the key is not a cookie the browser sends by itself. */
    boolean carriesBearerKey(HttpServletRequest request) {
        String path = request.getRequestURI();
        String header = request.getHeader("Authorization");
        return (path.equals("/v1") || path.startsWith("/v1/")) && header != null && header.regionMatches(true, 0, BEARER, 0, BEARER.length());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        if (!carriesBearerKey(request)) {
            chain.doFilter(request, response);
            return;
        }
        Optional<AppUser> user = keys.authenticate(request.getHeader("Authorization").substring(BEARER.length()).trim());
        if (user.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"status\":401,\"message\":\"The API key is wrong or revoked.\"}");
            return;
        }
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user.get().email(), null,
                AuthorityUtils.createAuthorityList("ROLE_" + user.get().role().name())));
        chain.doFilter(request, response);
    }
}
