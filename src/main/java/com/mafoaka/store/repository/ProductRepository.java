package com.mafoaka.store.repository;

import com.mafoaka.store.model.product.Product;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository {
    Optional<Product> findById(UUID id);

    boolean existsById(UUID id);

    List<Product> findAll();

    List<Product> findAllById(Collection<UUID> ids);

    /** A page of products ordered by name, filtered by the fields that are set; text matches the name or the category, ignoring case; unlisted products only when asked; page starts at 1. */
    List<Product> findPage(String category, boolean digitalOnly, UUID ownerId, String text, boolean includeUnlisted, int page, int pageSize);

    List<Product> findByCategory(String category);

    List<Product> findDigital();

    List<Product> findByOwnerId(UUID ownerId);

    List<Product> findByOwnerIdAndNameOrCategoryContaining(UUID ownerId, String text);

    /** The products archived before the moment. */
    List<Product> findByArchivedAtBefore(Instant cutoff);

    Optional<Product> findByOwnerIdAndSlug(UUID ownerId, String slug);

    boolean existsByOwnerIdAndSlug(UUID ownerId, String slug);

    Product save(Product product);

    void delete(Product product);
}
