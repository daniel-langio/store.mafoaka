package com.mafoaka.store.model.product;

import jakarta.persistence.*;
import java.util.UUID;

/** One photo of a product; position 0 is the cover, also kept on the product as its imageKey. */
@Entity @Table(name = "product_image")
public class ProductImage {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private final UUID id;
    private final UUID productId;
    private final String imageKey;
    private final int position;

    protected ProductImage() {
        this.id = null;
        this.productId = null;
        this.imageKey = null;
        this.position = 0;
    }

    private ProductImage(Builder b) {
        this.id = b.id;
        this.productId = b.productId;
        this.imageKey = b.imageKey;
        this.position = b.position;
    }

    public static Builder builder() { return new Builder(); }

    public Builder toBuilder() { return new Builder(this); }

    public UUID id() { return id; }
    public UUID productId() { return productId; }
    public String imageKey() { return imageKey; }
    public int position() { return position; }

    public String thumbUrl() { return "/img/" + imageKey + "/thumb"; }

    public String fullUrl() { return "/img/" + imageKey + "/full"; }

    @Override public boolean equals(Object o) { return o instanceof ProductImage other && id != null && id.equals(other.id); }
    @Override public int hashCode() { return getClass().hashCode(); }

    public static final class Builder {
        private UUID id;
        private UUID productId;
        private String imageKey;
        private int position;

        private Builder() { }

        private Builder(ProductImage s) {
            this.id = s.id;
            this.productId = s.productId;
            this.imageKey = s.imageKey;
            this.position = s.position;
        }

        public Builder id(UUID id) { this.id = id; return this; }
        public Builder productId(UUID productId) { this.productId = productId; return this; }
        public Builder imageKey(String imageKey) { this.imageKey = imageKey; return this; }
        public Builder position(int position) { this.position = position; return this; }

        public ProductImage build() { return new ProductImage(this); }
    }
}
