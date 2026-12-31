package com.mafoaka.store.endpoint.rest.mapper;

import com.mafoaka.store.endpoint.rest.model.product.CreateProduct;
import com.mafoaka.store.endpoint.rest.model.product.Photo;
import com.mafoaka.store.endpoint.rest.model.product.Product;
import com.mafoaka.store.endpoint.rest.model.product.UpdateProduct;
import com.mafoaka.store.model.product.ProductChange;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.model.product.ProductDraft;
import com.mafoaka.store.model.product.ProductImage;
import com.mafoaka.store.model.product.Upload;
import java.io.IOException;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class ProductMapper {
    public ProductDraft toDomain(CreateProduct product, UUID ownerId) {
        List<Upload> photos = product.photos() == null ? List.of() : product.photos().stream().filter(photo -> !photo.isEmpty()).map(this::toDomain).toList();
        return new ProductDraft(ownerId, product.name().trim(), product.category().trim(), product.price(), product.color(),
                trim(product.description()), trim(product.deliveryText()), product.file() == null || product.file().isEmpty() ? null : toDomain(product.file()), photos, trim(product.sourceUrl()), links(product.photoLinks()),
                product.video() == null || product.video().isEmpty() ? null : toDomain(product.video()), trim(product.videoLink()));
    }

    public Product toRest(com.mafoaka.store.model.product.Product product, List<ProductImage> photos) {
        return new Product(product.id(), product.name(), product.category(), product.description(), product.price().setScale(0, RoundingMode.HALF_UP).longValue(),
                product.digital(), product.color(), product.ownerId(), photos.stream().map(this::toRest).toList(), product.fileName(), product.listed(), product.archivedAt(), product.sourceUrl());
    }

    public ProductChange toDomain(UpdateProduct product) {
        return new ProductChange(trimOrNull(product.name()), trimOrNull(product.category()), product.price(), trimOrNull(product.description()), product.color(), trimOrNull(product.sourceUrl()));
    }

    private List<String> links(List<String> links) { return links == null ? List.of() : links.stream().map(this::trim).filter(link -> !link.isEmpty()).toList(); }

    private String trimOrNull(String text) { return text == null ? null : text.trim(); }

    public Photo toRest(ProductImage image) {
        return image.external() ? new Photo(image.id(), null, image.externalUrl(), image.externalUrl(), image.externalUrl())
                : new Photo(image.id(), image.imageKey(), null, "/v1/images/" + image.imageKey() + "/thumb", "/v1/images/" + image.imageKey() + "/full");
    }

    public Upload toDomain(MultipartFile file) {
        try { return new Upload(file.getOriginalFilename(), file.getBytes()); }
        catch (IOException e) { throw new BadRequestException("That file could not be read."); }
    }

    private String trim(String text) { return text == null ? "" : text.trim(); }
}
