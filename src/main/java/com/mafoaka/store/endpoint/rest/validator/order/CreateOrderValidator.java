package com.mafoaka.store.endpoint.rest.validator.order;

import com.mafoaka.store.endpoint.rest.model.order.CreateOrder;
import com.mafoaka.store.exception.BadRequestException;
import org.springframework.stereotype.Component;

@Component
public class CreateOrderValidator {
    public void validate(CreateOrder order) {
        if (order == null || order.name() == null || order.name().isBlank() || order.email() == null || !order.email().matches("^[^@\\s]+@[^@\\s]+$"))
            throw new BadRequestException("Add items and enter a valid name and email.");
    }
}
