package com.mafoaka.store.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;

/** Remember-me exists only when a key is configured, so the app boots and its tests run without one. */
@Configuration
class RememberMeConfig {
    private static final int THIRTY_DAYS_IN_SECONDS = 30 * 24 * 60 * 60;

    @Bean @ConditionalOnExpression("!'${app.remember-me-key:}'.isBlank()")
    TokenBasedRememberMeServices rememberMeServices(@Value("${app.remember-me-key}") String key, UserDetailsService users) {
        TokenBasedRememberMeServices services = new TokenBasedRememberMeServices(key, users);
        services.setTokenValiditySeconds(THIRTY_DAYS_IN_SECONDS);
        services.setUseSecureCookie(true);
        services.setCookieCustomizer(cookie -> { cookie.setHttpOnly(true); cookie.setAttribute("SameSite", "Lax"); });
        return services;
    }
}
