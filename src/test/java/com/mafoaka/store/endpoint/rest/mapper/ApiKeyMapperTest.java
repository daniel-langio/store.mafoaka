package com.mafoaka.store.endpoint.rest.mapper;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mafoaka.store.endpoint.rest.model.apikey.ApiKey;
import com.mafoaka.store.endpoint.rest.model.apikey.CreatedApiKey;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ApiKeyMapperTest {
    private final ApiKeyMapper mapper = new ApiKeyMapper();

    @Test void aKeyShowsItsHintAndNeverItsHash() {
        UUID id = randomUUID();
        Instant created = Instant.parse("2026-12-17T08:00:00Z"), revoked = Instant.parse("2026-12-18T08:00:00Z");
        var key = com.mafoaka.store.model.apikey.ApiKey.builder().id(id).name("n").hint("abcd…wxyz").hash("h").createdAt(created).revokedAt(revoked).build();
        assertEquals(new ApiKey(id, "n", "abcd…wxyz", created, revoked), mapper.toRest(key));
        assertEquals(new CreatedApiKey(id, "n", "abcd…wxyz", created, "value"), mapper.toRest(new com.mafoaka.store.model.apikey.CreatedApiKey(key, "value")));
    }
}
