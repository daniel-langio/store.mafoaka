package com.mafoaka.store.endpoint;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.mafoaka.store.exception.UnauthorizedException;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.user.UserService;
import java.security.Principal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

class EndpointHelpersTest {
    private final UserService users = mock(UserService.class);
    private final CurrentUser currentUser = new CurrentUser(users);

    @Test void findsTheUserBehindThePrincipal() {
        AppUser user = AppUser.builder().email("a@b.c").build();
        Principal principal = () -> "a@b.c";
        when(users.findByEmail("a@b.c")).thenReturn(Optional.of(user));
        assertEquals(Optional.of(user), currentUser.find(principal));
        assertSame(user, currentUser.require(principal));
        assertEquals(Optional.empty(), currentUser.find(null));
    }

    @Test void requireFailsWithUnauthorizedForAGuest() {
        assertThrows(UnauthorizedException.class, () -> currentUser.require(null));
    }

    @Test void keepsOneGuestCartPerSession() {
        var session = new MockHttpSession();
        var sessionCart = new SessionCart();
        assertSame(sessionCart.of(session), sessionCart.of(session));
    }
}
