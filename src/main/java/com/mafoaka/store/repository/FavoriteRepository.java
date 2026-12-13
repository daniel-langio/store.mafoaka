package com.mafoaka.store.repository;

import com.mafoaka.store.model.Favorite;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FavoriteRepository {
    List<Favorite> findByUserId(UUID userId);

    /** A page of favorites; page starts at 1. */
    List<Favorite> findPageByUserId(UUID userId, int page, int pageSize);

    Optional<Favorite> findByUserIdAndProductId(UUID userId, UUID productId);

    Favorite save(Favorite favorite);

    void delete(Favorite favorite);

    void deleteByProductId(UUID productId);
}
