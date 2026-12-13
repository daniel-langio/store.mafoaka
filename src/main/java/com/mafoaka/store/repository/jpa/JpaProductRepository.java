package com.mafoaka.store.repository.jpa;

import com.mafoaka.store.model.product.Product;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaProductRepository extends JpaRepository<Product, UUID> {
    List<Product> findByCategoryIgnoreCase(String category);

    List<Product> findByDigitalTrue();

    List<Product> findByOwnerIdOrderByIdDesc(UUID ownerId);
}
