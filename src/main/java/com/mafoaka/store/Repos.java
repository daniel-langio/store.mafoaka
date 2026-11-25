package com.mafoaka.store;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

interface ProductRepo extends JpaRepository<Product, UUID> {
    List<Product> findByCategoryIgnoreCase(String category);
    List<Product> findByDigitalTrue();
    List<Product> findByOwnerIdOrderByIdDesc(UUID ownerId);
}
interface OrderRepo extends JpaRepository<OrderRecord, UUID> {}
interface FeaturedFilterRepo extends JpaRepository<FeaturedFilter, UUID> {
    List<FeaturedFilter> findAllByOrderByPositionAsc();
}
interface UserRepo extends JpaRepository<AppUser, UUID> {
    Optional<AppUser> findByEmail(String email);
    boolean existsByEmail(String email);
}
interface CartItemRepo extends JpaRepository<CartItem, UUID> {
    List<CartItem> findByUserId(UUID userId);
    Optional<CartItem> findByUserIdAndProductId(UUID userId, UUID productId);
    @Transactional @Modifying @Query("delete from CartItem c where c.userId = ?1") void clear(UUID userId);
    @Transactional @Modifying @Query("delete from CartItem c where c.userId = ?1 and c.productId = ?2") void drop(UUID userId, UUID productId);
    @Transactional @Modifying @Query("delete from CartItem c where c.productId = ?1") void purgeProduct(UUID productId);
}
interface FavoriteRepo extends JpaRepository<Favorite, UUID> {
    List<Favorite> findByUserId(UUID userId);
    Optional<Favorite> findByUserIdAndProductId(UUID userId, UUID productId);
    @Transactional @Modifying @Query("delete from Favorite f where f.productId = ?1") void purgeProduct(UUID productId);
}
interface SiteSettingsRepo extends JpaRepository<SiteSettings, Long> {}
interface ProductImageRepo extends JpaRepository<ProductImage, UUID> {
    List<ProductImage> findByProductIdOrderByPositionAsc(UUID productId);
    @Transactional @Modifying @Query("delete from ProductImage i where i.productId = ?1") void purgeProduct(UUID productId);
}
interface DownloadRepo extends JpaRepository<Download, UUID> {
    Optional<Download> findByToken(String token);
    List<Download> findByOrderId(UUID orderId);
    /** Single-use gate: 1 = this caller won the download. */
    @Transactional @Modifying @Query("update Download d set d.used = true where d.token = ?1 and d.used = false and d.expiresAt > ?2") int consume(String token, java.time.Instant now);
}
