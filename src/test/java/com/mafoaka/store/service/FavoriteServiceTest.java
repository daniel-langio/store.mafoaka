package com.mafoaka.store.service;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.mafoaka.store.model.Favorite;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.repository.FavoriteRepository;
import com.mafoaka.store.repository.ProductRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class FavoriteServiceTest {
    private final FavoriteRepository favorites = mock(FavoriteRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final FavoriteService service = new FavoriteService(favorites, products);

    @Test void listsTheFavoriteProductIds() {
        UUID userId = randomUUID(), productId = randomUUID();
        when(favorites.findByUserId(userId)).thenReturn(List.of(Favorite.builder().productId(productId).build()));
        assertEquals(Set.of(productId), service.productIds(userId));
    }

    @Test void toggleAddsAMissingFavorite() {
        UUID userId = randomUUID(), productId = randomUUID();
        when(favorites.findByUserIdAndProductId(userId, productId)).thenReturn(Optional.empty());
        assertTrue(service.toggle(userId, productId));
        ArgumentCaptor<Favorite> saved = ArgumentCaptor.forClass(Favorite.class);
        verify(favorites).save(saved.capture());
        assertEquals(userId, saved.getValue().userId());
        assertEquals(productId, saved.getValue().productId());
    }

    @Test void toggleRemovesAnExistingFavorite() {
        UUID userId = randomUUID(), productId = randomUUID();
        Favorite existing = Favorite.builder().userId(userId).productId(productId).build();
        when(favorites.findByUserIdAndProductId(userId, productId)).thenReturn(Optional.of(existing));
        assertFalse(service.toggle(userId, productId));
        verify(favorites).delete(existing);
        verify(favorites, never()).save(any());
    }

    @Test void listsAPageOfFavorites() {
        UUID userId = randomUUID();
        List<Favorite> page = List.of(Favorite.builder().build());
        when(favorites.findPageByUserId(userId, 2, 10)).thenReturn(page);
        assertEquals(page, service.list(userId, 2, 10));
    }

    @Test void addCreatesTheFavoriteOfAnExistingProduct() {
        UUID userId = randomUUID(), productId = randomUUID();
        Favorite created = Favorite.builder().userId(userId).productId(productId).build();
        when(products.existsById(productId)).thenReturn(true);
        when(favorites.findByUserIdAndProductId(userId, productId)).thenReturn(Optional.empty());
        when(favorites.save(any(Favorite.class))).thenReturn(created);
        assertSame(created, service.add(userId, productId));
    }

    @Test void addReturnsTheExistingFavoriteWithoutSavingAgain() {
        UUID userId = randomUUID(), productId = randomUUID();
        Favorite existing = Favorite.builder().userId(userId).productId(productId).build();
        when(products.existsById(productId)).thenReturn(true);
        when(favorites.findByUserIdAndProductId(userId, productId)).thenReturn(Optional.of(existing));
        assertSame(existing, service.add(userId, productId));
        verify(favorites, never()).save(any());
    }

    @Test void addRefusesAnUnknownProduct() {
        UUID productId = randomUUID();
        when(products.existsById(productId)).thenReturn(false);
        assertThrows(NotFoundException.class, () -> service.add(randomUUID(), productId));
    }

    @Test void removeReturnsTheDeletedFavoriteOrFailsWithNotFound() {
        UUID userId = randomUUID(), productId = randomUUID(), otherId = randomUUID();
        Favorite existing = Favorite.builder().userId(userId).productId(productId).build();
        when(favorites.findByUserIdAndProductId(userId, productId)).thenReturn(Optional.of(existing));
        when(favorites.findByUserIdAndProductId(userId, otherId)).thenReturn(Optional.empty());
        assertSame(existing, service.remove(userId, productId));
        verify(favorites).delete(existing);
        assertThrows(NotFoundException.class, () -> service.remove(userId, otherId));
    }
}
