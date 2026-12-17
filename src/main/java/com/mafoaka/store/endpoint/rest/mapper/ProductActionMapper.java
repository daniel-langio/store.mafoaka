package com.mafoaka.store.endpoint.rest.mapper;

import com.mafoaka.store.endpoint.rest.model.product.CreateProductActions;
import com.mafoaka.store.endpoint.rest.model.product.Product;
import com.mafoaka.store.endpoint.rest.model.product.ProductActionResult;
import com.mafoaka.store.endpoint.rest.model.product.ProductPurge;
import com.mafoaka.store.model.product.ProductAction;
import org.springframework.stereotype.Component;

@Component
public class ProductActionMapper {
    public ProductAction toDomain(CreateProductActions request) { return ProductAction.valueOf(request.action().trim().toUpperCase()); }

    public ProductPurge toRest(com.mafoaka.store.model.product.ProductPurge purge) { return new ProductPurge(purge.archivedBefore(), purge.productIds()); }

    public ProductActionResult toRest(com.mafoaka.store.model.product.ProductActionResult result, Product product) {
        return new ProductActionResult(result.productId(), result.action().name(), result.error() == null ? 200 : result.error().status().value(), product,
                result.error() == null ? null : result.error().getMessage());
    }
}
