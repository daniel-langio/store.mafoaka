package com.mafoaka.store;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    String name;
    String category;
    String color; // swatch hex, stands in for a photo
    BigDecimal price;

    protected Product() {}
    Product(String name, String category, String color, String price) {
        this.name = name; this.category = category; this.color = color; this.price = new BigDecimal(price);
    }
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getColor() { return color; }
    public BigDecimal getPrice() { return price; }
}
