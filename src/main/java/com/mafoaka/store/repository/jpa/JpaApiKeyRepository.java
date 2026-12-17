package com.mafoaka.store.repository.jpa;

import com.mafoaka.store.model.apikey.ApiKey;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaApiKeyRepository extends JpaRepository<ApiKey, UUID> {
    Optional<ApiKey> findByHash(String hash);

    Page<ApiKey> findByUserId(UUID userId, Pageable pageable);
}
