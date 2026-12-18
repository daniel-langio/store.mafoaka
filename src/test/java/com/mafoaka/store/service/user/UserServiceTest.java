package com.mafoaka.store.service.user;

import com.mafoaka.store.service.slug.Slugs;
import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.mafoaka.store.exception.ConflictException;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.model.user.Role;
import com.mafoaka.store.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

class UserServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final UserService service = new UserService(users, encoder, new Slugs());

    @Test void registersANormalizedUserWithAnEncodedPassword() {
        when(encoder.encode("secret123")).thenReturn("hash");
        when(users.save(any(AppUser.class))).thenAnswer(i -> i.getArgument(0));
        AppUser saved = service.register("  Hery@Example.COM ", " Hery ", "secret123", Role.USER);
        assertEquals("hery@example.com", saved.email());
        assertEquals("Hery", saved.displayName());
        assertEquals("hery", saved.handle());
        assertEquals("hash", saved.passwordHash());
        assertEquals(Role.USER, saved.role());
    }

    @Test void refusesAnEmailAlreadyRegistered() {
        when(users.existsByEmail("a@b.c")).thenReturn(true);
        assertEquals("That email is already registered.", assertThrows(ConflictException.class, () -> service.register("A@b.c", "A", "secret123", Role.USER)).getMessage());
        verify(users, never()).save(any());
    }

    @Test void findsUsersByIdAndEmail() {
        AppUser user = AppUser.builder().email("a@b.c").build();
        UUIDs ids = new UUIDs();
        when(users.findById(ids.id)).thenReturn(Optional.of(user));
        when(users.findByEmail("a@b.c")).thenReturn(Optional.of(user));
        assertEquals(Optional.of(user), service.findById(ids.id));
        assertEquals(Optional.of(user), service.findByEmail("a@b.c"));
    }

    private static class UUIDs { final java.util.UUID id = randomUUID(); }

    @Test void returnsTheExistingHouseAccountOrCreatesIt() {
        AppUser house = AppUser.builder().email("house@mafoaka.store").build();
        when(users.findByEmail("house@mafoaka.store")).thenReturn(Optional.of(house));
        assertSame(house, service.house());
        when(users.findByEmail("house@mafoaka.store")).thenReturn(Optional.empty());
        when(encoder.encode(any())).thenReturn("hash");
        when(users.save(any(AppUser.class))).thenAnswer(i -> i.getArgument(0));
        assertEquals("MAFOAKA", service.house().displayName());
    }

    @Test void bootstrapsAnAdminOnlyOnce() {
        when(encoder.encode("pw")).thenReturn("hash");
        service.bootstrapAdmin("Admin@X.io", "pw");
        ArgumentCaptor<AppUser> saved = ArgumentCaptor.forClass(AppUser.class);
        verify(users).save(saved.capture());
        assertEquals("admin@x.io", saved.getValue().email());
        assertEquals(Role.ADMIN, saved.getValue().role());
        assertEquals("admin-2", saved.getValue().handle());
        when(users.existsByEmail("admin@x.io")).thenReturn(true);
        service.bootstrapAdmin("admin@x.io", "pw");
        verify(users, times(1)).save(any());
    }

    @Test void loadsUserDetailsForTheLogin() {
        when(users.findByEmail("a@b.c")).thenReturn(Optional.of(AppUser.builder().email("a@b.c").passwordHash("hash").role(Role.ADMIN).build()));
        var details = service.loadUserByUsername("A@b.c");
        assertEquals("a@b.c", details.getUsername());
        assertEquals("hash", details.getPassword());
        assertEquals("ROLE_ADMIN", details.getAuthorities().iterator().next().getAuthority());
        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername(null));
    }

    @Test void aTakenHandleGetsTheNextNumberAndUsersWithoutHandleGetOne() {
        when(users.existsByHandle("hery")).thenReturn(true);
        when(users.save(any(AppUser.class))).thenAnswer(i -> i.getArgument(0));
        assertEquals("hery-2", service.register("b@c.d", "Héry", "secret123", Role.USER).handle());
        AppUser old = AppUser.builder().id(randomUUID()).displayName("Zed").build();
        when(users.findByHandleIsNull()).thenReturn(java.util.List.of(old));
        service.fillMissingHandles();
        ArgumentCaptor<AppUser> saved = ArgumentCaptor.forClass(AppUser.class);
        verify(users, times(2)).save(saved.capture());
        assertEquals("zed", saved.getValue().handle());
        assertEquals(old.id(), saved.getValue().id());
    }

    @Test void findsAUserByHandle() {
        AppUser user = AppUser.builder().id(randomUUID()).handle("zed").build();
        when(users.findByHandle("zed")).thenReturn(Optional.of(user));
        assertEquals(Optional.of(user), service.findByHandle("zed"));
    }
}
