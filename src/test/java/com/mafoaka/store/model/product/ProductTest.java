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
}
