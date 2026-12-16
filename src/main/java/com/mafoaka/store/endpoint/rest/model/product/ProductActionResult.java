package com.mafoaka.store.endpoint.rest.model.product;

import java.util.UUID;

public record ProductActionResult(UUID productId, String action, int status, Product product, String message) { }
