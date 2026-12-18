package com.mafoaka.store.repository.implementation;

import com.mafoaka.store.model.product.ProductImage;
import com.mafoaka.store.repository.ProductImageRepository;
import com.mafoaka.store.repository.jpa.JpaProductImageRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class ProductImageRepositoryImpl implements ProductImageRepository {
    private final JpaProductImageRepository jpa;

    ProductImageRepositoryImpl(JpaProductImageRepository jpa) { this.jpa = jpa; }

    @Override public Optional<ProductImage> findById(UUID id) { return jpa.findById(id); }

    @Override public List<ProductImage> findByProductId(UUID productId) { return jpa.findByProductIdOrderByPositionAsc(productId); }

    @Override public ProductImage save(ProductImage image) { return jpa.save(image); }

    @Override public void delete(ProductImage image) { jpa.delete(image); }

    @Override public void deleteByProductId(UUID productId) { jpa.deleteByProductId(productId); }
}
