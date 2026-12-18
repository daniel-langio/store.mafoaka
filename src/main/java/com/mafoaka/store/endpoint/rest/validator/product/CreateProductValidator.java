package com.mafoaka.store.endpoint.rest.validator.product;

import com.mafoaka.store.endpoint.rest.model.product.CreateProduct;
import com.mafoaka.store.exception.BadRequestException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class CreateProductValidator {
    private static final List<String> COLORS = List.of("#89b2c4", "#8cbfb5", "#ded9cb", "#e1d1d2", "#de6137", "#284c60", "#af272f", "#24292a");
    private static final BigDecimal MIN_PRICE = new BigDecimal("300"), MAX_PRICE = new BigDecimal("100000000");
    private static final int MAX_PHOTOS = 6, MAX_SOURCE_URL = 2048;

    public List<String> colors() { return COLORS; }

    public void validate(CreateProduct product) {
        if (product == null) throw new BadRequestException("The product is required.");
        String name = trim(product.name()), category = trim(product.category());
        if (name.isEmpty() || name.length() > 120) throw new BadRequestException("Name must be 1-120 characters.");
        if (category.isEmpty() || category.length() > 40) throw new BadRequestException("Category must be 1-40 characters.");
        if (product.price() == null || product.price().compareTo(MIN_PRICE) < 0 || product.price().compareTo(MAX_PRICE) > 0)
            throw new BadRequestException("Price must be between 300 and 100 000 000 Ar.");
        if (trim(product.delivery()).length() > 2000) throw new BadRequestException("The message to the buyer is limited to 2000 characters.");
        if (trim(product.description()).length() > 2000) throw new BadRequestException("Description is limited to 2000 characters.");
        if (!COLORS.contains(product.color())) throw new BadRequestException("Pick one of the colors.");
        if (product.photos() != null && product.photos().stream().filter(photo -> !photo.isEmpty()).count() > MAX_PHOTOS)
            throw new BadRequestException("You can add up to " + MAX_PHOTOS + " photos.");
        if (!trim(product.sourceUrl()).isEmpty() && !isWebAddress(trim(product.sourceUrl())))
            throw new BadRequestException("Source URL must be an absolute http or https URL of at most 2048 characters.");
    }

    private boolean isWebAddress(String url) {
        if (url.length() > MAX_SOURCE_URL) return false;
        try {
            URI uri = new URI(url);
            return uri.isAbsolute() && List.of("http", "https").contains(uri.getScheme().toLowerCase()) && uri.getHost() != null;
        } catch (URISyntaxException e) {
            return false;
        }
    }

    private String trim(String text) { return text == null ? "" : text.trim(); }
}
