package com.mafoaka.store.endpoint.rest.model.product;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProductPurge(Instant archivedBefore, List<UUID> productIds) { }
