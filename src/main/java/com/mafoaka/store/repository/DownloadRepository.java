package com.mafoaka.store.repository;

import com.mafoaka.store.model.order.Download;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DownloadRepository {
    Optional<Download> findByToken(String token);

    List<Download> findByOrderId(UUID orderId);

    /** A page of the downloads of an order; page starts at 1. */
    List<Download> findPageByOrderId(UUID orderId, int page, int pageSize);

    Download save(Download download);

    /** Single-use gate: true when this caller won the download. */
    boolean consume(String token, Instant now);
}
