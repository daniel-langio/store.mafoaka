package com.mafoaka.store.config;

import static org.mockito.Mockito.*;

import com.mafoaka.store.model.product.ProductPurge;
import com.mafoaka.store.service.product.ProductService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProductPurgeJobTest {
    private final ProductService products = mock(ProductService.class);
    private final ProductPurgeJob job = new ProductPurgeJob(products);

    @Test void purgesAtStartupAndEveryNight() throws Exception {
        when(products.purgeArchived()).thenReturn(new ProductPurge(Instant.now(), List.of(UUID.randomUUID())));
        job.purgeAtStartup().run();
        job.purgeEveryNight();
        verify(products, times(2)).purgeArchived();
        when(products.purgeArchived()).thenReturn(new ProductPurge(Instant.now(), List.of()));
        job.purgeEveryNight();
        verify(products, times(3)).purgeArchived();
    }
}
