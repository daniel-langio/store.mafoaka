package com.mafoaka.store.service.apikey;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.apikey.ApiKey;
import com.mafoaka.store.model.apikey.CreatedApiKey;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.model.user.Role;
import com.mafoaka.store.repository.ApiKeyRepository;
import com.mafoaka.store.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ApiKeyServiceTest {
    private final ApiKeyRepository keys = mock(ApiKeyRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final ApiKeyHasher hasher = new ApiKeyHasher();
    private final ApiKeyService service = new ApiKeyService(keys, users, hasher);

    private ApiKey saved() {
        ArgumentCaptor<ApiKey> saved = ArgumentCaptor.forClass(ApiKey.class);
        verify(keys).save(saved.capture());
        return saved.getValue();
    }

    @Test void theHasherGivesTheSha256InHexadecimal() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hasher.hash("abc"));
    }

    @Test void aCreatedKeyIsRandomShownOnceAndStoredOnlyAsAHash() {
        UUID userId = randomUUID();
        when(keys.save(any(ApiKey.class))).thenAnswer(call -> call.getArgument(0));
        CreatedApiKey first = service.create(userId, "importer"), second = service.create(userId, "importer");
        assertNotEquals(first.key(), second.key());
        assertEquals(43, first.key().length());
        ArgumentCaptor<ApiKey> stored = ArgumentCaptor.forClass(ApiKey.class);
        verify(keys, times(2)).save(stored.capture());
        ApiKey apiKey = stored.getAllValues().get(0);
        assertEquals(userId, apiKey.userId());
        assertEquals("importer", apiKey.name());
        assertEquals(hasher.hash(first.key()), apiKey.hash());
        assertNotEquals(first.key(), apiKey.hash());
        assertEquals(first.key().substring(0, 4) + "…" + first.key().substring(39), apiKey.hint());
        assertFalse(apiKey.revoked());
    }

    @Test void anOperatorKeyIsStoredHashedOnceAndASecondRegistrationChangesNothing() {
        UUID userId = randomUUID();
        when(keys.findByHash(hasher.hash("house-secret-key"))).thenReturn(Optional.empty());
        when(keys.save(any(ApiKey.class))).thenAnswer(call -> call.getArgument(0));
        ApiKey registered = service.register(userId, "house", "house-secret-key");
        assertEquals(hasher.hash("house-secret-key"), registered.hash());
        assertEquals("hous…-key", registered.hint());
        when(keys.findByHash(hasher.hash("house-secret-key"))).thenReturn(Optional.of(registered));
        assertSame(registered, service.register(userId, "house", "house-secret-key"));
        verify(keys, times(1)).save(any(ApiKey.class));
        assertEquals("…", service.register(userId, "short", "abc").hint());
    }

    @Test void listsAPageOfTheKeysOfAUser() {
        UUID userId = randomUUID();
        List<ApiKey> page = List.of(ApiKey.builder().build());
        when(keys.findPageByUserId(userId, 2, 5)).thenReturn(page);
        assertSame(page, service.list(userId, 2, 5));
    }

    @Test void theOwnerRevokesTheirKeyWhichStaysOnRecord() {
        UUID userId = randomUUID();
        ApiKey key = ApiKey.builder().id(randomUUID()).userId(userId).build();
        when(keys.findById(key.id())).thenReturn(Optional.of(key));
        when(keys.save(any(ApiKey.class))).thenAnswer(call -> call.getArgument(0));
        ApiKey revoked = service.revoke(key.id(), AppUser.builder().id(userId).build());
        assertTrue(revoked.revoked());
        assertEquals(key.id(), saved().id());
    }

    @Test void anAdminRevokesAnyKeyAndARevokedKeyIsReturnedUnchanged() {
        ApiKey key = ApiKey.builder().id(randomUUID()).userId(randomUUID()).build();
        when(keys.findById(key.id())).thenReturn(Optional.of(key));
        when(keys.save(any(ApiKey.class))).thenAnswer(call -> call.getArgument(0));
        ApiKey revoked = service.revoke(key.id(), AppUser.builder().id(randomUUID()).role(Role.ADMIN).build());
        assertTrue(revoked.revoked());
        when(keys.findById(key.id())).thenReturn(Optional.of(revoked));
        assertSame(revoked, service.revoke(key.id(), AppUser.builder().id(randomUUID()).role(Role.ADMIN).build()));
        verify(keys, times(1)).save(any(ApiKey.class));
    }

    @Test void nobodyElseRevokesAKeyAndAMissingKeyIsNotFound() {
        ApiKey key = ApiKey.builder().id(randomUUID()).userId(randomUUID()).build();
        when(keys.findById(key.id())).thenReturn(Optional.of(key));
        assertEquals("Only the owner of the key or an admin can revoke it.",
                assertThrows(ForbiddenException.class, () -> service.revoke(key.id(), AppUser.builder().id(randomUUID()).build())).getMessage());
        UUID missing = randomUUID();
        when(keys.findById(missing)).thenReturn(Optional.empty());
        assertEquals("API key " + missing + " does not exist.", assertThrows(NotFoundException.class, () -> service.revoke(missing, AppUser.builder().id(randomUUID()).build())).getMessage());
        verify(keys, never()).save(any(ApiKey.class));
    }

    @Test void aKeyAuthenticatesItsUserUnlessItIsRevokedOrUnknown() {
        AppUser user = AppUser.builder().id(randomUUID()).role(Role.ADMIN).build();
        ApiKey key = ApiKey.builder().userId(user.id()).hash(hasher.hash("good-key")).build();
        when(keys.findByHash(hasher.hash("good-key"))).thenReturn(Optional.of(key));
        when(users.findById(user.id())).thenReturn(Optional.of(user));
        assertEquals(Optional.of(user), service.authenticate("good-key"));
        when(keys.findByHash(hasher.hash("revoked-key"))).thenReturn(Optional.of(key.toBuilder().revokedAt(java.time.Instant.now()).build()));
        assertEquals(Optional.empty(), service.authenticate("revoked-key"));
        when(keys.findByHash(hasher.hash("unknown-key"))).thenReturn(Optional.empty());
        assertEquals(Optional.empty(), service.authenticate("unknown-key"));
    }
}
