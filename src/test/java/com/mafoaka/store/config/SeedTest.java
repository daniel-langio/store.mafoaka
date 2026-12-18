package com.mafoaka.store.config;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.site.FeaturedFilter;
import com.mafoaka.store.model.site.SiteSettings;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.repository.FeaturedFilterRepository;
import com.mafoaka.store.repository.ProductRepository;
import com.mafoaka.store.repository.SiteSettingsRepository;
import com.mafoaka.store.service.apikey.ApiKeyService;
import com.mafoaka.store.service.user.UserService;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SeedTest {
    private final Seed seed = new Seed();
    private final UserService users = mock(UserService.class);
    private final ProductRepository products = mock(ProductRepository.class);

    @Test void createsTheAdminOnlyWhenTheEnvironmentGivesOne() throws Exception {
        seed.seedAdmin(users, "admin@x.io", "pw").run();
        verify(users).bootstrapAdmin("admin@x.io", "pw");
        seed.seedAdmin(users, "", "").run();
        verifyNoMoreInteractions(users);
    }

    @Test void storesTheHouseApiKeyOnlyWhenTheEnvironmentGivesOne() throws Exception {
        ApiKeyService keys = mock(ApiKeyService.class);
        UUID houseId = randomUUID();
        when(users.house()).thenReturn(AppUser.builder().id(houseId).build());
        seed.seedHouseApiKey(users, keys, " the-house-key ").run();
        verify(keys).register(houseId, "house", "the-house-key");
        seed.seedHouseApiKey(users, keys, "").run();
        verifyNoMoreInteractions(keys);
    }

    @Test void createsTheSettingsRowWhenMissing() throws Exception {
        SiteSettingsRepository settings = mock(SiteSettingsRepository.class);
        when(settings.find()).thenReturn(Optional.empty());
        seed.seedSettings(settings).run();
        verify(settings).save(any(SiteSettings.class));
        when(settings.find()).thenReturn(Optional.of(SiteSettings.builder().build()));
        seed.seedSettings(settings).run();
        verify(settings, times(1)).save(any());
    }

    @Test void giveTheHouseAccountTheProductsWithoutSeller() throws Exception {
        UUID houseId = randomUUID(), sellerId = randomUUID();
        when(users.house()).thenReturn(AppUser.builder().id(houseId).build());
        Product orphan = Product.builder().id(randomUUID()).build();
        when(products.findAll()).thenReturn(List.of(orphan, Product.builder().id(randomUUID()).ownerId(sellerId).build()));
        seed.seedHouse(users, products).run();
        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(products).save(saved.capture());
        assertEquals(houseId, saved.getValue().ownerId());
        assertEquals(orphan.id(), saved.getValue().id());
    }


    @Test void seedsTheNavFiltersOnce() throws Exception {
        FeaturedFilterRepository filters = mock(FeaturedFilterRepository.class);
        seed.seedFilters(filters).run();
        ArgumentCaptor<FeaturedFilter> saved = ArgumentCaptor.forClass(FeaturedFilter.class);
        verify(filters, times(4)).save(saved.capture());
        assertEquals("Digital", saved.getAllValues().get(3).label());
        assertEquals(4, saved.getAllValues().get(3).position());
        when(filters.count()).thenReturn(4L);
        seed.seedFilters(filters).run();
        verify(filters, times(4)).save(any());
    }


    @Test void givesHandlesAndSlugsToTheRowsSavedBeforeReadableUrls() throws Exception {
        com.mafoaka.store.service.product.ProductService productService = mock(com.mafoaka.store.service.product.ProductService.class);
        seed.seedReadableUrls(users, productService).run();
        verify(users).fillMissingHandles();
        verify(productService).fillMissingSlugs();
    }
}
