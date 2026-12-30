package com.mafoaka.store.endpoint.rest.model.order;

import java.time.Instant;
import java.util.UUID;

public record Order(UUID id, String status, long total, String customerName, String email, Instant createdAt, String payUrl, String deliveryText) { }
