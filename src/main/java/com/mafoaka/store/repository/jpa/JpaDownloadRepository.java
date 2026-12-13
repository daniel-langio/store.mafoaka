package com.mafoaka.store.repository.jpa;

import com.mafoaka.store.model.order.Download;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface JpaDownloadRepository extends JpaRepository<Download, UUID> {
    Optional<Download> findByToken(String token);

    List<Download> findByOrderId(UUID orderId);

    Page<Download> findByOrderId(UUID orderId, Pageable pageable);

    @Transactional @Modifying @Query("update Download d set d.used = true where d.token = ?1 and d.used = false and d.expiresAt > ?2")
    int consume(String token, Instant now);
}
