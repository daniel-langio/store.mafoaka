package com.mafoaka.store.repository.implementation;

import com.mafoaka.store.model.product.Criterion;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.repository.ProductRepository;
import com.mafoaka.store.repository.jpa.JpaProductRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

@Repository
class ProductRepositoryImpl implements ProductRepository {
    private static final int MAX_PAGE_SIZE = 500;
    private final JpaProductRepository jpa;

    ProductRepositoryImpl(JpaProductRepository jpa) { this.jpa = jpa; }

    @Override public Optional<Product> findById(UUID id) { return jpa.findById(id); }

    @Override public boolean existsById(UUID id) { return jpa.existsById(id); }

    @Override public List<Product> findAll() { return jpa.findAll(); }

    @Override public List<Product> findAllById(Collection<UUID> ids) { return jpa.findAllById(ids); }

    @Override
    public List<Product> findPage(List<Criterion> criteria, String text, boolean includeUnlisted, int page, int pageSize) {
        Specification<Product> matching = (root, query, builder) -> builder.conjunction();
        for (List<Criterion> alternatives : criteria.stream().filter(criterion -> !criterion.exclude()).collect(Collectors.groupingBy(Criterion::attribute)).values())
            matching = matching.and(Specification.anyOf(alternatives.stream().map(this::equalTo).toList()));
        for (Criterion excluded : criteria.stream().filter(Criterion::exclude).toList()) matching = matching.and(Specification.not(equalTo(excluded)));
        if (text != null) matching = matching.and(nameOrCategoryContaining(text));
        if (!includeUnlisted) matching = matching.and((root, query, builder) -> builder.isTrue(root.get("listed")));
        return jpa.findAll(matching, PageRequest.of(page - 1, Math.min(pageSize, MAX_PAGE_SIZE), Sort.by("name", "id"))).getContent();
    }

    @Override public List<Product> findByCategory(String category) { return jpa.findByCategoryIgnoreCase(category); }

    @Override public List<Product> findDigital() { return jpa.findByDigitalTrue(); }

    @Override public List<Product> findByOwnerId(UUID ownerId) { return jpa.findByOwnerIdOrderByIdDesc(ownerId); }

    @Override
    public List<Product> findByOwnerIdAndNameOrCategoryContaining(UUID ownerId, String text) {
        Specification<Product> ownedBy = (root, query, builder) -> builder.equal(root.get("ownerId"), ownerId);
        return jpa.findAll(ownedBy.and(nameOrCategoryContaining(text)), Sort.by(Sort.Direction.DESC, "id"));
    }

    private Specification<Product> equalTo(Criterion criterion) {
        String value = criterion.value();
        return switch (criterion.attribute()) {
            case CATEGORY -> (root, query, builder) -> builder.equal(builder.lower(root.get("category")), value.toLowerCase());
            case COLOR -> (root, query, builder) -> builder.equal(builder.lower(root.get("color")), value.toLowerCase());
            case DIGITAL -> (root, query, builder) -> builder.equal(root.get("digital"), Boolean.parseBoolean(value));
            case SELLER -> (root, query, builder) -> builder.equal(root.get("ownerId"), UUID.fromString(value));
        };
    }

    private Specification<Product> nameOrCategoryContaining(String text) {
        String pattern = "%" + text.toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return (root, query, builder) -> builder.or(builder.like(builder.lower(root.get("name")), pattern, '\\'), builder.like(builder.lower(root.get("category")), pattern, '\\'));
    }

    @Override public List<Product> findByArchivedAtBefore(Instant cutoff) { return jpa.findByArchivedAtBefore(cutoff); }

    @Override public Optional<Product> findByOwnerIdAndSlug(UUID ownerId, String slug) { return jpa.findByOwnerIdAndSlug(ownerId, slug); }

    @Override public boolean existsByOwnerIdAndSlug(UUID ownerId, String slug) { return jpa.existsByOwnerIdAndSlug(ownerId, slug); }

    @Override public Product save(Product product) { return jpa.save(product); }

    @Override public void delete(Product product) { jpa.delete(product); }
}
