package com.mafoaka.store.repository;

import com.mafoaka.store.model.product.ProductImage;
import java.util.List;
import java.util.UUID;

public interface ProductImageRepository {
    List<ProductImage> findByProductId(UUID productId);

    ProductImage save(ProductImage image);

    void deleteByProductId(UUID productId);
}
