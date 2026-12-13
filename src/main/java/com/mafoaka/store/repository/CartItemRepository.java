package com.mafoaka.store.repository;

import com.mafoaka.store.model.cart.CartItem;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CartItemRepository {
    List<CartItem> findByUserId(UUID userId);

    Optional<CartItem> findByUserIdAndProductId(UUID userId, UUID productId);

    CartItem save(CartItem item);

    void deleteByUserId(UUID userId);

    void deleteByUserIdAndProductId(UUID userId, UUID productId);

    void deleteByProductId(UUID productId);
}
