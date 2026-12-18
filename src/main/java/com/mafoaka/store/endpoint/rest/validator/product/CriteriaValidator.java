package com.mafoaka.store.endpoint.rest.validator.product;

import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.model.product.ProductAttribute;
import java.util.List;
import org.springframework.stereotype.Component;

/** The `f` parameters of a product list: `category:Toys`, `-seller:zed`. */
@Component
public class CriteriaValidator {
    private static final int MAX_CRITERIA = 20;
    private static final int MAX_VALUE = 100;

    public void validate(List<String> tokens) {
        if (tokens == null) return;
        if (tokens.size() > MAX_CRITERIA) throw new BadRequestException("Send at most " + MAX_CRITERIA + " filters.");
        tokens.forEach(this::validate);
    }

    private void validate(String token) {
        String criterion = token == null ? "" : token.trim();
        String body = criterion.startsWith("-") ? criterion.substring(1) : criterion;
        int colon = body.indexOf(':');
        if (colon < 0) throw new BadRequestException("A filter is written attribute:value, with a leading - to exclude: \"" + criterion + "\" is not.");
        String key = body.substring(0, colon), value = body.substring(colon + 1).trim();
        if (ProductAttribute.byKey(key).isEmpty()) throw new BadRequestException("Filter attribute \"" + key + "\" is unknown: use category, seller, digital or color.");
        if (value.isEmpty() || value.length() > MAX_VALUE) throw new BadRequestException("The value of filter \"" + key + "\" must be 1 to " + MAX_VALUE + " characters.");
        if (ProductAttribute.byKey(key).get() == ProductAttribute.DIGITAL && !value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false"))
            throw new BadRequestException("The value of filter \"digital\" must be true or false.");
    }
}
