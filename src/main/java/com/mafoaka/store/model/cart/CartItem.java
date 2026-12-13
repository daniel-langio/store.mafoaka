package com.mafoaka.store.model.cart;

import jakarta.persistence.*;
import java.util.UUID;

@Entity @Table(name = "cart_item", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "product_id"}))
public class CartItem {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private final UUID id;
    private final UUID userId;
    private final UUID productId;
    private final int qty;

    protected CartItem() {
        this.id = null;
        this.userId = null;
        this.productId = null;
        this.qty = 0;
    }

    private CartItem(Builder b) {
        this.id = b.id;
        this.userId = b.userId;
        this.productId = b.productId;
        this.qty = b.qty;
    }

    public static Builder builder() { return new Builder(); }

    public Builder toBuilder() { return new Builder(this); }

    public UUID id() { return id; }
    public UUID userId() { return userId; }
    public UUID productId() { return productId; }
    public int qty() { return qty; }

    @Override public boolean equals(Object o) { return o instanceof CartItem other && id != null && id.equals(other.id); }
    @Override public int hashCode() { return getClass().hashCode(); }

    public static final class Builder {
        private UUID id;
        private UUID userId;
        private UUID productId;
        private int qty;

        private Builder() { }

        private Builder(CartItem s) {
            this.id = s.id;
            this.userId = s.userId;
            this.productId = s.productId;
            this.qty = s.qty;
        }

        public Builder id(UUID id) { this.id = id; return this; }
        public Builder userId(UUID userId) { this.userId = userId; return this; }
        public Builder productId(UUID productId) { this.productId = productId; return this; }
        public Builder qty(int qty) { this.qty = qty; return this; }

        public CartItem build() { return new CartItem(this); }
    }
}
