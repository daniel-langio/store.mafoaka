package com.mafoaka.store.service.cart;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.cart.Cart;
import com.mafoaka.store.model.cart.CartItem;
import com.mafoaka.store.model.cart.CartLine;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.repository.CartItemRepository;
import com.mafoaka.store.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class CartServiceTest {
    private final CartItemRepository items = mock(CartItemRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final CartService service = new CartService(items, products);

    private Product product(UUID id) {
        return Product.builder().id(id).price(new BigDecimal("1000")).build();
    }

    @Test void guestAddsAndListsInTheSessionCart() {
        UUID productId = randomUUID();
        Cart guest = new Cart();
        when(products.findById(productId)).thenReturn(Optional.of(product(productId)));
        service.add(guest, null, productId);
        assertEquals(2, service.add(guest, null, productId).quantity());
        assertEquals(List.of(new CartLine(product(productId), 2)), service.lines(guest, null));
        assertEquals(2, service.count(guest, null));
        verifyNoInteractions(items);
    }

    @Test void refusesToAddAnUnknownProduct() {
        UUID productId = randomUUID();
        when(products.findById(productId)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.add(new Cart(), null, productId));
    }

    @Test void userAddMergesTheGuestCartThenIncrementsTheStoredItem() {
        UUID userId = randomUUID(), guestProductId = randomUUID(), productId = randomUUID();
        Cart guest = new Cart();
        guest.add(guestProductId, 2);
        when(products.findById(productId)).thenReturn(Optional.of(product(productId)));
        when(items.findByUserIdAndProductId(userId, productId)).thenReturn(Optional.of(CartItem.builder().userId(userId).productId(productId).qty(1).build()));
        when(items.save(any(CartItem.class))).thenAnswer(i -> i.getArgument(0));
        assertEquals(2, service.add(guest, userId, productId).quantity());
        ArgumentCaptor<CartItem> saved = ArgumentCaptor.forClass(CartItem.class);
        verify(items, times(2)).save(saved.capture());
        assertEquals(guestProductId, saved.getAllValues().get(0).productId());
        assertEquals(2, saved.getAllValues().get(0).qty());
        assertTrue(guest.quantityByProductId().isEmpty());
    }

    @Test void userLinesListTheStoredItemsWithTheirProducts() {
        UUID userId = randomUUID(), productId = randomUUID(), goneId = randomUUID();
        when(items.findByUserId(userId)).thenReturn(List.of(CartItem.builder().productId(productId).qty(3).build(), CartItem.builder().productId(goneId).qty(1).build()));
        when(products.findById(productId)).thenReturn(Optional.of(product(productId)));
        when(products.findById(goneId)).thenReturn(Optional.empty());
        assertEquals(List.of(new CartLine(product(productId), 3)), service.lines(new Cart(), userId));
        assertEquals(4, service.count(new Cart(), userId));
    }

    @Test void removeReturnsTheRemovedLineOrNothing() {
        UUID userId = randomUUID(), productId = randomUUID();
        when(items.findByUserId(userId)).thenReturn(List.of(CartItem.builder().productId(productId).qty(2).build()));
        when(products.findById(productId)).thenReturn(Optional.of(product(productId)));
        assertEquals(Optional.of(new CartLine(product(productId), 2)), service.remove(new Cart(), userId, productId));
        verify(items).deleteByUserIdAndProductId(userId, productId);
        Cart guest = new Cart();
        assertEquals(Optional.empty(), service.remove(guest, null, randomUUID()));
    }

    @Test void clearEmptiesTheSessionAndTheStoredCart() {
        UUID userId = randomUUID();
        Cart guest = new Cart();
        guest.add(randomUUID(), 1);
        service.clear(guest, userId);
        assertTrue(guest.quantityByProductId().isEmpty());
        verify(items).deleteByUserId(userId);
        service.clear(guest, null);
        verifyNoMoreInteractions(items);
    }

    @Test void pagesTheLines() {
        Cart guest = new Cart();
        UUID first = randomUUID(), second = randomUUID(), third = randomUUID();
        for (UUID id : List.of(first, second, third)) { guest.add(id, 1); when(products.findById(id)).thenReturn(Optional.of(product(id))); }
        assertEquals(List.of(third), service.page(guest, null, 2, 2).stream().map(l -> l.product().id()).toList());
        assertEquals(1, service.page(guest, null, 2, 2).size());
        assertEquals(2, service.page(guest, null, 1, 2).size());
    }

    @Test void anUnlistedProductCannotBeAddedAndLeavesTheCartLines() {
        UUID hiddenId = randomUUID(), shownId = randomUUID();
        Product hidden = product(hiddenId).toBuilder().listed(false).build();
        when(products.findById(hiddenId)).thenReturn(Optional.of(hidden));
        when(products.findById(shownId)).thenReturn(Optional.of(product(shownId)));
        Cart guest = new Cart();
        assertThrows(NotFoundException.class, () -> service.add(guest, null, hiddenId));
        service.add(guest, null, shownId);
        guest.add(hiddenId, 1);
        assertEquals(List.of(new CartLine(product(shownId), 1)), service.lines(guest, null));
    }
}
