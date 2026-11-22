package com.mafoaka.store;

import jakarta.persistence.*;

@Entity @Table(name = "cart_item", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "product_id"}))
public class CartItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    Long userId;
    Long productId;
    int qty;

    protected CartItem() {}
    CartItem(Long userId, Long productId, int qty) { this.userId = userId; this.productId = productId; this.qty = qty; }
}
