package com.mafoaka.store.model;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;

import com.mafoaka.store.model.cart.Cart;
import com.mafoaka.store.model.cart.CartItem;
import com.mafoaka.store.model.cart.CartLine;
import com.mafoaka.store.model.order.Download;
import com.mafoaka.store.model.order.DownloadContent;
import com.mafoaka.store.model.order.OrderRecord;
import com.mafoaka.store.model.order.OrderStatus;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.product.ProductImage;
import com.mafoaka.store.model.product.Upload;
import com.mafoaka.store.model.site.SiteSettings;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.model.user.Role;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ModelTest {
    @Test void aCopyKeepsTheIdentityAndChangesOnlyTheGivenField() {
        UUID id = randomUUID();
        OrderRecord order = OrderRecord.builder().id(id).email("h@x.io").build();
        OrderRecord paid = order.toBuilder().status(OrderStatus.PAID).build();
        assertEquals(OrderStatus.PENDING, order.status());
        assertEquals(OrderStatus.PAID, paid.status());
        assertEquals("h@x.io", paid.email());
        assertEquals(order, paid);
        assertEquals(order.hashCode(), paid.hashCode());
        assertNotEquals(order, OrderRecord.builder().id(randomUUID()).build());
        assertNotEquals(OrderRecord.builder().build(), OrderRecord.builder().build());
        assertNotEquals(order, "other");
    }

    @Test void productsBuildPhotoUrlsFromTheImageKey() {
        Product bare = Product.builder().build(), photo = Product.builder().imageKey("k").build();
        assertNull(bare.thumbUrl());
        assertNull(bare.fullUrl());
        assertEquals("/img/k/thumb", photo.thumbUrl());
        assertEquals("/img/k/full", photo.fullUrl());
        ProductImage image = ProductImage.builder().imageKey("k").build();
        assertEquals("/img/k/thumb", image.thumbUrl());
        assertEquals("/img/k/full", image.fullUrl());
    }

    @Test void aDownloadIsUsableOnceArmedBeforeItExpires() {
        Download unarmed = Download.builder().build();
        Download armed = unarmed.toBuilder().expiresAt(Instant.now().plusSeconds(60)).build();
        assertFalse(unarmed.usable());
        assertTrue(armed.usable());
        assertFalse(armed.toBuilder().used(true).build().usable());
        assertFalse(armed.toBuilder().expiresAt(Instant.now().minusSeconds(1)).build().usable());
    }

    @Test void usersAndDefaults() {
        assertTrue(AppUser.builder().role(Role.ADMIN).build().admin());
        assertFalse(AppUser.builder().build().admin());
        SiteSettings settings = SiteSettings.builder().build();
        assertEquals(1L, settings.id());
        assertTrue(settings.barEnabled());
        assertEquals(settings, settings.toBuilder().barText("x").build());
        assertEquals(2, CartItem.builder().id(randomUUID()).qty(2).build().qty());
    }

    @Test void cartLinesPriceTheirQuantity() {
        assertEquals(new BigDecimal("3000"), new CartLine(Product.builder().price(new BigDecimal("1000")).build(), 3).subtotal());
    }

    @Test void theSessionCartMergesQuantitiesAndRemoves() {
        UUID id = randomUUID();
        Cart cart = new Cart();
        cart.add(id, 1);
        cart.add(id, 2);
        assertEquals(3, cart.quantityByProductId().get(id));
        cart.remove(id);
        assertTrue(cart.quantityByProductId().isEmpty());
    }

    @Test void uploadsAndDownloadsDescribeThemselves() {
        assertEquals(2, new Upload("a", new byte[]{1, 2}).size());
        assertTrue(new DownloadContent("a.ZIP", new ByteArrayInputStream(new byte[0]), "r").zip());
        assertFalse(new DownloadContent("a.pdf", new ByteArrayInputStream(new byte[0]), "r").zip());
    }
}
