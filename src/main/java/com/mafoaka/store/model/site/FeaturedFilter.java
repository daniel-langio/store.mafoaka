package com.mafoaka.store.model.site;

import jakarta.persistence.*;
import java.util.UUID;

/** A nav filter shown in the header; category is matched against the product category. */
@Entity
public class FeaturedFilter {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private final UUID id;
    private final String label;
    private final String category;
    private final int position;

    protected FeaturedFilter() {
        this.id = null;
        this.label = null;
        this.category = null;
        this.position = 0;
    }

    private FeaturedFilter(Builder b) {
        this.id = b.id;
        this.label = b.label;
        this.category = b.category;
        this.position = b.position;
    }

    public static Builder builder() { return new Builder(); }

    public Builder toBuilder() { return new Builder(this); }

    public UUID id() { return id; }
    public String label() { return label; }
    public String category() { return category; }
    public int position() { return position; }

    @Override public boolean equals(Object o) { return o instanceof FeaturedFilter other && id != null && id.equals(other.id); }
    @Override public int hashCode() { return getClass().hashCode(); }

    public static final class Builder {
        private UUID id;
        private String label;
        private String category;
        private int position;

        private Builder() { }

        private Builder(FeaturedFilter s) {
            this.id = s.id;
            this.label = s.label;
            this.category = s.category;
            this.position = s.position;
        }

        public Builder id(UUID id) { this.id = id; return this; }
        public Builder label(String label) { this.label = label; return this; }
        public Builder category(String category) { this.category = category; return this; }
        public Builder position(int position) { this.position = position; return this; }

        public FeaturedFilter build() { return new FeaturedFilter(this); }
    }
}
