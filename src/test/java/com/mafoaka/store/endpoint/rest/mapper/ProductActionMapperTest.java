package com.mafoaka.store.endpoint.rest.mapper;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;

import com.mafoaka.store.endpoint.rest.model.product.CreateProductActions;
import com.mafoaka.store.endpoint.rest.model.product.ProductActionResult;
import com.mafoaka.store.model.product.ProductAction;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProductActionMapperTest {
    private final ProductActionMapper mapper = new ProductActionMapper();

    @Test void readsTheActionInAnyCase() {
        assertEquals(ProductAction.RELIST, mapper.toDomain(new CreateProductActions(" relist ", List.of(randomUUID()))));
    }

    @Test void aResultIsDoneWhenItHasNoError() {
        UUID id = randomUUID();
        assertEquals(new ProductActionResult(id, "DELETE", true, null, null), mapper.toRest(new com.mafoaka.store.model.product.ProductActionResult(id, ProductAction.DELETE, null, null), null));
        assertEquals(new ProductActionResult(id, "DELETE", false, null, "No."), mapper.toRest(new com.mafoaka.store.model.product.ProductActionResult(id, ProductAction.DELETE, null, "No."), null));
    }
}
