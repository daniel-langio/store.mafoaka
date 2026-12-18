package com.mafoaka.store.endpoint.rest.validator.product;

import com.mafoaka.store.endpoint.rest.model.product.UpdateProduct;
import com.mafoaka.store.exception.BadRequestException;
import org.springframework.stereotype.Component;

/** Checks the fields that are set with the limits of a creation. */
@Component
public class UpdateProductValidator {
    private final CreateProductValidator fields;

    public UpdateProductValidator(CreateProductValidator fields) { this.fields = fields; }

    public void validate(UpdateProduct product) {
        if (product == null) throw new BadRequestException("The change is required.");
        if (product.name() != null) fields.validateName(product.name());
        if (product.category() != null) fields.validateCategory(product.category());
        if (product.price() != null) fields.validatePrice(product.price());
        if (product.description() != null) fields.validateDescription(product.description());
        if (product.color() != null) fields.validateColor(product.color());
        if (product.sourceUrl() != null) fields.validateSourceUrl(product.sourceUrl());
    }
}
