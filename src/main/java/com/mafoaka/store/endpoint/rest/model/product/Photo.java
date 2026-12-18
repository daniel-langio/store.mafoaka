package com.mafoaka.store.endpoint.rest.model.product;

import java.util.UUID;

public record Photo(UUID id, String imageKey, String externalUrl, String thumbUrl, String fullUrl) { }
