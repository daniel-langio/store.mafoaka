package com.mafoaka.store.endpoint.rest.model.cart;

import com.mafoaka.store.endpoint.rest.model.product.Product;
import java.util.UUID;

public record CartItem(UUID productId, Product product, int quantity, long subtotal) { }
