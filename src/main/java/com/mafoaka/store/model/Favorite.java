package com.mafoaka.store.model;

import jakarta.persistence.*;
import java.util.UUID;

@Entity @Table(name = "favorite", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "product_id"}))
public class Favorite {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private final UUID id;
    private final UUID userId;
    private final UUID productId;

    protected Favorite() {
        this.id = null;
        this.userId = null;
        this.productId = null;
    }

    private Favorite(Builder b) {
        this.id = b.id;
        this.userId = b.userId;
        this.productId = b.productId;
    }

    public static Builder builder() { return new Builder(); }

    public Builder toBuilder() { return new Builder(this); }

    public UUID id() { return id; }
    public UUID userId() { return userId; }
    public UUID productId() { return productId; }

    @Override public boolean equals(Object o) { return o instanceof Favorite other && id != null && id.equals(other.id); }
    @Override public int hashCode() { return getClass().hashCode(); }

    public static final class Builder {
        private UUID id;
        private UUID userId;
        private UUID productId;

        private Builder() { }

        private Builder(Favorite s) {
            this.id = s.id;
            this.userId = s.userId;
            this.productId = s.productId;
        }

        public Builder id(UUID id) { this.id = id; return this; }
        public Builder userId(UUID userId) { this.userId = userId; return this; }
        public Builder productId(UUID productId) { this.productId = productId; return this; }

        public Favorite build() { return new Favorite(this); }
    }
}
