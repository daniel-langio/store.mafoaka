package com.mafoaka.store.model.product;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ProductTest {
    @Test void aProductIsArchivedOnceItHasAnArchiveTimeAndShowsItsDayInUtc() {
        Product plain = Product.builder().build();
        assertFalse(plain.archived());
        assertNull(plain.archivedDate());
        Product archived = plain.toBuilder().archivedAt(Instant.parse("2026-12-17T23:30:00Z")).build();
        assertTrue(archived.archived());
        assertEquals(LocalDate.parse("2026-12-17"), archived.archivedDate());
        assertEquals(LocalDate.parse("2027-01-16"), archived.archivedDate().plusDays(30));
    }

    @Test void aCoverIsTheUploadedImageOrElseTheImageLink() {
        assertEquals("/img/k/thumb", Product.builder().imageKey("k").coverUrl("https://x.example/a.jpg").build().thumbUrl());
        assertEquals("https://x.example/a.jpg", Product.builder().coverUrl("https://x.example/a.jpg").build().thumbUrl());
        assertEquals("https://x.example/a.jpg", Product.builder().coverUrl("https://x.example/a.jpg").build().fullUrl());
        assertNull(Product.builder().build().fullUrl());
        ProductImage uploaded = ProductImage.builder().imageKey("k").build(), link = ProductImage.builder().externalUrl("https://x.example/b.jpg").build();
        assertFalse(uploaded.external());
        assertEquals("/img/k/full", uploaded.fullUrl());
        assertTrue(link.external());
        assertEquals("https://x.example/b.jpg", link.thumbUrl());
    }
}
