package com.mafoaka.store.repository.implementation;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.mafoaka.store.model.product.ProductAttribute;
import com.mafoaka.store.model.product.Criterion;
import com.mafoaka.store.model.Favorite;
import com.mafoaka.store.model.cart.CartItem;
import com.mafoaka.store.model.order.Download;
import com.mafoaka.store.model.order.OrderRecord;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.product.ProductImage;
import com.mafoaka.store.model.site.FeaturedFilter;
import com.mafoaka.store.model.site.SiteSettings;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.repository.jpa.*;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Each adapter delegates to its Spring Data repository. */
class RepositoryImplTest {
    private final UUID id = randomUUID(), other = randomUUID();

    @Test void productsArchivedBeforeAMomentAreFound() {
        var jpa = mock(JpaProductRepository.class);
        Product product = Product.builder().build();
        Instant cutoff = Instant.parse("2026-12-01T00:00:00Z");
        when(jpa.findByArchivedAtBefore(cutoff)).thenReturn(List.of(product));
        assertEquals(List.of(product), new ProductRepositoryImpl(jpa).findByArchivedAtBefore(cutoff));
    }

    @Test void productAdapter() {
        var jpa = mock(JpaProductRepository.class);
        var repo = new ProductRepositoryImpl(jpa);
        Product product = Product.builder().build();
        when(jpa.findById(id)).thenReturn(Optional.of(product));
        when(jpa.existsById(id)).thenReturn(true);
        when(jpa.findAll()).thenReturn(List.of(product));
        when(jpa.findAllById(List.of(id))).thenReturn(List.of(product));
        when(jpa.findByCategoryIgnoreCase("a")).thenReturn(List.of(product));
        when(jpa.findByDigitalTrue()).thenReturn(List.of(product));
        when(jpa.findByOwnerIdOrderByIdDesc(id)).thenReturn(List.of(product));
        when(jpa.save(product)).thenReturn(product);
        assertEquals(Optional.of(product), repo.findById(id));
        assertTrue(repo.existsById(id));
        assertEquals(List.of(product), repo.findAll());
        assertEquals(List.of(product), repo.findAllById(List.of(id)));
        assertEquals(List.of(product), repo.findByCategory("a"));
        assertEquals(List.of(product), repo.findDigital());
        assertEquals(List.of(product), repo.findByOwnerId(id));
        assertSame(product, repo.save(product));
        repo.delete(product);
        verify(jpa).delete(product);
    }

    @Test void productImageAdapter() {
        var jpa = mock(JpaProductImageRepository.class);
        var repo = new ProductImageRepositoryImpl(jpa);
        ProductImage image = ProductImage.builder().build();
        when(jpa.findByProductIdOrderByPositionAsc(id)).thenReturn(List.of(image));
        when(jpa.save(image)).thenReturn(image);
        assertEquals(List.of(image), repo.findByProductId(id));
        assertSame(image, repo.save(image));
        repo.deleteByProductId(id);
        verify(jpa).deleteByProductId(id);
    }

    @Test void favoriteAdapter() {
        var jpa = mock(JpaFavoriteRepository.class);
        var repo = new FavoriteRepositoryImpl(jpa);
        Favorite favorite = Favorite.builder().build();
        when(jpa.findByUserId(id)).thenReturn(List.of(favorite));
        when(jpa.findByUserIdAndProductId(id, other)).thenReturn(Optional.of(favorite));
        when(jpa.save(favorite)).thenReturn(favorite);
        assertEquals(List.of(favorite), repo.findByUserId(id));
        assertEquals(Optional.of(favorite), repo.findByUserIdAndProductId(id, other));
        assertSame(favorite, repo.save(favorite));
        repo.delete(favorite);
        repo.deleteByProductId(id);
        verify(jpa).delete(favorite);
        verify(jpa).deleteByProductId(id);
    }

