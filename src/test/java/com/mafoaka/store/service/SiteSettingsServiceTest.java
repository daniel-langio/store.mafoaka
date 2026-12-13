package com.mafoaka.store.service;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.model.site.FeaturedFilter;
import com.mafoaka.store.model.site.SiteSettings;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.model.user.Role;
import com.mafoaka.store.repository.FeaturedFilterRepository;
import com.mafoaka.store.repository.ProductRepository;
import com.mafoaka.store.repository.SiteSettingsRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SiteSettingsServiceTest {
    private final SiteSettingsRepository settings = mock(SiteSettingsRepository.class);
    private final FeaturedFilterRepository filters = mock(FeaturedFilterRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final SiteSettingsService service = new SiteSettingsService(settings, filters, products);
    private final AppUser admin = AppUser.builder().id(randomUUID()).role(Role.ADMIN).build();

    @Test void getsTheStoredSettingsOrTheDefaults() {
        SiteSettings stored = SiteSettings.builder().barText("hi").build();
        when(settings.find()).thenReturn(Optional.of(stored));
        assertSame(stored, service.get());
        when(settings.find()).thenReturn(Optional.empty());
        assertEquals("Everything, Well Made", service.get().heroTitle());
    }

    @Test void listsTheFeaturedFilters() {
        List<FeaturedFilter> featured = List.of(FeaturedFilter.builder().label("Home").build());
        when(filters.findAllByPosition()).thenReturn(featured);
        assertEquals(featured, service.featuredFilters());
    }

    @Test void anAdminSavesTheSettings() {
        UUID heroProductId = randomUUID();
        SiteSettings desired = SiteSettings.builder().heroProduct(true).heroProductId(heroProductId).build();
        when(products.existsById(heroProductId)).thenReturn(true);
        when(settings.save(desired)).thenReturn(desired);
        assertSame(desired, service.update(admin, desired));
    }

    @Test void aTextHeroNeedsNoProduct() {
        SiteSettings desired = SiteSettings.builder().build();
        when(settings.save(desired)).thenReturn(desired);
        assertSame(desired, service.update(admin, desired));
    }

    @Test void aNonAdminCannotSave() {
        AppUser user = AppUser.builder().id(randomUUID()).build();
        assertThrows(ForbiddenException.class, () -> service.update(user, SiteSettings.builder().build()));
        verify(settings, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test void aProductHeroNeedsAnExistingProduct() {
        assertThrows(BadRequestException.class, () -> service.update(admin, SiteSettings.builder().heroProduct(true).build()));
        UUID missing = randomUUID();
        when(products.existsById(missing)).thenReturn(false);
        assertThrows(BadRequestException.class, () -> service.update(admin, SiteSettings.builder().heroProduct(true).heroProductId(missing).build()));
    }
}
