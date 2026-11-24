package com.mafoaka.store;

import java.util.UUID;
import jakarta.persistence.*;

/** Single-row table (id = 1): admin-editable top bar and hero section. */
@Entity
public class SiteSettings {
    static final long ID = 1L;

    @Id Long id = ID;
    String barText = "FREE SHIPPING OVER $150";
    boolean barEnabled = true;
    boolean heroProduct; // false = text hero, true = showcase `heroProductId`
    String heroTitle = "Everything, Well Made";
    String heroSubtitle = "PHYSICAL · DIGITAL";
    UUID heroProductId;

    public String getBarText() { return barText; }
    public boolean isBarEnabled() { return barEnabled; }
    public boolean isHeroProduct() { return heroProduct; }
    public String getHeroTitle() { return heroTitle; }
    public String getHeroSubtitle() { return heroSubtitle; }
    public UUID getHeroProductId() { return heroProductId; }
}
