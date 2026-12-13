package com.mafoaka.store.service;

import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.Favorite;
import com.mafoaka.store.repository.FavoriteRepository;
import com.mafoaka.store.repository.ProductRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class FavoriteService {
    private final FavoriteRepository favorites;

    private final ProductRepository products;

    FavoriteService(FavoriteRepository favorites, ProductRepository products) { this.favorites = favorites; this.products = products; }

    public Set<UUID> productIds(UUID userId) {
        return favorites.findByUserId(userId).stream().map(Favorite::productId).collect(Collectors.toSet());
    }

    public List<Favorite> list(UUID userId, int page, int pageSize) { return favorites.findPageByUserId(userId, page, pageSize); }

    /** The favorite of the product, created when missing. */
    public Favorite add(UUID userId, UUID productId) {
        if (!products.existsById(productId)) throw new NotFoundException("Product " + productId + " does not exist.");
        return favorites.findByUserIdAndProductId(userId, productId)
                .orElseGet(() -> favorites.save(Favorite.builder().userId(userId).productId(productId).build()));
    }

    /** The removed favorite. */
    public Favorite remove(UUID userId, UUID productId) {
        Favorite favorite = favorites.findByUserIdAndProductId(userId, productId)
                .orElseThrow(() -> new NotFoundException("Product " + productId + " is not in the favorites."));
        favorites.delete(favorite);
        return favorite;
    }

    /** Adds the favorite or removes it; true when the product is a favorite afterwards. */
    public boolean toggle(UUID userId, UUID productId) {
        var existing = favorites.findByUserIdAndProductId(userId, productId);
        existing.ifPresentOrElse(favorites::delete, () -> favorites.save(Favorite.builder().userId(userId).productId(productId).build()));
        return existing.isEmpty();
    }
}