    @Test void cartItemAdapter() {
        var jpa = mock(JpaCartItemRepository.class);
        var repo = new CartItemRepositoryImpl(jpa);
        CartItem item = CartItem.builder().build();
        when(jpa.findByUserId(id)).thenReturn(List.of(item));
        when(jpa.findByUserIdAndProductId(id, other)).thenReturn(Optional.of(item));
        when(jpa.save(item)).thenReturn(item);
        assertEquals(List.of(item), repo.findByUserId(id));
        assertEquals(Optional.of(item), repo.findByUserIdAndProductId(id, other));
        assertSame(item, repo.save(item));
        repo.deleteByUserId(id);
        repo.deleteByUserIdAndProductId(id, other);
        repo.deleteByProductId(other);
        verify(jpa).deleteByUserId(id);
        verify(jpa).deleteByUserIdAndProductId(id, other);
        verify(jpa).deleteByProductId(other);
    }

    @Test void orderAdapter() {
        var jpa = mock(JpaOrderRepository.class);
        var repo = new OrderRepositoryImpl(jpa);
        OrderRecord order = OrderRecord.builder().build();
        when(jpa.findById(id)).thenReturn(Optional.of(order));
        when(jpa.save(order)).thenReturn(order);
        assertEquals(Optional.of(order), repo.findById(id));
        assertSame(order, repo.save(order));
    }

    @Test void downloadAdapter() {
        var jpa = mock(JpaDownloadRepository.class);
        var repo = new DownloadRepositoryImpl(jpa);
        Download download = Download.builder().build();
        Instant now = Instant.now();
        when(jpa.findByToken("t")).thenReturn(Optional.of(download));
        when(jpa.findByOrderId(id)).thenReturn(List.of(download));
        when(jpa.save(download)).thenReturn(download);
        when(jpa.consume("t", now)).thenReturn(1);
        when(jpa.consume("u", now)).thenReturn(0);
        assertEquals(Optional.of(download), repo.findByToken("t"));
        assertEquals(List.of(download), repo.findByOrderId(id));
        assertSame(download, repo.save(download));
        assertTrue(repo.consume("t", now));
        assertFalse(repo.consume("u", now));
    }

    @Test void siteSettingsAdapterReadsTheSingleRow() {
        var jpa = mock(JpaSiteSettingsRepository.class);
        var repo = new SiteSettingsRepositoryImpl(jpa);
        SiteSettings settings = SiteSettings.builder().build();
        when(jpa.findById(1L)).thenReturn(Optional.of(settings));
        when(jpa.save(settings)).thenReturn(settings);
        assertEquals(Optional.of(settings), repo.find());
        assertSame(settings, repo.save(settings));
    }

    @Test void featuredFilterAdapter() {
        var jpa = mock(JpaFeaturedFilterRepository.class);
        var repo = new FeaturedFilterRepositoryImpl(jpa);
        FeaturedFilter filter = FeaturedFilter.builder().build();
        when(jpa.findAllByOrderByPositionAsc()).thenReturn(List.of(filter));
        when(jpa.count()).thenReturn(4L);
        when(jpa.save(filter)).thenReturn(filter);
        assertEquals(List.of(filter), repo.findAllByPosition());
        assertEquals(4L, repo.count());
        assertSame(filter, repo.save(filter));
    }

    @Test void userAdapter() {
        var jpa = mock(JpaUserRepository.class);
        var repo = new UserRepositoryImpl(jpa);
        AppUser user = AppUser.builder().build();
        when(jpa.findById(id)).thenReturn(Optional.of(user));
        when(jpa.findByEmail("a@b.c")).thenReturn(Optional.of(user));
        when(jpa.existsByEmail("a@b.c")).thenReturn(true);
        when(jpa.save(user)).thenReturn(user);
        assertEquals(Optional.of(user), repo.findById(id));
        assertEquals(Optional.of(user), repo.findByEmail("a@b.c"));
        assertTrue(repo.existsByEmail("a@b.c"));
        assertSame(user, repo.save(user));
    }

