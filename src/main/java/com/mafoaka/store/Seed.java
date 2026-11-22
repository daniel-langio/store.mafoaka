package com.mafoaka.store;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class Seed {
    @Bean CommandLineRunner seedAdmin(Accounts accounts, @Value("${app.admin.email}") String email, @Value("${app.admin.password}") String password) {
        return args -> {
            if (!email.isBlank() && !password.isBlank() && !accounts.exists(email)) accounts.register(email, "Admin", password, Role.ADMIN);
        };
    }

    @Bean CommandLineRunner seedSettings(SiteSettingsRepo repo) {
        return args -> { if (!repo.existsById(SiteSettings.ID)) repo.save(new SiteSettings()); };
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

    @Bean CommandLineRunner seedProducts(ProductRepo repo) {
        return args -> {
            if (repo.count() > 0) return;
            repo.save(new Product("Ceramic Mug", "Home", false, "#89b2c4", "22.00"));
            repo.save(new Product("Linen Overshirt", "Fashion", false, "#ded9cb", "220.00"));
            repo.save(new Product("Canvas Tote", "Fashion", false, "#e1d1d2", "25.00"));
            repo.save(new Product("Pour-over Kettle", "Home", false, "#24292a", "95.00"));
            repo.save(new Product("Notebook Set", "Stationery", false, "#8cbfb5", "18.00"));
            repo.save(new Product("Photo Presets Pack", "Digital", true, "#de6137", "29.00"));
            repo.save(new Product("Icon Set", "Digital", true, "#284c60", "19.00"));
            repo.save(new Product("Slow Living E-book", "Digital", true, "#af272f", "15.00"));
        };
    }
}
