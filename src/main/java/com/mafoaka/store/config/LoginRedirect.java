package com.mafoaka.store.config;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriUtils;

/** Builds the login URLs that remember the page to come back to, and decides which `next` values are safe to follow. */
@Component
class LoginRedirect {
    private static final Set<String> AUTH_PATHS = Set.of("/login", "/register", "/logout");

    /** A same-origin relative path: one leading slash, no backslash, no control character, not an authentication page. */
    boolean safe(String next) {
        if (next == null || !next.startsWith("/") || next.startsWith("//") || next.contains("\\") || next.chars().anyMatch(c -> c < ' ' || c == 127)) return false;
        String path = next.split("[?#]", 2)[0].toLowerCase();
        return !AUTH_PATHS.contains(path.endsWith("/") && path.length() > 1 ? path.substring(0, path.length() - 1) : path);
    }

    /** Where a visitor bounced by a protected route goes: the login, which returns to the page they came from. */
    String loginUrlFor(HttpServletRequest request) {
        if ("true".equals(request.getHeader("HX-Request"))) return loginUrl(pathOf(request.getHeader("HX-Current-URL")), null);
        return loginUrl("GET".equals(request.getMethod()) ? request.getRequestURI() + (request.getQueryString() == null ? "" : "?" + request.getQueryString()) : null, null);
    }

    /** The login again after a wrong password, still carrying the page to come back to. */
    String failureUrlFor(HttpServletRequest request) { return loginUrl(request.getParameter("next"), "error"); }

    private String pathOf(String url) {
        if (url == null) return null;
        try {
            URI uri = URI.create(url);
            return uri.getRawPath() + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private String loginUrl(String next, String flag) {
        String query = flag == null ? "" : "?" + flag;
        if (!safe(next)) return "/login" + query;
        return "/login" + query + (query.isEmpty() ? "?" : "&") + "next=" + UriUtils.encode(next, StandardCharsets.UTF_8);
    }
}
