package com.mafoaka.store.model.cart;

import com.mafoaka.store.model.product.Product;
import java.math.BigDecimal;

public record CartLine(Product product, int quantity) {
    public BigDecimal subtotal() { return product.price().multiply(BigDecimal.valueOf(quantity)); }
}
