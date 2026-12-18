package com.mafoaka.store.endpoint.rest.mapper;

import com.mafoaka.store.model.product.Criterion;
import com.mafoaka.store.model.product.ProductAttribute;
import java.util.List;
import org.springframework.stereotype.Component;

/** Reads `f` parameters already checked by CriteriaValidator. */
@Component
public class CriterionMapper {
    public List<Criterion> toDomain(List<String> tokens) {
        return tokens == null ? List.of() : tokens.stream().map(String::trim).distinct().map(this::toDomain).toList();
    }

    private Criterion toDomain(String token) {
        boolean exclude = token.startsWith("-");
        String body = exclude ? token.substring(1) : token;
        int colon = body.indexOf(':');
        return new Criterion(ProductAttribute.byKey(body.substring(0, colon)).orElseThrow(), body.substring(colon + 1).trim(), exclude);
    }
}
