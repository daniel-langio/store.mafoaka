package com.mafoaka.store.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean SecurityFilterChain chain(HttpSecurity http, NextPageSuccessHandler successHandler, LoginRedirect loginRedirect) throws Exception {
        http.csrf(c -> c.ignoringRequestMatchers("/papi/notify", "/v1/payment-notifications")) // server-to-server, authenticated by HMAC signature
            .authorizeHttpRequests(a -> a
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/profile", "/products/new", "/articles/new", "/articles/*/edit").authenticated()
                .requestMatchers(HttpMethod.POST, "/products", "/products/*/delete", "/favorites/*", "/articles", "/articles/*", "/articles/*/unpublish").authenticated()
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
