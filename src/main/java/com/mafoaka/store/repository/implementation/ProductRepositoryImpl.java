package com.mafoaka.store.repository.implementation;

import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.repository.ProductRepository;
import com.mafoaka.store.repository.jpa.JpaProductRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class ProductRepositoryImpl implements ProductRepository {
    private final JpaProductRepository jpa;

    ProductRepositoryImpl(JpaProductRepository jpa) { this.jpa = jpa; }

    @Override public Optional<Product> findById(UUID id) { return jpa.findById(id); }

    @Override public boolean existsById(UUID id) { return jpa.existsById(id); }

    @Override public List<Product> findAll() { return jpa.findAll(); }

    @Override public List<Product> findAllById(Collection<UUID> ids) { return jpa.findAllById(ids); }

    @Override public List<Product> findByCategory(String category) { return jpa.findByCategoryIgnoreCase(category); }

    @Override public List<Product> findDigital() { return jpa.findByDigitalTrue(); }

    @Override public List<Product> findByOwnerId(UUID ownerId) { return jpa.findByOwnerIdOrderByIdDesc(ownerId); }

    @Override public Product save(Product product) { return jpa.save(product); }

    @Override public void delete(Product product) { jpa.delete(product); }
}
