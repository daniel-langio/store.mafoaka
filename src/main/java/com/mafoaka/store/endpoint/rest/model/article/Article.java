package com.mafoaka.store.endpoint.rest.model.article;

import java.time.Instant;
import java.util.UUID;

public record Article(UUID id, UUID authorId, String title, String category, String body, String excerpt, int readingMinutes, String coverUrl, String status,
                      Instant createdAt, Instant publishedAt, Instant updatedAt) { }
