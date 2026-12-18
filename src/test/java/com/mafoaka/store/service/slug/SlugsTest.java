package com.mafoaka.store.service.slug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;

class SlugsTest {
    private final Slugs slugs = new Slugs();

    @Test void aProductSlugDropsAccentsEmojisAndPunctuation() {
        assertEquals("voiture-telecommandee-rc-stunt-car", slugs.productSlug("🚗🔥 VOITURE TÉLÉCOMMANDÉE – RC STUNT CAR!", slug -> false));
        assertEquals("product", slugs.productSlug("🚗🔥", slug -> false));
        assertEquals("product", slugs.productSlug(null, slug -> false));
    }

    @Test void aTakenSlugGetsTheNextFreeNumber() {
        Set<String> taken = Set.of("zine", "zine-2");
        assertEquals("zine-3", slugs.productSlug("Zine", taken::contains));
    }

    @Test void aLongNameIsCutWithoutATrailingDashAndKeepsRoomForItsNumber() {
        String name = "a".repeat(79) + " b";
        assertEquals("a".repeat(79), slugs.productSlug(name, slug -> false));
        assertEquals("a".repeat(78) + "-2", slugs.productSlug(name, "a".repeat(79)::equals));
    }

    @Test void aHandleIsShortLowercaseAndNeverAPathOfTheSite() {
        assertEquals("mafoaka", slugs.handle("MAFOAKA", handle -> false));
        assertEquals("admin-2", slugs.handle("Admin", handle -> false));
        assertEquals("zed", slugs.handle("Zed", handle -> false));
        assertEquals("al-user", slugs.handle("Al", handle -> false));
        assertEquals("user", slugs.handle("🙂", handle -> false));
        assertEquals("langio-2", slugs.handle("Langio", "langio"::equals));
        assertEquals(30, slugs.handle("x".repeat(50), handle -> false).length());
    }
}
