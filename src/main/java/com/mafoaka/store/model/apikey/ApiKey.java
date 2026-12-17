package com.mafoaka.store.model.apikey;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** A bearer key of a user. Only the SHA-256 hash of the key is stored, and the first and last 4 characters to recognise it. */
@Entity @Table(name = "api_key")
public class ApiKey {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private final UUID id;
    private final UUID userId;
    private final String name;
    private final String hash;
    private final String hint;
    private final Instant createdAt;
    private final Instant revokedAt;

    protected ApiKey() {
        this.id = null;
        this.userId = null;
        this.name = null;
        this.hash = null;
        this.hint = null;
        this.createdAt = null;
        this.revokedAt = null;
    }

    private ApiKey(Builder b) {
        this.id = b.id;
        this.userId = b.userId;
        this.name = b.name;
        this.hash = b.hash;
        this.hint = b.hint;
        this.createdAt = b.createdAt;
        this.revokedAt = b.revokedAt;
    }

    public static Builder builder() { return new Builder(); }

    public Builder toBuilder() { return new Builder(this); }

    public UUID id() { return id; }
    public UUID userId() { return userId; }
    public String name() { return name; }
    public String hash() { return hash; }
    public String hint() { return hint; }
    public Instant createdAt() { return createdAt; }
    public Instant revokedAt() { return revokedAt; }

    public boolean revoked() { return revokedAt != null; }

    @Override public boolean equals(Object o) { return o instanceof ApiKey other && id != null && id.equals(other.id); }
    @Override public int hashCode() { return getClass().hashCode(); }

    public static final class Builder {
        private UUID id;
        private UUID userId;
        private String name;
        private String hash;
        private String hint;
        private Instant createdAt = Instant.now();
        private Instant revokedAt;

        private Builder() { }

        private Builder(ApiKey s) {
            this.id = s.id;
            this.userId = s.userId;
            this.name = s.name;
            this.hash = s.hash;
            this.hint = s.hint;
            this.createdAt = s.createdAt;
            this.revokedAt = s.revokedAt;
        }

        public Builder id(UUID id) { this.id = id; return this; }
        public Builder userId(UUID userId) { this.userId = userId; return this; }
        public Builder name(String name) { this.name = name; return this; }
        public Builder hash(String hash) { this.hash = hash; return this; }
        public Builder hint(String hint) { this.hint = hint; return this; }
        public Builder createdAt(Instant createdAt) { this.createdAt = createdAt; return this; }
        public Builder revokedAt(Instant revokedAt) { this.revokedAt = revokedAt; return this; }

        public ApiKey build() { return new ApiKey(this); }
    }
}
