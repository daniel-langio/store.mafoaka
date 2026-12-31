package com.mafoaka.store.model.product;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private final UUID id;
    private final String name;
    private final String category;
    @Column(length = 2000) private final String description;
    private final String imageKey;
    private final UUID ownerId;
    private final boolean digital;
    @Column(length = 2000) private final String deliveryText;
    private final String fileKey;
    private final String fileName;
    private final String color;
    private final BigDecimal price;
    private final boolean listed;
    private final Instant archivedAt;
    @Column(length = 2048) private final String sourceUrl;
    @Column(length = 2048) private final String coverUrl;
    @Column(length = 80) private final String slug;
    private final String videoKey;
    @Column(length = 2048) private final String videoUrl;

    protected Product() {
        this.id = null;
        this.name = null;
        this.category = null;
        this.description = null;
        this.imageKey = null;
        this.ownerId = null;
        this.digital = false;
        this.deliveryText = null;
        this.fileKey = null;
        this.fileName = null;
        this.color = null;
        this.price = null;
        this.listed = false;
        this.archivedAt = null;
        this.sourceUrl = null;
        this.coverUrl = null;
        this.slug = null;
        this.videoKey = null;
        this.videoUrl = null;
    }

    private Product(Builder b) {
        this.id = b.id;
        this.name = b.name;
        this.category = b.category;
        this.description = b.description;
        this.imageKey = b.imageKey;
        this.ownerId = b.ownerId;
        this.digital = b.digital;
        this.deliveryText = b.deliveryText;
        this.fileKey = b.fileKey;
        this.fileName = b.fileName;
        this.color = b.color;
        this.price = b.price;
        this.listed = b.listed;
        this.archivedAt = b.archivedAt;
        this.sourceUrl = b.sourceUrl;
        this.coverUrl = b.coverUrl;
        this.slug = b.slug;
        this.videoKey = b.videoKey;
        this.videoUrl = b.videoUrl;
    }

    public static Builder builder() { return new Builder(); }

    public Builder toBuilder() { return new Builder(this); }

    public UUID id() { return id; }
    public String name() { return name; }
    public String category() { return category; }
    public String description() { return description; }
    public String imageKey() { return imageKey; }
    public UUID ownerId() { return ownerId; }
    public boolean digital() { return digital; }
    public String deliveryText() { return deliveryText; }
    public String fileKey() { return fileKey; }
    public String fileName() { return fileName; }
    public String color() { return color; }
    public BigDecimal price() { return price; }
    public boolean listed() { return listed; }
    public Instant archivedAt() { return archivedAt; }
    public String sourceUrl() { return sourceUrl; }
    /** The image link of the cover when the first photo is a link rather than an upload. */
    public String coverUrl() { return coverUrl; }

    /** An archived product is hidden like an unlisted one and deleted once its archive time is over. */
    public boolean archived() { return archivedAt != null; }

    public LocalDate archivedDate() { return archivedAt == null ? null : archivedAt.atZone(ZoneOffset.UTC).toLocalDate(); }

    public String thumbUrl() { return imageKey == null ? coverUrl : "/img/" + imageKey + "/thumb"; }

    public String slug() { return slug; }

    public String videoKey() { return videoKey; }

    public String videoUrl() { return videoUrl; }

    public String fullUrl() { return imageKey == null ? coverUrl : "/img/" + imageKey + "/full"; }

    @Override public boolean equals(Object o) { return o instanceof Product other && id != null && id.equals(other.id); }
    @Override public int hashCode() { return getClass().hashCode(); }

    public static final class Builder {
        private UUID id;
        private String name;
        private String category;
        private String description;
        private String imageKey;
        private UUID ownerId;
        private boolean digital;
        private String deliveryText;
        private String fileKey;
        private String fileName;
        private String color;
        private BigDecimal price;
        private boolean listed = true;
        private Instant archivedAt;
        private String sourceUrl;
        private String coverUrl;
        private String slug;
        private String videoKey;
        private String videoUrl;

        private Builder() { }

        private Builder(Product s) {
            this.id = s.id;
            this.name = s.name;
            this.category = s.category;
            this.description = s.description;
            this.imageKey = s.imageKey;
            this.ownerId = s.ownerId;
            this.digital = s.digital;
            this.deliveryText = s.deliveryText;
            this.fileKey = s.fileKey;
            this.fileName = s.fileName;
            this.color = s.color;
            this.price = s.price;
            this.listed = s.listed;
            this.archivedAt = s.archivedAt;
            this.sourceUrl = s.sourceUrl;
            this.coverUrl = s.coverUrl;
            this.slug = s.slug;
            this.videoKey = s.videoKey;
            this.videoUrl = s.videoUrl;
        }

        public Builder id(UUID id) { this.id = id; return this; }
        public Builder name(String name) { this.name = name; return this; }
        public Builder category(String category) { this.category = category; return this; }
        public Builder description(String description) { this.description = description; return this; }
        public Builder imageKey(String imageKey) { this.imageKey = imageKey; return this; }
        public Builder ownerId(UUID ownerId) { this.ownerId = ownerId; return this; }
        public Builder digital(boolean digital) { this.digital = digital; return this; }
        public Builder deliveryText(String deliveryText) { this.deliveryText = deliveryText; return this; }
        public Builder fileKey(String fileKey) { this.fileKey = fileKey; return this; }
        public Builder fileName(String fileName) { this.fileName = fileName; return this; }
        public Builder color(String color) { this.color = color; return this; }
        public Builder price(BigDecimal price) { this.price = price; return this; }
        public Builder listed(boolean listed) { this.listed = listed; return this; }
        public Builder archivedAt(Instant archivedAt) { this.archivedAt = archivedAt; return this; }
        public Builder sourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; return this; }
        public Builder coverUrl(String coverUrl) { this.coverUrl = coverUrl; return this; }

        public Builder slug(String slug) { this.slug = slug; return this; }
        public Builder videoKey(String videoKey) { this.videoKey = videoKey; return this; }
        public Builder videoUrl(String videoUrl) { this.videoUrl = videoUrl; return this; }
        public Product build() { return new Product(this); }
    }
}
