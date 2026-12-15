package com.mafoaka.store.endpoint.rest.model.product;

import java.util.List;
import java.util.UUID;

public record CreateProductActions(String action, List<UUID> productIds) { }
