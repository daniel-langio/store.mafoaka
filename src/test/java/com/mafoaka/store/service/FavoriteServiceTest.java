package com.mafoaka.store.service;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.mafoaka.store.model.Favorite;
import com.mafoaka.store.repository.FavoriteRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class FavoriteServiceTest {
    private final FavoriteRepository favorites = mock(FavoriteRepository.class);
    private final FavoriteService service = new FavoriteService(favorites);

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
}
