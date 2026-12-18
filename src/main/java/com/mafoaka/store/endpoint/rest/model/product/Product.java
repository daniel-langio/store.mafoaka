package com.mafoaka.store.endpoint.rest.model.product;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Product(UUID id, String name, String category, String description, long price, boolean digital, String color, UUID ownerId,
                      List<Photo> photos, String fileName, boolean listed, Instant archivedAt, String sourceUrl) { }
