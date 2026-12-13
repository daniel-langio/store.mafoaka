package com.mafoaka.store.model.article;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
public class Article {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private final UUID id;
    private final UUID authorId;
    private final String title;
    @Column(columnDefinition = "text") private final String body;
    private final String category;
    private final String coverKey;
    @Enumerated(EnumType.STRING) private final ArticleStatus status;
    private final Instant createdAt;
    private final Instant publishedAt;
    private final Instant updatedAt;

    protected Article() {
        this.id = null;
        this.authorId = null;
        this.title = null;
        this.body = null;
        this.category = null;
        this.coverKey = null;
        this.status = null;
        this.createdAt = null;
        this.publishedAt = null;
        this.updatedAt = null;
    }

    private Article(Builder b) {
        this.id = b.id;
        this.authorId = b.authorId;
        this.title = b.title;
        this.body = b.body;
        this.category = b.category;
        this.coverKey = b.coverKey;
        this.status = b.status;
        this.createdAt = b.createdAt;
        this.publishedAt = b.publishedAt;
        this.updatedAt = b.updatedAt;
    }

    public static Builder builder() { return new Builder(); }

    public Builder toBuilder() { return new Builder(this); }

    public UUID id() { return id; }
    public UUID authorId() { return authorId; }
    public String title() { return title; }
    public String body() { return body; }
    public String category() { return category; }
    public String coverKey() { return coverKey; }
    public ArticleStatus status() { return status; }
    public Instant createdAt() { return createdAt; }
    public Instant publishedAt() { return publishedAt; }
    public Instant updatedAt() { return updatedAt; }

    public String thumbUrl() { return coverKey == null ? null : "/img/" + coverKey + "/thumb"; }

    public String fullUrl() { return coverKey == null ? null : "/img/" + coverKey + "/full"; }

    @Override public boolean equals(Object o) { return o instanceof Article other && id != null && id.equals(other.id); }
    @Override public int hashCode() { return getClass().hashCode(); }

    public static final class Builder {
        private UUID id;
        private UUID authorId;
        private String title;
        private String body;
        private String category;
        private String coverKey;
        private ArticleStatus status = ArticleStatus.DRAFT;
        private Instant createdAt = Instant.now();
        private Instant publishedAt;
        private Instant updatedAt = Instant.now();

        private Builder() { }

        private Builder(Article s) {
            this.id = s.id;
            this.authorId = s.authorId;
            this.title = s.title;
            this.body = s.body;
            this.category = s.category;
            this.coverKey = s.coverKey;
            this.status = s.status;
            this.createdAt = s.createdAt;
            this.publishedAt = s.publishedAt;
            this.updatedAt = s.updatedAt;
        }

        public Builder id(UUID id) { this.id = id; return this; }
        public Builder authorId(UUID authorId) { this.authorId = authorId; return this; }
        public Builder title(String title) { this.title = title; return this; }
        public Builder body(String body) { this.body = body; return this; }
        public Builder category(String category) { this.category = category; return this; }
        public Builder coverKey(String coverKey) { this.coverKey = coverKey; return this; }
        public Builder status(ArticleStatus status) { this.status = status; return this; }
        public Builder createdAt(Instant createdAt) { this.createdAt = createdAt; return this; }
        public Builder publishedAt(Instant publishedAt) { this.publishedAt = publishedAt; return this; }
        public Builder updatedAt(Instant updatedAt) { this.updatedAt = updatedAt; return this; }

        public Article build() { return new Article(this); }
    }
}
