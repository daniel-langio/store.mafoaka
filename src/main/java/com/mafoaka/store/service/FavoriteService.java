package com.mafoaka.store.service;

import com.mafoaka.store.model.Favorite;
import com.mafoaka.store.repository.FavoriteRepository;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class FavoriteService {
    private final FavoriteRepository favorites;

    FavoriteService(FavoriteRepository favorites) { this.favorites = favorites; }

    public Set<UUID> productIds(UUID userId) {
        return favorites.findByUserId(userId).stream().map(Favorite::productId).collect(Collectors.toSet());
    }

    /** Adds the favorite or removes it; true when the product is a favorite afterwards. */
    public boolean toggle(UUID userId, UUID productId) {
        var existing = favorites.findByUserIdAndProductId(userId, productId);
        existing.ifPresentOrElse(favorites::delete, () -> favorites.save(Favorite.builder().userId(userId).productId(productId).build()));
        return existing.isEmpty();
    }
}
