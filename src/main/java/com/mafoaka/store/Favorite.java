package com.mafoaka.store;

import java.util.UUID;
import jakarta.persistence.*;

@Entity @Table(name = "favorite", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "product_id"}))
public class Favorite {
    @Id @GeneratedValue(strategy = GenerationType.UUID) UUID id;
    UUID userId;
    UUID productId;

    protected Favorite() {}
    Favorite(UUID userId, UUID productId) { this.userId = userId; this.productId = productId; }
}
