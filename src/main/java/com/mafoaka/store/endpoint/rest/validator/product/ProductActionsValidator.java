package com.mafoaka.store.endpoint.rest.validator.product;

import com.mafoaka.store.endpoint.rest.model.product.CreateProductActions;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.model.product.ProductAction;
import java.util.Arrays;
import java.util.Objects;
import org.springframework.stereotype.Component;

@Component
public class ProductActionsValidator {
    private static final int MAX_PRODUCTS = 100;

    public void validate(CreateProductActions request) {
        if (request == null) throw new BadRequestException("The actions are required.");
        if (Arrays.stream(ProductAction.values()).noneMatch(action -> action.name().equalsIgnoreCase(request.action() == null ? "" : request.action().trim())))
            throw new BadRequestException("Action must be unlist, relist, archive, restore or delete.");
        if (request.productIds() == null || request.productIds().isEmpty() || request.productIds().size() > MAX_PRODUCTS || request.productIds().stream().anyMatch(Objects::isNull))
            throw new BadRequestException("Send between 1 and " + MAX_PRODUCTS + " product ids.");
    }
}
