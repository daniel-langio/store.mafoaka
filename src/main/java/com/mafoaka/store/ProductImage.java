package com.mafoaka.store;

import java.util.UUID;
import jakarta.persistence.*;

/** One photo of a product; position 0 is the cover (also kept on Product.imageKey for cards). */
@Entity @Table(name = "product_image")
public class ProductImage {
    @Id @GeneratedValue(strategy = GenerationType.UUID) UUID id;
    UUID productId;
    String imageKey;
    int position;

    protected ProductImage() {}
    ProductImage(UUID productId, String imageKey, int position) { this.productId = productId; this.imageKey = imageKey; this.position = position; }

    public String getImageKey() { return imageKey; }
    public String getThumbUrl() { return "/img/" + imageKey + "/thumb"; }
    public String getFullUrl() { return "/img/" + imageKey + "/full"; }
}
