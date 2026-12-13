package com.mafoaka.store.endpoint.rest.model.order;

import java.time.Instant;

public record Download(String productName, String fileName, String url, Instant expiresAt, boolean used) { }
