package com.mafoaka.store.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;

@Configuration
class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    /** The token lives in an HttpOnly cookie, so a page opened before a restart or a deploy still posts successfully. */
    @Bean CookieCsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository repository = new CookieCsrfTokenRepository();
        repository.setCookieCustomizer(cookie -> cookie.httpOnly(true).sameSite("Lax"));
        repository.setHeaderName("X-CSRF-TOKEN"); // the header site.js sends with every htmx request
        return repository;
    }

    /** The filter runs inside the security chain only, not a second time as a servlet filter. */
    @Bean FilterRegistrationBean<BearerKeyFilter> bearerKeyFilterRegistration(BearerKeyFilter filter) {
        FilterRegistrationBean<BearerKeyFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean SecurityFilterChain chain(HttpSecurity http, NextPageSuccessHandler successHandler, LoginRedirect loginRedirect,
                                   CookieCsrfTokenRepository csrfTokenRepository, BearerKeyFilter bearerKeyFilter, ObjectProvider<TokenBasedRememberMeServices> rememberMe, @Value("${app.remember-me-key:}") String rememberMeKey) throws Exception {
        TokenBasedRememberMeServices services = rememberMe.getIfAvailable();
        if (services != null) http.rememberMe(r -> r.key(rememberMeKey).rememberMeServices(services)); // logout clears its cookie
        http.addFilterBefore(bearerKeyFilter, CsrfFilter.class)
            .csrf(c -> c.csrfTokenRepository(csrfTokenRepository).ignoringRequestMatchers("/papi/notify", "/v1/payment-notifications") // server-to-server, authenticated by HMAC signature
                .ignoringRequestMatchers((RequestMatcher) bearerKeyFilter::carriesBearerKey)) // a bearer key that is wrong is answered 401 by the filter before anything runs
            .authorizeHttpRequests(a -> a
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/profile", "/products/new", "/articles/new", "/articles/*/edit", "/products/*/edit").authenticated()
                .requestMatchers(HttpMethod.POST, "/products", "/products/*/delete", "/favorites/*", "/articles", "/articles/*", "/articles/*/unpublish", "/products/*/edit", "/products/*/photos/*/delete", "/products/*/photos/*/cover").authenticated()
                .anyRequest().permitAll())
            .formLogin(f -> f.loginPage("/login").usernameParameter("email").successHandler(successHandler)
                .failureHandler((req, res, ex) -> res.sendRedirect(loginRedirect.failureUrlFor(req))).permitAll())
            .logout(l -> l.logoutSuccessUrl("/"))
            // htmx calls can't follow a 302 into a swap: tell htmx to navigate instead
            .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> {
                if ("true".equals(req.getHeader("HX-Request"))) { res.setHeader("HX-Redirect", loginRedirect.loginUrlFor(req)); res.setStatus(401); }
                else res.sendRedirect(loginRedirect.loginUrlFor(req));
            }));
        return http.build();
    }
}
