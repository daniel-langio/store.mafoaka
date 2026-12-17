package com.mafoaka.store.service.apikey;

import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.apikey.ApiKey;
import com.mafoaka.store.model.apikey.CreatedApiKey;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.repository.ApiKeyRepository;
import com.mafoaka.store.repository.UserRepository;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ApiKeyService {
    private static final int KEY_BYTES = 32;
    private final ApiKeyRepository keys;
    private final UserRepository users;
    private final ApiKeyHasher hasher;
    private final SecureRandom random = new SecureRandom();

    ApiKeyService(ApiKeyRepository keys, UserRepository users, ApiKeyHasher hasher) { this.keys = keys; this.users = users; this.hasher = hasher; }

    /** A new random key for the user: its value is in the result and nowhere else. */
    public CreatedApiKey create(UUID userId, String name) {
        byte[] bytes = new byte[KEY_BYTES];
        random.nextBytes(bytes);
        String key = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        return new CreatedApiKey(store(userId, name, key), key);
    }

    /** The key given by the operator, stored hashed for the user; nothing happens when it is already stored. */
    public ApiKey register(UUID userId, String name, String key) {
        return keys.findByHash(hasher.hash(key)).orElseGet(() -> store(userId, name, key));
    }

    private ApiKey store(UUID userId, String name, String key) {
        return keys.save(ApiKey.builder().userId(userId).name(name).hash(hasher.hash(key)).hint(hint(key)).createdAt(Instant.now()).build());
    }

    private String hint(String key) { return key.length() <= 8 ? "…" : key.substring(0, 4) + "…" + key.substring(key.length() - 4); }

    public List<ApiKey> list(UUID userId, int page, int pageSize) { return keys.findPageByUserId(userId, page, pageSize); }

    /** Revokes the key, which stays on record; the owner of the key or an admin may. Revoking a revoked key returns it unchanged. */
    public ApiKey revoke(UUID keyId, AppUser actor) {
        ApiKey key = keys.findById(keyId).orElseThrow(() -> new NotFoundException("API key " + keyId + " does not exist."));
        if (!(actor.admin() || actor.id().equals(key.userId()))) throw new ForbiddenException("Only the owner of the key or an admin can revoke it.");
        return key.revoked() ? key : keys.save(key.toBuilder().revokedAt(Instant.now()).build());
    }

    /** The user behind a key that exists and is not revoked. */
    public Optional<AppUser> authenticate(String key) {
        return keys.findByHash(hasher.hash(key)).filter(apiKey -> !apiKey.revoked()).flatMap(apiKey -> users.findById(apiKey.userId()));
    }
}
