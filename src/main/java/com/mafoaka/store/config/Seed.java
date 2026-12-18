package com.mafoaka.store.config;

import com.mafoaka.store.model.site.FeaturedFilter;
import com.mafoaka.store.model.site.SiteSettings;
import com.mafoaka.store.repository.FeaturedFilterRepository;
import com.mafoaka.store.repository.ProductRepository;
import com.mafoaka.store.repository.SiteSettingsRepository;
import com.mafoaka.store.service.apikey.ApiKeyService;
import com.mafoaka.store.service.product.ProductService;
import com.mafoaka.store.service.user.UserService;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

@Configuration
class Seed {
    @Bean CommandLineRunner seedAdmin(UserService users, @Value("${app.admin.email}") String email, @Value("${app.admin.password}") String password) {
        return args -> {
            if (!email.isBlank() && !password.isBlank()) users.bootstrapAdmin(email, password);
        };
    }

    /** The key the operator gives for the house account, stored hashed so an automated client can publish as MAFOAKA. */
    @Bean @Order(4) CommandLineRunner seedHouseApiKey(UserService users, ApiKeyService keys, @Value("${app.house.api-key:}") String key) {
        return args -> {
            if (!key.isBlank()) keys.register(users.house().id(), "house", key.trim());
        };
    }

    /** Users and products saved before readable URLs get their handle and slug. */
    @Bean @Order(3) CommandLineRunner seedReadableUrls(UserService users, ProductService products) {
        return args -> {
            users.fillMissingHandles();
            products.fillMissingSlugs();
        };
    }

    @Bean CommandLineRunner seedSettings(SiteSettingsRepository settings) {
        return args -> { if (settings.find().isEmpty()) settings.save(SiteSettings.builder().build()); };
    }

    /** Products without a seller belong to the house account, so "Sold by MAFOAKA" links to a real profile. */
    @Bean @Order(2) CommandLineRunner seedHouse(UserService users, ProductRepository products) {
        return args -> {
            UUID houseId = users.house().id();
            products.findAll().stream().filter(p -> p.ownerId() == null).forEach(p -> products.save(p.toBuilder().ownerId(houseId).build()));
        };
    }


    @Bean CommandLineRunner seedFilters(FeaturedFilterRepository filters) {
        return args -> {
            if (filters.count() > 0) return;
            String[] labels = {"Home", "Fashion", "Stationery", "Digital"};
            for (int position = 0; position < labels.length; position++)
                filters.save(FeaturedFilter.builder().label(labels[position]).category(labels[position]).position(position + 1).build());
        };
    }


}
