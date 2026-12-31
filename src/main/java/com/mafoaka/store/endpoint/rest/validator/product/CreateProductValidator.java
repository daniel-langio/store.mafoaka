package com.mafoaka.store.endpoint.rest.validator.product;

import com.mafoaka.store.endpoint.rest.model.product.CreateProduct;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.service.video.VideoResolver;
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
    private static final int MAX_PHOTOS = 6, MAX_URL = 2048;

    private final VideoResolver videos;

    public CreateProductValidator(VideoResolver videos) { this.videos = videos; }

    public List<String> colors() { return COLORS; }

    public void validate(CreateProduct product) {
        if (product == null) throw new BadRequestException("The product is required.");
        validateName(product.name());
        validateCategory(product.category());
        validatePrice(product.price());
        if (trim(product.deliveryText()).length() > 2000) throw new BadRequestException("The message to the buyer is limited to 2000 characters.");
        validateDescription(product.description());
        validateColor(product.color());
        long photos = product.photos() == null ? 0 : product.photos().stream().filter(photo -> !photo.isEmpty()).count();
        long links = product.photoLinks() == null ? 0 : product.photoLinks().stream().filter(link -> !trim(link).isEmpty()).count();
        if (photos + links > MAX_PHOTOS) throw new BadRequestException("You can add up to " + MAX_PHOTOS + " photos.");
        if (product.photoLinks() != null) product.photoLinks().stream().filter(link -> !trim(link).isEmpty()).forEach(this::validateImageLink);
        validateSourceUrl(product.sourceUrl());
        validateDigital(product);
        validateVideo(product);
    }

    private void validateDigital(CreateProduct product) {
        boolean hasFile = product.file() != null && !product.file().isEmpty();
        if (Boolean.TRUE.equals(product.digital()) && !hasFile) throw new BadRequestException("A digital product needs its file.");
        if (Boolean.FALSE.equals(product.digital()) && hasFile) throw new BadRequestException("A physical product has no file.");
    }

    private void validateVideo(CreateProduct product) {
        boolean hasFile = product.video() != null && !product.video().isEmpty(), hasLink = !trim(product.videoLink()).isEmpty();
        if (hasFile && hasLink) throw new BadRequestException("A product has one video: a file or a link.");
        if (hasLink) validateVideoLink(product.videoLink());
    }

    public void validateVideoLink(String link) {
        if (videos.fromLink(link).isEmpty()) throw new BadRequestException("A video link must be a YouTube address or an https link to an MP4 or WebM file.");
    }

    public void validateName(String name) {
        if (trim(name).isEmpty() || trim(name).length() > 120) throw new BadRequestException("Name must be 1-120 characters.");
    }

    public void validateCategory(String category) {
        if (trim(category).isEmpty() || trim(category).length() > 40) throw new BadRequestException("Category must be 1-40 characters.");
    }

    public void validatePrice(BigDecimal price) {
        if (price == null || price.compareTo(MIN_PRICE) < 0 || price.compareTo(MAX_PRICE) > 0) throw new BadRequestException("Price must be between 300 and 100 000 000 Ar.");
    }

    public void validateDescription(String description) {
        if (trim(description).length() > 2000) throw new BadRequestException("Description is limited to 2000 characters.");
    }

    public void validateColor(String color) {
        if (!COLORS.contains(color)) throw new BadRequestException("Pick one of the colors.");
    }

    public void validateSourceUrl(String sourceUrl) {
        if (!trim(sourceUrl).isEmpty() && !isWebAddress(trim(sourceUrl), List.of("http", "https")))
            throw new BadRequestException("Source URL must be an absolute http or https URL of at most 2048 characters.");
    }

    /** An image link is shown as is by the pages, so only https is accepted: a page served over https cannot show an http image. */
    public void validateImageLink(String link) {
        if (!isWebAddress(trim(link), List.of("https"))) throw new BadRequestException("An image link must be an absolute https URL of at most 2048 characters.");
    }

    private boolean isWebAddress(String url, List<String> schemes) {
        if (url.isEmpty() || url.length() > MAX_URL) return false;
        try {
            URI uri = new URI(url);
            return uri.isAbsolute() && schemes.contains(uri.getScheme().toLowerCase()) && uri.getHost() != null;
        } catch (URISyntaxException e) {
            return false;
        }
    }

    private String trim(String text) { return text == null ? "" : text.trim(); }
}
