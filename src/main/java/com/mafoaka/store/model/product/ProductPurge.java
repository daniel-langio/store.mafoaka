package com.mafoaka.store.model.product;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The products deleted because they were archived before the given moment. */
public record ProductPurge(Instant archivedBefore, List<UUID> productIds) { }
