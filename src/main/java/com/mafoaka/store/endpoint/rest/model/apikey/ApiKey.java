package com.mafoaka.store.endpoint.rest.model.apikey;

import java.time.Instant;
import java.util.UUID;

public record ApiKey(UUID id, String name, String hint, Instant createdAt, Instant revokedAt) { }
