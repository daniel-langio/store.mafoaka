package com.mafoaka.store;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    String name;
    String category;
    @Column(length = 2000) String description;
    String imageKey; // UUID of the stored photo, null = coloured placeholder
    Long ownerId; // null = sold by the store itself
    boolean digital; // digital = instant download, no shipping
    String color; // swatch hex, stands in for a photo
    BigDecimal price;

    protected Product() {}
    Product(String name, String category, boolean digital, String color, String price, Long ownerId) {
        this(name, category, digital, color, price);
        this.ownerId = ownerId;
    }
    Product(String name, String category, boolean digital, String color, String price) {
        this.digital = digital; this.name = name; this.category = category; this.color = color; this.price = new BigDecimal(price);
    }
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public String getImageKey() { return imageKey; }
    public String getThumbUrl() { return imageKey == null ? null : "/img/" + imageKey + "/thumb"; }
    public String getFullUrl() { return imageKey == null ? null : "/img/" + imageKey + "/full"; }
    public Long getOwnerId() { return ownerId; }
    public boolean isDigital() { return digital; }
    public String getColor() { return color; }
    public BigDecimal getPrice() { return price; }
}
