package com.mafoaka.store;

import java.util.UUID;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.UUID) UUID id;
    String name;
    String category;
    @Column(length = 2000) String description;
    String imageKey; // UUID of the stored photo, null = coloured placeholder
    UUID ownerId; // null = sold by the store itself
    boolean digital; // digital = instant download, no shipping
    @Column(length = 2000) String delivery; // what a buyer of a digital product receives by email (link or instructions)
    String fileKey, fileName; // the downloadable file in GCS
    String color; // swatch hex, stands in for a photo
    BigDecimal price;

    protected Product() {}
    Product(String name, String category, boolean digital, String color, String price, UUID ownerId) {
        this(name, category, digital, color, price);
        this.ownerId = ownerId;
    }
    Product(String name, String category, boolean digital, String color, String price) {
        this.digital = digital; this.name = name; this.category = category; this.color = color; this.price = new BigDecimal(price);
    }
    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public String getImageKey() { return imageKey; }
    public String getThumbUrl() { return imageKey == null ? null : "/img/" + imageKey + "/thumb"; }
    public String getFullUrl() { return imageKey == null ? null : "/img/" + imageKey + "/full"; }
    public UUID getOwnerId() { return ownerId; }
    public boolean isDigital() { return digital; }
    public String getColor() { return color; }
    public BigDecimal getPrice() { return price; }
}
