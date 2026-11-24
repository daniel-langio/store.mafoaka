package com.mafoaka.store;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

@Configuration
class Seed {
    @Bean CommandLineRunner seedAdmin(Accounts accounts, @Value("${app.admin.email}") String email, @Value("${app.admin.password}") String password) {
        return args -> {
            if (!email.isBlank() && !password.isBlank()) accounts.bootstrapAdmin(email, password);
        };
    }

    @Bean CommandLineRunner seedSettings(SiteSettingsRepo repo) {
        return args -> { if (!repo.existsById(SiteSettings.ID)) repo.save(new SiteSettings()); };
    }

    /** Products without a seller belong to the house account, so "Sold by MAFOAKA" links to a real profile. */
    @Bean @Order(2) CommandLineRunner seedHouse(Accounts accounts, ProductRepo repo) {
        return args -> {
            UUID house = accounts.house().getId();
            repo.findAll().stream().filter(p -> p.ownerId == null).forEach(p -> { p.ownerId = house; repo.save(p); });
        };
    }

    /** Fills in descriptions for the store's own sample products (also on databases seeded before descriptions existed). */
    @Bean @Order(3) CommandLineRunner seedDescriptions(Accounts accounts, ProductRepo repo) {
        var text = java.util.Map.of(
            "Ceramic Mug", "Hand-glazed stoneware mug, 350 ml. Thick walls keep drinks warm; dishwasher and microwave safe.",
            "Linen Overshirt", "Relaxed overshirt in washed European linen. Two chest pockets, mother-of-pearl buttons, softens with every wash.",
            "Canvas Tote", "Heavy 12 oz cotton canvas tote with an inside pocket and reinforced handles. Carries a week of groceries.",
            "Pour-over Kettle", "Stainless gooseneck kettle with a precision spout and a built-in thermometer, made for pour-over coffee.",
            "Notebook Set", "Set of three lay-flat notebooks, 120 pages of 100 gsm acid-free paper: lined, dotted and blank.",
            "Photo Presets Pack", "25 warm, film-inspired Lightroom presets for desktop and mobile. Instant download after purchase.",
            "Icon Set", "400 hand-drawn line icons as SVG and PNG, with a commercial license. Instant download after purchase.",
            "Slow Living E-book", "A 120-page illustrated guide to building calmer routines at home and at work. PDF and EPUB included.");
        return args -> {
            UUID house = accounts.house().getId();
            repo.findAll().stream().filter(p -> p.description == null && house.equals(p.ownerId) && text.containsKey(p.name))
                    .forEach(p -> { p.description = text.get(p.name); repo.save(p); });
        };
    }

    @Bean CommandLineRunner seedFilters(FeaturedFilterRepo repo) {
        return args -> {
            if (repo.count() > 0) return;
            repo.save(new FeaturedFilter("Home", "Home", 1));
            repo.save(new FeaturedFilter("Fashion", "Fashion", 2));
            repo.save(new FeaturedFilter("Stationery", "Stationery", 3));
            repo.save(new FeaturedFilter("Digital", "Digital", 4));
        };
    }

    @Bean @Order(1) CommandLineRunner seedProducts(ProductRepo repo) {
        return args -> {
            if (repo.count() > 0) return;
            repo.save(new Product("Ceramic Mug", "Home", false, "#89b2c4", "100000"));
            repo.save(new Product("Linen Overshirt", "Fashion", false, "#ded9cb", "1000000"));
            repo.save(new Product("Canvas Tote", "Fashion", false, "#e1d1d2", "115000"));
            repo.save(new Product("Pour-over Kettle", "Home", false, "#24292a", "440000"));
            repo.save(new Product("Notebook Set", "Stationery", false, "#8cbfb5", "85000"));
            repo.save(new Product("Photo Presets Pack", "Digital", true, "#de6137", "135000"));
            repo.save(new Product("Icon Set", "Digital", true, "#284c60", "90000"));
            repo.save(new Product("Slow Living E-book", "Digital", true, "#af272f", "15.00"));
        };
    }
}
