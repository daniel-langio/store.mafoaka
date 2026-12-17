package com.mafoaka.store.endpoint.rest.controller;

import static java.util.UUID.randomUUID;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.mapper.ApiKeyMapper;
import com.mafoaka.store.endpoint.rest.validator.PageValidator;
import com.mafoaka.store.endpoint.rest.validator.apikey.CreateApiKeyValidator;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.apikey.ApiKey;
import com.mafoaka.store.model.apikey.CreatedApiKey;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.apikey.ApiKeyService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class ApiKeysControllerTest extends RestTestSupport {
    private final ApiKeyService keys = mock(ApiKeyService.class);
    private final MockMvc mvc = mvc(new ApiKeysController(keys, new ApiKeyMapper(), new CreateApiKeyValidator(), new PageValidator(), currentUser));
    private final AppUser user = AppUser.builder().id(randomUUID()).build();

    @Test void createsAKeyAndShowsItsValueOnceWithA201() throws Exception {
        signIn(user);
        ApiKey stored = ApiKey.builder().id(randomUUID()).userId(user.id()).name("importer").hint("abcd…wxyz").createdAt(Instant.parse("2026-12-17T08:00:00Z")).build();
        when(keys.create(user.id(), "importer")).thenReturn(new CreatedApiKey(stored, "the-secret-value"));
        mvc.perform(post("/v1/api-keys").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" importer \"}").principal(principal))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(stored.id().toString())).andExpect(jsonPath("$.key").value("the-secret-value"))
                .andExpect(jsonPath("$.hint").value("abcd…wxyz")).andExpect(jsonPath("$.name").value("importer"));
    }

    @Test void refusesAGuestAndAnInvalidName() throws Exception {
        mvc.perform(post("/v1/api-keys").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"x\"}")).andExpect(status().isUnauthorized());
        signIn(user);
        mvc.perform(post("/v1/api-keys").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" \"}").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Name must be 1-60 characters."));
        mvc.perform(post("/v1/api-keys").contentType(MediaType.APPLICATION_JSON).content("{}").principal(principal)).andExpect(status().isBadRequest());
        mvc.perform(post("/v1/api-keys").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"" + "n".repeat(61) + "\"}").principal(principal)).andExpect(status().isBadRequest());
        verify(keys, never()).create(any(), any());
    }

    @Test void listsAPageOfTheKeysWithoutTheirSecret() throws Exception {
        signIn(user);
        ApiKey stored = ApiKey.builder().id(randomUUID()).name("importer").hint("abcd…wxyz").hash("secret-hash").build();
        when(keys.list(user.id(), 2, 5)).thenReturn(List.of(stored));
        mvc.perform(get("/v1/api-keys").param("page", "2").param("pageSize", "5").principal(principal)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].hint").value("abcd…wxyz")).andExpect(jsonPath("$[0].key").doesNotExist()).andExpect(jsonPath("$[0].hash").doesNotExist());
        mvc.perform(get("/v1/api-keys")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/api-keys").param("page", "0").principal(principal)).andExpect(status().isBadRequest());
    }

    @Test void revokesAKeyAndReturnsItWithItsDate() throws Exception {
        signIn(user);
        UUID id = randomUUID();
        when(keys.revoke(id, user)).thenReturn(ApiKey.builder().id(id).name("importer").hint("abcd…wxyz").revokedAt(Instant.parse("2026-12-17T09:00:00Z")).build());
        mvc.perform(delete("/v1/api-keys/" + id).principal(principal)).andExpect(status().isOk()).andExpect(jsonPath("$.revokedAt").value("2026-12-17T09:00:00Z"));
    }

    @Test void revokeRefusesAGuestAnotherUserAndAMissingKey() throws Exception {
        UUID id = randomUUID();
        mvc.perform(delete("/v1/api-keys/" + id)).andExpect(status().isUnauthorized());
        signIn(user);
        when(keys.revoke(id, user)).thenThrow(new ForbiddenException("Only the owner of the key or an admin can revoke it."));
        mvc.perform(delete("/v1/api-keys/" + id).principal(principal)).andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("Only the owner of the key or an admin can revoke it."));
        UUID missing = randomUUID();
        when(keys.revoke(missing, user)).thenThrow(new NotFoundException("API key " + missing + " does not exist."));
        mvc.perform(delete("/v1/api-keys/" + missing).principal(principal)).andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("API key " + missing + " does not exist."));
    }
}
