package com.mafoaka.store.repository.jpa;

import com.mafoaka.store.model.product.Product;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface JpaProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {
    List<Product> findByCategoryIgnoreCase(String category);

    List<Product> findByDigitalTrue();

    List<Product> findByOwnerIdOrderByIdDesc(UUID ownerId);

    List<Product> findByArchivedAtBefore(Instant cutoff);

    Optional<Product> findByOwnerIdAndSlug(UUID ownerId, String slug);

    boolean existsByOwnerIdAndSlug(UUID ownerId, String slug);
}
