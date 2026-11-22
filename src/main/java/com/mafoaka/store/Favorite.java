package com.mafoaka.store;

import jakarta.persistence.*;

@Entity @Table(name = "favorite", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "product_id"}))
public class Favorite {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    Long userId;
    Long productId;

    protected Favorite() {}
    Favorite(Long userId, Long productId) { this.userId = userId; this.productId = productId; }
}
