package com.mafoaka.store.endpoint.rest.validator.cart;

import com.mafoaka.store.endpoint.rest.model.cart.CreateCartItem;
import com.mafoaka.store.exception.BadRequestException;
import org.springframework.stereotype.Component;

@Component
public class CreateCartItemValidator {
    public void validate(CreateCartItem item) {
        if (item == null || item.productId() == null) throw new BadRequestException("productId is required.");
    }
}
