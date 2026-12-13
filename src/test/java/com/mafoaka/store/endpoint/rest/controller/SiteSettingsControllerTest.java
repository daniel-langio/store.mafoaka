package com.mafoaka.store.endpoint.rest.controller;

import static java.util.UUID.randomUUID;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.mapper.SiteSettingsMapper;
import com.mafoaka.store.endpoint.rest.validator.site.SiteSettingsValidator;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.model.site.SiteSettings;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.SiteSettingsService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class SiteSettingsControllerTest extends RestTestSupport {
    private final SiteSettingsService site = mock(SiteSettingsService.class);
    private final MockMvc mvc = mvc(new SiteSettingsController(site, new SiteSettingsMapper(), new SiteSettingsValidator(), currentUser));
    private final AppUser admin = AppUser.builder().id(randomUUID()).build();
    private static final String BODY = "{\"barEnabled\":true,\"barText\":\"Hello\",\"heroMode\":\"text\",\"heroTitle\":\"Title\",\"heroSubtitle\":\"sub\"}";

    @Test void getsTheSettings() throws Exception {
        when(site.get()).thenReturn(SiteSettings.builder().barText("Hello").heroTitle("Title").build());
        mvc.perform(get("/v1/site-settings")).andExpect(status().isOk()).andExpect(jsonPath("$.barText").value("Hello")).andExpect(jsonPath("$.heroMode").value("text"));
    }

    @Test void replacesTheSettings() throws Exception {
        signIn(admin);
        when(site.update(any(AppUser.class), any(SiteSettings.class))).thenAnswer(i -> i.getArgument(1));
        mvc.perform(put("/v1/site-settings").contentType(MediaType.APPLICATION_JSON).content(BODY).principal(principal))
                .andExpect(status().isOk()).andExpect(jsonPath("$.heroTitle").value("Title")).andExpect(jsonPath("$.barText").value("Hello"));
        verify(site).update(eq(admin), any(SiteSettings.class));
    }

    @Test void refusesAGuestAnInvalidBodyAndANonAdmin() throws Exception {
        mvc.perform(put("/v1/site-settings").contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isUnauthorized());
        signIn(admin);
        mvc.perform(put("/v1/site-settings").contentType(MediaType.APPLICATION_JSON).content("{\"heroMode\":\"text\",\"heroTitle\":\"\"}").principal(principal))
                .andExpect(status().isBadRequest());
        when(site.update(any(AppUser.class), any(SiteSettings.class))).thenThrow(new ForbiddenException("Only an admin can edit the site settings."));
        mvc.perform(put("/v1/site-settings").contentType(MediaType.APPLICATION_JSON).content(BODY).principal(principal))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("Only an admin can edit the site settings."));
    }

    @Test void reportsAMissingHeroProductAsBadRequest() throws Exception {
        signIn(admin);
        when(site.update(any(AppUser.class), any(SiteSettings.class))).thenThrow(new BadRequestException("Pick a product for the hero."));
        mvc.perform(put("/v1/site-settings").contentType(MediaType.APPLICATION_JSON).content(BODY.replace("text", "product")).principal(principal)).andExpect(status().isBadRequest());
    }
}
