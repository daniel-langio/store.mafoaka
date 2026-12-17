package com.mafoaka.store.endpoint.rest.controller;

import static java.util.UUID.randomUUID;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.mapper.ProductActionMapper;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.model.product.ProductPurge;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.model.user.Role;
import com.mafoaka.store.service.product.ProductService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;

class ProductPurgesControllerTest extends RestTestSupport {
    private final ProductService products = mock(ProductService.class);
    private final MockMvc mvc = mvc(new ProductPurgesController(products, new ProductActionMapper(), currentUser));

    @Test void anAdminPurgesTheArchiveAndGetsTheDeletedIdsWith201() throws Exception {
        AppUser admin = AppUser.builder().id(randomUUID()).role(Role.ADMIN).build();
        signIn(admin);
        UUID id = randomUUID();
        when(products.purgeArchived(admin)).thenReturn(new ProductPurge(Instant.parse("2026-11-17T03:00:00Z"), List.of(id)));
        mvc.perform(post("/v1/product-purges").principal(principal)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.archivedBefore").value("2026-11-17T03:00:00Z")).andExpect(jsonPath("$.productIds[0]").value(id.toString()));
    }

    @Test void refusesAGuestAndAUserWhoIsNotAnAdmin() throws Exception {
        mvc.perform(post("/v1/product-purges")).andExpect(status().isUnauthorized());
        AppUser user = AppUser.builder().id(randomUUID()).build();
        signIn(user);
        when(products.purgeArchived(user)).thenThrow(new ForbiddenException("Only an admin can purge the archived products."));
        mvc.perform(post("/v1/product-purges").principal(principal)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only an admin can purge the archived products."));
    }
}
