package com.mafoaka.store.endpoint.rest.validator;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;

import com.mafoaka.store.endpoint.rest.model.product.CreateProductActions;
import com.mafoaka.store.endpoint.rest.validator.product.ProductActionsValidator;
import com.mafoaka.store.exception.BadRequestException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ProductActionsValidatorTest {
    private final ProductActionsValidator validator = new ProductActionsValidator();

    private String message(CreateProductActions request) { return assertThrows(BadRequestException.class, () -> validator.validate(request)).getMessage(); }

    @Test void acceptsEachActionInAnyCaseWithOneToAHundredIds() {
        for (String action : List.of("unlist", "RELIST", " Delete ")) assertDoesNotThrow(() -> validator.validate(new CreateProductActions(action, List.of(randomUUID()))));
        assertDoesNotThrow(() -> validator.validate(new CreateProductActions("delete", IntStream.range(0, 100).mapToObj(i -> randomUUID()).toList())));
    }

    @Test void rejectsAMissingRequestAnUnknownActionAndABadIdList() {
        assertEquals("The actions are required.", message(null));
        assertEquals("Action must be unlist, relist, archive, restore or delete.", message(new CreateProductActions(null, List.of(randomUUID()))));
        assertEquals("Action must be unlist, relist, archive, restore or delete.", message(new CreateProductActions("hide", List.of(randomUUID()))));
        String ids = "Send between 1 and 100 product ids.";
        assertEquals(ids, message(new CreateProductActions("delete", null)));
        assertEquals(ids, message(new CreateProductActions("delete", List.of())));
        assertEquals(ids, message(new CreateProductActions("delete", Arrays.asList(randomUUID(), null))));
        assertEquals(ids, message(new CreateProductActions("delete", IntStream.range(0, 101).mapToObj(i -> randomUUID()).toList())));
    }
}
