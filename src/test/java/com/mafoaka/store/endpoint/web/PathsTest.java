package com.mafoaka.store.endpoint.web;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.user.UserService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PathsTest {
    private final UserService users = mock(UserService.class);
    private final Paths paths = new Paths(users, "https://store.test");

    @Test void aProductLivesUnderItsSellerAndTheHandleIsLookedUpOnce() {
        UUID ownerId = randomUUID();
        when(users.findById(ownerId)).thenReturn(Optional.of(AppUser.builder().id(ownerId).handle("mafoaka").build()));
        Product product = Product.builder().ownerId(ownerId).slug("zine").build();
        assertEquals("/u/mafoaka/zine", paths.product(product));
        assertEquals("/u/mafoaka", paths.user(ownerId));
        verify(users, times(1)).findById(ownerId);
        assertEquals("https://store.test/u/mafoaka", paths.absolute("/u/mafoaka"));
    }

    @Test void theTemplatesGetThePathsAsAModelAttribute() {
        assertSame(paths, new PathsAdvice(paths).paths());
    }
}
