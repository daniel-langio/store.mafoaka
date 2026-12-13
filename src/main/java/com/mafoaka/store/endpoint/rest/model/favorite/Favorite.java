package com.mafoaka.store.endpoint.rest.model.favorite;

import com.mafoaka.store.endpoint.rest.model.product.Product;
import java.util.UUID;

public record Favorite(UUID productId, Product product) { }
