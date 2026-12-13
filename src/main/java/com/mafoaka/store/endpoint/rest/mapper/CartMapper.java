package com.mafoaka.store.endpoint.rest.mapper;

import com.mafoaka.store.endpoint.rest.model.cart.CartItem;
import com.mafoaka.store.endpoint.rest.model.product.Product;
import com.mafoaka.store.model.cart.CartLine;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

@Component
public class CartMapper {
    public CartItem toRest(CartLine line, Product product) {
        return new CartItem(product.id(), product, line.quantity(), line.subtotal().setScale(0, RoundingMode.HALF_UP).longValue());
    }
}
