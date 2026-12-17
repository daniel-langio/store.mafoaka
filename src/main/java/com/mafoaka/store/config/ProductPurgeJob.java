package com.mafoaka.store.config;

import com.mafoaka.store.model.product.ProductPurge;
import com.mafoaka.store.service.product.ProductService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Deletes the archived products that are past their time, at startup and every night. Cloud Run scales to zero, so an instance may not be awake at night: the admin endpoint POST /v1/product-purges is for an external scheduler. */
@Configuration
@EnableScheduling
class ProductPurgeJob {
    private static final Logger log = LoggerFactory.getLogger(ProductPurgeJob.class);
    private final ProductService products;

    ProductPurgeJob(ProductService products) { this.products = products; }

    @Bean @Order(5) CommandLineRunner purgeAtStartup() { return args -> purge(); }

    @Scheduled(cron = "0 0 3 * * *")
    void purgeEveryNight() { purge(); }

    private void purge() {
        ProductPurge purged = products.purgeArchived();
        if (!purged.productIds().isEmpty()) log.info("deleted {} products archived before {}", purged.productIds().size(), purged.archivedBefore());
    }
}
