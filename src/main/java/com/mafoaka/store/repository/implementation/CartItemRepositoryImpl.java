package com.mafoaka.store.repository.implementation;

import com.mafoaka.store.model.cart.CartItem;
import com.mafoaka.store.repository.CartItemRepository;
import com.mafoaka.store.repository.jpa.JpaCartItemRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class CartItemRepositoryImpl implements CartItemRepository {
    private final JpaCartItemRepository jpa;

    CartItemRepositoryImpl(JpaCartItemRepository jpa) { this.jpa = jpa; }

    @Override public List<CartItem> findByUserId(UUID userId) { return jpa.findByUserId(userId); }

    @Override public Optional<CartItem> findByUserIdAndProductId(UUID userId, UUID productId) { return jpa.findByUserIdAndProductId(userId, productId); }

    @Override public CartItem save(CartItem item) { return jpa.save(item); }

    @Override public void deleteByUserId(UUID userId) { jpa.deleteByUserId(userId); }

    @Override public void deleteByUserIdAndProductId(UUID userId, UUID productId) { jpa.deleteByUserIdAndProductId(userId, productId); }

    @Override public void deleteByProductId(UUID productId) { jpa.deleteByProductId(productId); }
}
