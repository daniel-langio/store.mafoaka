package com.mafoaka.store.repository;

import com.mafoaka.store.model.apikey.ApiKey;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApiKeyRepository {
    Optional<ApiKey> findById(UUID id);

    Optional<ApiKey> findByHash(String hash);

    /** A page of the user's keys, newest first; page starts at 1. */
    List<ApiKey> findPageByUserId(UUID userId, int page, int pageSize);

    ApiKey save(ApiKey apiKey);
}
