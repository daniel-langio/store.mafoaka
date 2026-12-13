package com.mafoaka.store.repository.implementation;

import com.mafoaka.store.model.Favorite;
import com.mafoaka.store.repository.FavoriteRepository;
import com.mafoaka.store.repository.jpa.JpaFavoriteRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
class FavoriteRepositoryImpl implements FavoriteRepository {
    private static final int MAX_PAGE_SIZE = 500;
    private final JpaFavoriteRepository jpa;

    FavoriteRepositoryImpl(JpaFavoriteRepository jpa) { this.jpa = jpa; }

    @Override public List<Favorite> findByUserId(UUID userId) { return jpa.findByUserId(userId); }

    @Override public List<Favorite> findPageByUserId(UUID userId, int page, int pageSize) {
        return jpa.findByUserId(userId, PageRequest.of(page - 1, Math.min(pageSize, MAX_PAGE_SIZE), Sort.by("id"))).getContent();
    }

    @Override public Optional<Favorite> findByUserIdAndProductId(UUID userId, UUID productId) { return jpa.findByUserIdAndProductId(userId, productId); }

    @Override public Favorite save(Favorite favorite) { return jpa.save(favorite); }

    @Override public void delete(Favorite favorite) { jpa.delete(favorite); }

    @Override public void deleteByProductId(UUID productId) { jpa.deleteByProductId(productId); }
}
