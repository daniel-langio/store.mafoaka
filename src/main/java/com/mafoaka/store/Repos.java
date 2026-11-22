package com.mafoaka.store;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

interface ProductRepo extends JpaRepository<Product, Long> {
    List<Product> findByCategoryIgnoreCase(String category);
}
interface OrderRepo extends JpaRepository<OrderRecord, Long> {}
interface FeaturedFilterRepo extends JpaRepository<FeaturedFilter, Long> {
    List<FeaturedFilter> findAllByOrderByPositionAsc();
}
