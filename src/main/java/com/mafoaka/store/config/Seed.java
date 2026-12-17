package com.mafoaka.store.config;

import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.site.FeaturedFilter;
import com.mafoaka.store.model.site.SiteSettings;
import com.mafoaka.store.repository.FeaturedFilterRepository;
import com.mafoaka.store.repository.ProductRepository;
import com.mafoaka.store.repository.SiteSettingsRepository;
import com.mafoaka.store.service.apikey.ApiKeyService;
import com.mafoaka.store.service.user.UserService;
import java.math.BigDecimal;
import java.util.Map;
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

    /** Fills in descriptions for the store's own sample products, also on databases seeded before descriptions existed. */
    @Bean @Order(3) CommandLineRunner seedDescriptions(UserService users, ProductRepository products) {
        Map<String, String> descriptionByName = Map.of(
            "Ceramic Mug", "Hand-glazed stoneware mug, 350 ml. Thick walls keep drinks warm; dishwasher and microwave safe.",
            "Linen Overshirt", "Relaxed overshirt in washed European linen. Two chest pockets, mother-of-pearl buttons, softens with every wash.",
            "Canvas Tote", "Heavy 12 oz cotton canvas tote with an inside pocket and reinforced handles. Carries a week of groceries.",
            "Pour-over Kettle", "Stainless gooseneck kettle with a precision spout and a built-in thermometer, made for pour-over coffee.",
            "Notebook Set", "Set of three lay-flat notebooks, 120 pages of 100 gsm acid-free paper: lined, dotted and blank.",
            "Photo Presets Pack", "25 warm, film-inspired Lightroom presets for desktop and mobile. Instant download after purchase.",
            "Icon Set", "400 hand-drawn line icons as SVG and PNG, with a commercial license. Instant download after purchase.",
            "Slow Living E-book", "A 120-page illustrated guide to building calmer routines at home and at work. PDF and EPUB included.");
        return args -> {
            UUID houseId = users.house().id();
            products.findAll().stream().filter(p -> p.description() == null && houseId.equals(p.ownerId()) && descriptionByName.containsKey(p.name()))
                    .forEach(p -> products.save(p.toBuilder().description(descriptionByName.get(p.name())).build()));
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

    @Bean @Order(1) CommandLineRunner seedProducts(ProductRepository products) {
        return args -> {
            if (!products.findAll().isEmpty()) return;
            save(products, "Ceramic Mug", "Home", false, "#89b2c4", "100000");
            save(products, "Linen Overshirt", "Fashion", false, "#ded9cb", "1000000");
            save(products, "Canvas Tote", "Fashion", false, "#e1d1d2", "115000");
            save(products, "Pour-over Kettle", "Home", false, "#24292a", "440000");
            save(products, "Notebook Set", "Stationery", false, "#8cbfb5", "85000");
            save(products, "Photo Presets Pack", "Digital", true, "#de6137", "135000");
            save(products, "Icon Set", "Digital", true, "#284c60", "90000");
            save(products, "Slow Living E-book", "Digital", true, "#af272f", "15.00");
        };
    }

    private void save(ProductRepository products, String name, String category, boolean digital, String color, String price) {
        products.save(Product.builder().name(name).category(category).digital(digital).color(color).price(new BigDecimal(price)).build());
    }
}
