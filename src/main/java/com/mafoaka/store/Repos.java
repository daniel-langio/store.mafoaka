package com.mafoaka.store;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

interface ProductRepo extends JpaRepository<Product, Long> {
    List<Product> findByCategoryIgnoreCase(String category);
    List<Product> findByDigitalTrue();
    List<Product> findByOwnerIdOrderByIdDesc(Long ownerId);
}
interface OrderRepo extends JpaRepository<OrderRecord, Long> {}
interface FeaturedFilterRepo extends JpaRepository<FeaturedFilter, Long> {
    List<FeaturedFilter> findAllByOrderByPositionAsc();
}
interface UserRepo extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmail(String email);
    boolean existsByEmail(String email);
}
interface CartItemRepo extends JpaRepository<CartItem, Long> {
    List<CartItem> findByUserId(Long userId);
    Optional<CartItem> findByUserIdAndProductId(Long userId, Long productId);
    @Transactional @Modifying @Query("delete from CartItem c where c.userId = ?1") void clear(Long userId);
    @Transactional @Modifying @Query("delete from CartItem c where c.userId = ?1 and c.productId = ?2") void drop(Long userId, Long productId);
    @Transactional @Modifying @Query("delete from CartItem c where c.productId = ?1") void purgeProduct(Long productId);
}
interface FavoriteRepo extends JpaRepository<Favorite, Long> {
    List<Favorite> findByUserId(Long userId);
    Optional<Favorite> findByUserIdAndProductId(Long userId, Long productId);
    @Transactional @Modifying @Query("delete from Favorite f where f.productId = ?1") void purgeProduct(Long productId);
}
interface SiteSettingsRepo extends JpaRepository<SiteSettings, Long> {}
interface ProductImageRepo extends JpaRepository<ProductImage, Long> {
    List<ProductImage> findByProductIdOrderByPositionAsc(Long productId);
    @Transactional @Modifying @Query("delete from ProductImage i where i.productId = ?1") void purgeProduct(Long productId);
}
