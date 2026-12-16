package com.mafoaka.store.endpoint.rest.mapper;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;

import com.mafoaka.store.endpoint.rest.model.product.CreateProductActions;
import com.mafoaka.store.endpoint.rest.model.product.ProductActionResult;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.product.ProductAction;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProductActionMapperTest {
    private final ProductActionMapper mapper = new ProductActionMapper();

    @Test void readsTheActionInAnyCase() {
        assertEquals(ProductAction.RELIST, mapper.toDomain(new CreateProductActions(" relist ", List.of(randomUUID()))));
    }

    @Test void aResultCarriesItsCodeAndItsMessage() {
        UUID id = randomUUID();
        assertEquals(new ProductActionResult(id, "DELETE", 200, null, null), mapper.toRest(new com.mafoaka.store.model.product.ProductActionResult(id, ProductAction.DELETE, null, null), null));
        assertEquals(new ProductActionResult(id, "DELETE", 403, null, "No."),
                mapper.toRest(new com.mafoaka.store.model.product.ProductActionResult(id, ProductAction.DELETE, null, new ForbiddenException("No.")), null));
        assertEquals(new ProductActionResult(id, "UNLIST", 404, null, "Gone."),
                mapper.toRest(new com.mafoaka.store.model.product.ProductActionResult(id, ProductAction.UNLIST, null, new NotFoundException("Gone.")), null));
    }
}