    @Test void productPageMatchesTheCriteriaOrderedByName() {
        var jpa = mock(JpaProductRepository.class);
        var repo = new ProductRepositoryImpl(jpa);
        Product product = Product.builder().build();
        when(jpa.findAll(any(org.springframework.data.jpa.domain.Specification.class), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(product)));
        var criteria = List.of(new Criterion(ProductAttribute.CATEGORY, "Home", false), new Criterion(ProductAttribute.CATEGORY, "Toys", false),
                new Criterion(ProductAttribute.DIGITAL, "true", false), new Criterion(ProductAttribute.SELLER, id.toString(), true), new Criterion(ProductAttribute.COLOR, "#89B2C4", true));
        assertEquals(List.of(product), repo.findPage(criteria, "50%_", true, 2, 1000));
        var pageable = org.mockito.ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);
        var specification = org.mockito.ArgumentCaptor.forClass(org.springframework.data.jpa.domain.Specification.class);
        verify(jpa).findAll(specification.capture(), pageable.capture());
        assertEquals(1, pageable.getValue().getPageNumber());
        assertEquals(500, pageable.getValue().getPageSize());
        assertEquals("name: ASC,id: ASC", pageable.getValue().getSort().toString());
        var root = mock(jakarta.persistence.criteria.Root.class);
        var builder = mock(jakarta.persistence.criteria.CriteriaBuilder.class);
        var predicate = mock(jakarta.persistence.criteria.Predicate.class);
        when(builder.conjunction()).thenReturn(predicate);
        when(builder.and(any(jakarta.persistence.criteria.Predicate.class), any(jakarta.persistence.criteria.Predicate.class))).thenReturn(predicate);
        when(builder.or(any(jakarta.persistence.criteria.Predicate.class), any(jakarta.persistence.criteria.Predicate.class))).thenReturn(predicate);
        when(builder.not(any())).thenReturn(predicate);
        when(builder.equal(any(jakarta.persistence.criteria.Expression.class), any(Object.class))).thenReturn(predicate);
        when(builder.lower(any())).thenReturn(mock(jakarta.persistence.criteria.Expression.class));
        when(root.get(any(String.class))).thenReturn(mock(jakarta.persistence.criteria.Path.class));
        specification.getValue().toPredicate(root, mock(jakarta.persistence.criteria.CriteriaQuery.class), builder);
        verify(builder).equal(any(), eq("home"));
        verify(builder).equal(any(), eq("toys"));
        verify(builder).equal(any(), eq(true));
        verify(builder).equal(any(), eq(id));
        verify(builder).equal(any(), eq("#89b2c4"));
        verify(builder, times(2)).not(any());
        verify(builder, times(2)).like(any(), eq("%50\\%\\_%"), eq('\\'));
    }

    @Test void aSellersProductsMatchTheTextOnNameOrCategoryNewestFirst() {
        var jpa = mock(JpaProductRepository.class);
        Product product = Product.builder().build();
        when(jpa.findAll(any(org.springframework.data.jpa.domain.Specification.class), any(org.springframework.data.domain.Sort.class))).thenReturn(List.of(product));
        assertEquals(List.of(product), new ProductRepositoryImpl(jpa).findByOwnerIdAndNameOrCategoryContaining(id, "Zine"));
        var sort = org.mockito.ArgumentCaptor.forClass(org.springframework.data.domain.Sort.class);
        var specification = org.mockito.ArgumentCaptor.forClass(org.springframework.data.jpa.domain.Specification.class);
        verify(jpa).findAll(specification.capture(), sort.capture());
        assertEquals("id: DESC", sort.getValue().toString());
        var root = mock(jakarta.persistence.criteria.Root.class);
        var builder = mock(jakarta.persistence.criteria.CriteriaBuilder.class);
        var predicate = mock(jakarta.persistence.criteria.Predicate.class);
        when(builder.and(any(jakarta.persistence.criteria.Predicate.class), any(jakarta.persistence.criteria.Predicate.class))).thenReturn(predicate);
        when(root.get(any(String.class))).thenReturn(mock(jakarta.persistence.criteria.Path.class));
        specification.getValue().toPredicate(root, mock(jakarta.persistence.criteria.CriteriaQuery.class), builder);
        verify(builder).equal(any(), eq(id));
        verify(builder, times(2)).like(any(), eq("%zine%"), eq('\\'));
    }

    @Test void productPageWithoutFiltersMatchesEverything() {
        var jpa = mock(JpaProductRepository.class);
        when(jpa.findAll(any(org.springframework.data.jpa.domain.Specification.class), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of()));
        assertEquals(List.of(), new ProductRepositoryImpl(jpa).findPage(List.of(), null, true, 1, 20));
    }

    @Test void productPageKeepsOnlyListedProductsUnlessUnlistedOnesAreAsked() {
        var jpa = mock(JpaProductRepository.class);
        when(jpa.findAll(any(org.springframework.data.jpa.domain.Specification.class), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of()));
        new ProductRepositoryImpl(jpa).findPage(List.of(), null, false, 1, 20);
        var specification = org.mockito.ArgumentCaptor.forClass(org.springframework.data.jpa.domain.Specification.class);
        verify(jpa).findAll(specification.capture(), any(org.springframework.data.domain.Pageable.class));
        var root = mock(jakarta.persistence.criteria.Root.class);
        var builder = mock(jakarta.persistence.criteria.CriteriaBuilder.class);
        var predicate = mock(jakarta.persistence.criteria.Predicate.class);
        when(builder.conjunction()).thenReturn(predicate);
        when(builder.and(any(jakarta.persistence.criteria.Predicate.class), any(jakarta.persistence.criteria.Predicate.class))).thenReturn(predicate);
        when(root.get(any(String.class))).thenReturn(mock(jakarta.persistence.criteria.Path.class));
        specification.getValue().toPredicate(root, mock(jakarta.persistence.criteria.CriteriaQuery.class), builder);
        verify(builder).isTrue(any());
        verify(root).get("listed");
    }

    @Test void favoritePageIsBoundedAndOrderedById() {
        var jpa = mock(JpaFavoriteRepository.class);
        Favorite favorite = Favorite.builder().build();
        when(jpa.findByUserId(eq(id), any(org.springframework.data.domain.Pageable.class))).thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(favorite)));
        assertEquals(List.of(favorite), new FavoriteRepositoryImpl(jpa).findPageByUserId(id, 3, 1000));
        var pageable = org.mockito.ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);
        verify(jpa).findByUserId(eq(id), pageable.capture());
        assertEquals(2, pageable.getValue().getPageNumber());
        assertEquals(500, pageable.getValue().getPageSize());
    }

    @Test void downloadPageIsBoundedAndOrderedById() {
        var jpa = mock(JpaDownloadRepository.class);
        Download download = Download.builder().build();
        when(jpa.findByOrderId(eq(id), any(org.springframework.data.domain.Pageable.class))).thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(download)));
        assertEquals(List.of(download), new DownloadRepositoryImpl(jpa).findPageByOrderId(id, 1, 1000));
        var pageable = org.mockito.ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);
        verify(jpa).findByOrderId(eq(id), pageable.capture());
        assertEquals(0, pageable.getValue().getPageNumber());
        assertEquals(500, pageable.getValue().getPageSize());
    }

    @Test void productImagesAreFoundByIdAndDeletedOneByOne() {
        var jpa = mock(JpaProductImageRepository.class);
        var repo = new ProductImageRepositoryImpl(jpa);
        ProductImage image = ProductImage.builder().id(id).build();
        when(jpa.findById(id)).thenReturn(Optional.of(image));
        assertEquals(Optional.of(image), repo.findById(id));
        repo.delete(image);
        verify(jpa).delete(image);
    }
}
