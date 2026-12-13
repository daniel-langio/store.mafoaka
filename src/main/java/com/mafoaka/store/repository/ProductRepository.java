package com.mafoaka.store.repository;

import com.mafoaka.store.model.product.Product;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository {
    Optional<Product> findById(UUID id);

    boolean existsById(UUID id);

    List<Product> findAll();

    List<Product> findAllById(Collection<UUID> ids);

    List<Product> findByCategory(String category);

    List<Product> findDigital();

    List<Product> findByOwnerId(UUID ownerId);

    Product save(Product product);

    void delete(Product product);
}
