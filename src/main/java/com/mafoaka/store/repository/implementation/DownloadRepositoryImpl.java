package com.mafoaka.store.repository.implementation;

import com.mafoaka.store.model.order.Download;
import com.mafoaka.store.repository.DownloadRepository;
import com.mafoaka.store.repository.jpa.JpaDownloadRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
class DownloadRepositoryImpl implements DownloadRepository {
    private static final int MAX_PAGE_SIZE = 500;
    private final JpaDownloadRepository jpa;

    DownloadRepositoryImpl(JpaDownloadRepository jpa) { this.jpa = jpa; }

    @Override public Optional<Download> findByToken(String token) { return jpa.findByToken(token); }

    @Override public List<Download> findByOrderId(UUID orderId) { return jpa.findByOrderId(orderId); }

    @Override public List<Download> findPageByOrderId(UUID orderId, int page, int pageSize) {
        return jpa.findByOrderId(orderId, PageRequest.of(page - 1, Math.min(pageSize, MAX_PAGE_SIZE), Sort.by("id"))).getContent();
    }

    @Override public Download save(Download download) { return jpa.save(download); }

    @Override public boolean consume(String token, Instant now) { return jpa.consume(token, now) == 1; }
}
