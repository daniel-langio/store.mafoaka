package com.mafoaka.store.repository.jpa;

import com.mafoaka.store.model.cart.CartItem;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface JpaCartItemRepository extends JpaRepository<CartItem, UUID> {
    List<CartItem> findByUserId(UUID userId);

    Optional<CartItem> findByUserIdAndProductId(UUID userId, UUID productId);

    @Transactional @Modifying @Query("delete from CartItem c where c.userId = ?1")
    void deleteByUserId(UUID userId);

    @Transactional @Modifying @Query("delete from CartItem c where c.userId = ?1 and c.productId = ?2")
    void deleteByUserIdAndProductId(UUID userId, UUID productId);

    @Transactional @Modifying @Query("delete from CartItem c where c.productId = ?1")
    void deleteByProductId(UUID productId);
}
