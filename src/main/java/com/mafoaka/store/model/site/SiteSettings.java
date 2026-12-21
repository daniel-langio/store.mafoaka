package com.mafoaka.store.model.site;

import jakarta.persistence.*;
import java.util.UUID;

/** Single-row table: admin-editable top bar and hero section; a product hero showcases heroProductId. */
@Entity
public class SiteSettings {
    @Id private final Long id;
    private final String barText;
    private final boolean barEnabled;
    private final boolean heroEnabled;
    private final boolean heroProduct;
    private final String heroTitle;
    private final String heroSubtitle;
    private final UUID heroProductId;

    protected SiteSettings() {
        this.id = null;
        this.barText = null;
        this.barEnabled = false;
        this.heroEnabled = true;
        this.heroProduct = false;
        this.heroTitle = null;
        this.heroSubtitle = null;
        this.heroProductId = null;
    }

    private SiteSettings(Builder b) {
        this.id = b.id;
        this.barText = b.barText;
        this.barEnabled = b.barEnabled;
        this.heroEnabled = b.heroEnabled;
        this.heroProduct = b.heroProduct;
        this.heroTitle = b.heroTitle;
        this.heroSubtitle = b.heroSubtitle;
        this.heroProductId = b.heroProductId;
    }

    public static Builder builder() { return new Builder(); }

    public Builder toBuilder() { return new Builder(this); }

    public Long id() { return id; }
    public String barText() { return barText; }
    public boolean barEnabled() { return barEnabled; }
    public boolean heroEnabled() { return heroEnabled; }
    public boolean heroProduct() { return heroProduct; }
    public String heroTitle() { return heroTitle; }
    public String heroSubtitle() { return heroSubtitle; }
    public UUID heroProductId() { return heroProductId; }

    @Override public boolean equals(Object o) { return o instanceof SiteSettings other && id != null && id.equals(other.id); }
    @Override public int hashCode() { return getClass().hashCode(); }

    public static final class Builder {
        private Long id = 1L;
        private String barText = "FREE SHIPPING OVER $150";
        private boolean barEnabled = true;
        private boolean heroEnabled = true;
        private boolean heroProduct;
        private String heroTitle = "Everything, Well Made";
        private String heroSubtitle = "PHYSICAL · DIGITAL";
        private UUID heroProductId;

        private Builder() { }

        private Builder(SiteSettings s) {
            this.id = s.id;
            this.barText = s.barText;
            this.barEnabled = s.barEnabled;
            this.heroEnabled = s.heroEnabled;
            this.heroProduct = s.heroProduct;
            this.heroTitle = s.heroTitle;
            this.heroSubtitle = s.heroSubtitle;
            this.heroProductId = s.heroProductId;
        }

        public Builder id(Long id) { this.id = id; return this; }
        public Builder barText(String barText) { this.barText = barText; return this; }
        public Builder barEnabled(boolean barEnabled) { this.barEnabled = barEnabled; return this; }
        public Builder heroEnabled(boolean heroEnabled) { this.heroEnabled = heroEnabled; return this; }
        public Builder heroProduct(boolean heroProduct) { this.heroProduct = heroProduct; return this; }
        public Builder heroTitle(String heroTitle) { this.heroTitle = heroTitle; return this; }
        public Builder heroSubtitle(String heroSubtitle) { this.heroSubtitle = heroSubtitle; return this; }
        public Builder heroProductId(UUID heroProductId) { this.heroProductId = heroProductId; return this; }

        public SiteSettings build() { return new SiteSettings(this); }
    }
}
