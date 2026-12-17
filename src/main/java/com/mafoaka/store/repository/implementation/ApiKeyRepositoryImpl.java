package com.mafoaka.store.repository.implementation;

import com.mafoaka.store.model.apikey.ApiKey;
import com.mafoaka.store.repository.ApiKeyRepository;
import com.mafoaka.store.repository.jpa.JpaApiKeyRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
class ApiKeyRepositoryImpl implements ApiKeyRepository {
    private static final int MAX_PAGE_SIZE = 500;
    private final JpaApiKeyRepository jpa;

    ApiKeyRepositoryImpl(JpaApiKeyRepository jpa) { this.jpa = jpa; }

    @Override public Optional<ApiKey> findById(UUID id) { return jpa.findById(id); }

    @Override public Optional<ApiKey> findByHash(String hash) { return jpa.findByHash(hash); }

    @Override public List<ApiKey> findPageByUserId(UUID userId, int page, int pageSize) {
        return jpa.findByUserId(userId, PageRequest.of(page - 1, Math.min(pageSize, MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id")))).getContent();
    }

    @Override public ApiKey save(ApiKey apiKey) { return jpa.save(apiKey); }
}
