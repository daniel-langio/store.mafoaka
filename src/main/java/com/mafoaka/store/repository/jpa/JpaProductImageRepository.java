package com.mafoaka.store.repository.jpa;

import com.mafoaka.store.model.product.ProductImage;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface JpaProductImageRepository extends JpaRepository<ProductImage, UUID> {
    List<ProductImage> findByProductIdOrderByPositionAsc(UUID productId);

    @Transactional @Modifying @Query("delete from ProductImage i where i.productId = ?1")
    void deleteByProductId(UUID productId);
}
