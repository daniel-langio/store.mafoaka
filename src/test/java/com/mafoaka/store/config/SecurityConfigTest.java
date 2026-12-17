package com.mafoaka.store.config;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = com.mafoaka.store.endpoint.rest.controller.RestProbe.class)
@Import({SecurityConfig.class, LoginRedirect.class, NextPageSuccessHandler.class, BearerKeyFilter.class, SecurityConfigTest.EnableSecurity.class, SecurityConfigTest.WhoAmI.class})
class SecurityConfigTest {
    @org.springframework.context.annotation.Configuration
    @org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
    static class EnableSecurity { }

    @org.springframework.web.bind.annotation.RestController
    static class WhoAmI {
        @org.springframework.web.bind.annotation.GetMapping("/v1/whoami") String whoami(java.security.Principal principal) { return principal == null ? "anonymous" : principal.getName(); }

        @org.springframework.web.bind.annotation.PostMapping("/v1/echo") String echo() { return "echo"; }
    }

    @Autowired MockMvc mvc;
    @org.springframework.test.context.bean.override.mockito.MockitoBean com.mafoaka.store.service.apikey.ApiKeyService apiKeys;

    @Test void protectedPagesRedirectAGuestToTheLogin() throws Exception {
        mvc.perform(get("/profile")).andExpect(status().isFound()).andExpect(redirectedUrl("/login?next=%2Fprofile"));
        mvc.perform(get("/admin/site")).andExpect(status().isFound());
    }

    @Test void theEditorPagesOfTheBlogNeedASignedInUserButReadingStaysPublic() throws Exception {
        mvc.perform(get("/articles/new")).andExpect(status().isFound()).andExpect(redirectedUrl("/login?next=%2Farticles%2Fnew"));
        mvc.perform(get("/articles/5a8d3c2e-9b41-4e07-8f6a-1c0d7e9b2a43/edit")).andExpect(status().isFound()).andExpect(redirectedUrl("/login?next=%2Farticles%2F5a8d3c2e-9b41-4e07-8f6a-1c0d7e9b2a43%2Fedit"));
        mvc.perform(get("/articles")).andExpect(status().isNotFound());
        mvc.perform(get("/articles/5a8d3c2e-9b41-4e07-8f6a-1c0d7e9b2a43")).andExpect(status().isNotFound());
    }

    @Test void writingAnArticleNeedsACsrfToken() throws Exception {
        mvc.perform(post("/articles")).andExpect(status().isForbidden());
        mvc.perform(post("/articles/preview")).andExpect(status().isForbidden());
    }

    @Test void htmxRequestsGetAnHxRedirectInsteadOfA302() throws Exception {
        mvc.perform(get("/profile").header("HX-Request", "true")).andExpect(status().isUnauthorized()).andExpect(header().string("HX-Redirect", "/login"));
    }

    @Test void aBouncedVisitorComesBackWithTheQueryOfThePage() throws Exception {
        mvc.perform(get("/profile?tab=articles")).andExpect(redirectedUrl("/login?next=%2Fprofile%3Ftab%3Darticles"));
    }

    @Test void anHtmxBounceUsesTheCurrentUrlOfTheBrowser() throws Exception {
        mvc.perform(get("/profile").header("HX-Request", "true").header("HX-Current-URL", "https://store.mafoaka.site/users/1?tab=articles&q=a"))
                .andExpect(status().isUnauthorized()).andExpect(header().string("HX-Redirect", "/login?next=%2Fusers%2F1%3Ftab%3Darticles%26q%3Da"));
    }

    @Test void theWebhookNeedsNoCsrfToken() throws Exception {
        mvc.perform(post("/papi/notify").content("{}")).andExpect(status().isNotFound());
    }

    @Test void otherWritesNeedACsrfToken() throws Exception {
        mvc.perform(post("/checkout")).andExpect(status().isForbidden());
    }

    @Test void theV1WebhookNeedsNoCsrfToken() throws Exception {
        mvc.perform(post("/v1/payment-notifications").content("{}")).andExpect(status().isNotFound());
    }

    @Test void theCsrfTokenIsKeptInAnHttpOnlyLaxCookieSoItSurvivesARestart() {
        var repository = new SecurityConfig().csrfTokenRepository();
        var request = new org.springframework.mock.web.MockHttpServletRequest();
        var response = new org.springframework.mock.web.MockHttpServletResponse();
        repository.saveToken(repository.generateToken(request), request, response);
        String cookie = response.getHeader("Set-Cookie");
        org.junit.jupiter.api.Assertions.assertTrue(cookie.startsWith("XSRF-TOKEN="), cookie);
        org.junit.jupiter.api.Assertions.assertTrue(cookie.contains("HttpOnly"), cookie);
        org.junit.jupiter.api.Assertions.assertEquals("Lax", response.getCookie("XSRF-TOKEN").getAttribute("SameSite"));
    }

    @Test void theCsrfTokenIsReadFromTheHeaderThatHtmxSends() {
        var repository = new SecurityConfig().csrfTokenRepository();
        org.junit.jupiter.api.Assertions.assertEquals("X-CSRF-TOKEN", repository.generateToken(new org.springframework.mock.web.MockHttpServletRequest()).getHeaderName());
    }

    @Test void aValidBearerKeyActsAsItsUserWithoutASessionOrACsrfToken() throws Exception {
        when(apiKeys.authenticate("good-key")).thenReturn(java.util.Optional.of(com.mafoaka.store.model.user.AppUser.builder().id(java.util.UUID.randomUUID()).email("hery@x.io").build()));
        mvc.perform(get("/v1/whoami").header("Authorization", "Bearer good-key")).andExpect(status().isOk()).andExpect(content().string("hery@x.io"))
                .andExpect(header().doesNotExist("Set-Cookie"));
        mvc.perform(post("/v1/echo").header("Authorization", "bearer good-key")).andExpect(status().isOk()).andExpect(content().string("echo"));
    }

    @Test void aWrongOrRevokedBearerKeyIsA401InTheErrorModelAndNothingRuns() throws Exception {
        when(apiKeys.authenticate("bad-key")).thenReturn(java.util.Optional.empty());
        mvc.perform(post("/v1/echo").header("Authorization", "Bearer bad-key")).andExpect(status().isUnauthorized())
                .andExpect(content().json("{\"status\":401,\"message\":\"The API key is wrong or revoked.\"}"));
        mvc.perform(get("/v1/whoami").header("Authorization", "Bearer bad-key")).andExpect(status().isUnauthorized());
    }

    @Test void withoutAKeyAWriteStillNeedsACsrfTokenAndABearerOutsideV1IsIgnored() throws Exception {
        mvc.perform(post("/v1/echo")).andExpect(status().isForbidden());
        mvc.perform(post("/checkout").header("Authorization", "Bearer good-key")).andExpect(status().isForbidden());
        mvc.perform(get("/v1/whoami")).andExpect(content().string("anonymous"));
        verify(apiKeys, never()).authenticate("good-key");
    }
}
