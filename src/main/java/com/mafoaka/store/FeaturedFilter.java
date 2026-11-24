package com.mafoaka.store;

import java.util.UUID;
import jakarta.persistence.*;

/** A nav filter shown in the header; `category` is matched against Product.category. */
@Entity
public class FeaturedFilter {
    @Id @GeneratedValue(strategy = GenerationType.UUID) UUID id;
    String label;
    String category;
    int position;

    protected FeaturedFilter() {}
    FeaturedFilter(String label, String category, int position) {
        this.label = label; this.category = category; this.position = position;
    }
    public String getLabel() { return label; }
    public String getCategory() { return category; }
}
