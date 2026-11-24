package com.mafoaka.store;

import java.util.UUID;
import jakarta.persistence.*;

@Entity @Table(name = "cart_item", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "product_id"}))
public class CartItem {
    @Id @GeneratedValue(strategy = GenerationType.UUID) UUID id;
    UUID userId;
    UUID productId;
    int qty;

    protected CartItem() {}
    CartItem(UUID userId, UUID productId, int qty) { this.userId = userId; this.productId = productId; this.qty = qty; }
}
