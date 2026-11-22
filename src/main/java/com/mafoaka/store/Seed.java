package com.mafoaka.store;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class Seed {
    @Bean CommandLineRunner seedFilters(FeaturedFilterRepo repo) {
        return args -> {
            if (repo.count() > 0) return;
            repo.save(new FeaturedFilter("Shirts", "Shirts", 1));
            repo.save(new FeaturedFilter("Tees", "Tees", 2));
            repo.save(new FeaturedFilter("Trousers", "Trousers", 3));
            repo.save(new FeaturedFilter("Outerwear", "Outerwear", 4));
        };
    }

    @Bean CommandLineRunner seedProducts(ProductRepo repo) {
        return args -> {
            if (repo.count() > 0) return;
            repo.save(new Product("Linen Overshirt", "Shirts", "#89b2c4", "220.00"));
            repo.save(new Product("Pima T-Shirt", "Tees", "#8cbfb5", "89.00"));
            repo.save(new Product("Straight Chino", "Trousers", "#ded9cb", "240.00"));
            repo.save(new Product("Knit Polo", "Tees", "#e1d1d2", "180.00"));
            repo.save(new Product("Wool Jacket", "Outerwear", "#de6137", "700.00"));
            repo.save(new Product("Technical Coat", "Outerwear", "#284c60", "700.00"));
            repo.save(new Product("Button-Down", "Shirts", "#af272f", "220.00"));
            repo.save(new Product("Slim Tee", "Tees", "#24292a", "80.00"));
        };
    }
}
