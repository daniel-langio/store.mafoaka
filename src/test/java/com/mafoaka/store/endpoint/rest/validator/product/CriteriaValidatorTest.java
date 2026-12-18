package com.mafoaka.store.endpoint.rest.validator.product;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.mafoaka.store.endpoint.rest.mapper.CriterionMapper;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.model.product.Criterion;
import com.mafoaka.store.model.product.ProductAttribute;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class CriteriaValidatorTest {
    private final CriteriaValidator validator = new CriteriaValidator();

    private String refused(String token) { return assertThrows(BadRequestException.class, () -> validator.validate(Collections.singletonList(token))).getMessage(); }

    @Test void acceptsKnownAttributesIncludedOrExcluded() {
        assertDoesNotThrow(() -> validator.validate(null));
        assertDoesNotThrow(() -> validator.validate(List.of("category:Toys", "-seller:zed", "digital:TRUE", " color:#89b2c4 ")));
    }

    @Test void refusesEachMalformedFilterWithItsCause() {
        assertEquals("A filter is written attribute:value, with a leading - to exclude: \"Toys\" is not.", refused("Toys"));
        assertEquals("A filter is written attribute:value, with a leading - to exclude: \"\" is not.", refused(null));
        assertEquals("Filter attribute \"price\" is unknown: use category, seller, digital or color.", refused("price:3"));
        assertEquals("The value of filter \"category\" must be 1 to 100 characters.", refused("category: "));
        assertEquals("The value of filter \"category\" must be 1 to 100 characters.", refused("category:" + "x".repeat(101)));
        assertEquals("The value of filter \"digital\" must be true or false.", refused("digital:yes"));
        assertEquals("Send at most 20 filters.", assertThrows(BadRequestException.class, () -> validator.validate(Collections.nCopies(21, "category:a"))).getMessage());
    }

    @Test void theMapperReadsTheFiltersOnceEach() {
        assertEquals(List.of(new Criterion(ProductAttribute.CATEGORY, "Toys", false), new Criterion(ProductAttribute.SELLER, "zed", true)),
                new CriterionMapper().toDomain(List.of(" category:Toys ", "-Seller: zed", "category:Toys")));
        assertEquals(List.of(), new CriterionMapper().toDomain(null));
    }

    @Test void aCriterionWritesItsTokenAndInverts() {
        Criterion excluded = new Criterion(ProductAttribute.SELLER, "zed", true);
        assertEquals("-seller:zed", excluded.token());
        assertEquals("seller:zed", excluded.inverted().token());
    }
}
