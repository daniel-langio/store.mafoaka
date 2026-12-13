package com.mafoaka.store.model.order;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** One single-use, expiring download link of a purchased file, armed (expiresAt set) once the order is paid. The names are a snapshot that survives the seller deleting the product. */
@Entity
public class Download {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private final UUID id;
    private final String token;
    private final UUID orderId;
    private final String productName;
    private final String fileKey;
    private final String fileName;
    private final Instant expiresAt;
    private final boolean used;

    protected Download() {
        this.id = null;
        this.token = null;
        this.orderId = null;
        this.productName = null;
        this.fileKey = null;
        this.fileName = null;
        this.expiresAt = null;
        this.used = false;
    }

    private Download(Builder b) {
        this.id = b.id;
        this.token = b.token;
        this.orderId = b.orderId;
        this.productName = b.productName;
        this.fileKey = b.fileKey;
        this.fileName = b.fileName;
        this.expiresAt = b.expiresAt;
        this.used = b.used;
    }

    public static Builder builder() { return new Builder(); }

    public Builder toBuilder() { return new Builder(this); }

    public UUID id() { return id; }
    public String token() { return token; }
    public UUID orderId() { return orderId; }
    public String productName() { return productName; }
    public String fileKey() { return fileKey; }
    public String fileName() { return fileName; }
    public Instant expiresAt() { return expiresAt; }
    public boolean used() { return used; }

    public boolean usable() { return !used && expiresAt != null && expiresAt.isAfter(Instant.now()); }

    @Override public boolean equals(Object o) { return o instanceof Download other && id != null && id.equals(other.id); }
    @Override public int hashCode() { return getClass().hashCode(); }

    public static final class Builder {
        private UUID id;
        private String token;
        private UUID orderId;
        private String productName;
        private String fileKey;
        private String fileName;
        private Instant expiresAt;
        private boolean used;

        private Builder() { }

        private Builder(Download s) {
            this.id = s.id;
            this.token = s.token;
            this.orderId = s.orderId;
            this.productName = s.productName;
            this.fileKey = s.fileKey;
            this.fileName = s.fileName;
            this.expiresAt = s.expiresAt;
            this.used = s.used;
        }

        public Builder id(UUID id) { this.id = id; return this; }
        public Builder token(String token) { this.token = token; return this; }
        public Builder orderId(UUID orderId) { this.orderId = orderId; return this; }
        public Builder productName(String productName) { this.productName = productName; return this; }
        public Builder fileKey(String fileKey) { this.fileKey = fileKey; return this; }
        public Builder fileName(String fileName) { this.fileName = fileName; return this; }
        public Builder expiresAt(Instant expiresAt) { this.expiresAt = expiresAt; return this; }
        public Builder used(boolean used) { this.used = used; return this; }

        public Download build() { return new Download(this); }
    }
}
