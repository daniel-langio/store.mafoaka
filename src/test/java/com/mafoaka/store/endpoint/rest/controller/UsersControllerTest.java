package com.mafoaka.store.endpoint.rest.controller;

import static java.util.UUID.randomUUID;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.mapper.UserMapper;
import com.mafoaka.store.endpoint.rest.validator.user.CreateUserValidator;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.ConflictException;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.model.user.Role;
import com.mafoaka.store.service.user.UserService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class UsersControllerTest extends RestTestSupport {
    private final UserService users = mock(UserService.class);
    private final MockMvc mvc = mvc(new UsersController(users, new UserMapper(), new CreateUserValidator()));

    @Test void registersAUser() throws Exception {
        UUID id = randomUUID();
        when(users.register("h@x.io", "Hery", "secret123", Role.USER)).thenReturn(AppUser.builder().id(id).displayName("Hery").email("h@x.io").role(Role.USER).build());
        mvc.perform(post("/v1/users").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"h@x.io\",\"name\":\"Hery\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(id.toString())).andExpect(jsonPath("$.displayName").value("Hery"))
                .andExpect(jsonPath("$.role").value("USER")).andExpect(jsonPath("$.email").doesNotExist()).andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test void refusesAnInvalidOrDuplicateUser() throws Exception {
        mvc.perform(post("/v1/users").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"nope\",\"name\":\"Hery\",\"password\":\"secret123\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Enter a valid email."));
        mvc.perform(post("/v1/users").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());
        when(users.register("h@x.io", "Hery", "secret123", Role.USER)).thenThrow(new ConflictException("That email is already registered."));
        mvc.perform(post("/v1/users").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"h@x.io\",\"name\":\"Hery\",\"password\":\"secret123\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409)).andExpect(jsonPath("$.message").value("That email is already registered."));
    }

    @Test void getsAPublicProfileOrNotFound() throws Exception {
        UUID id = randomUUID(), missing = randomUUID();
        when(users.findById(id)).thenReturn(Optional.of(AppUser.builder().id(id).displayName("Hery").role(Role.ADMIN).build()));
        when(users.findById(missing)).thenReturn(Optional.empty());
        mvc.perform(get("/v1/users/" + id)).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ADMIN"));
        mvc.perform(get("/v1/users/" + missing)).andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("User " + missing + " does not exist."));
    }
}
