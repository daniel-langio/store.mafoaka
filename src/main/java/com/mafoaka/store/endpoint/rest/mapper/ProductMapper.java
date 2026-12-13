package com.mafoaka.store.endpoint.rest.mapper;

import com.mafoaka.store.endpoint.rest.model.product.CreateProduct;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.model.product.ProductDraft;
import com.mafoaka.store.model.product.Upload;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class ProductMapper {
    public ProductDraft toDomain(CreateProduct product, UUID ownerId) {
        List<Upload> photos = product.photos() == null ? List.of() : product.photos().stream().filter(photo -> !photo.isEmpty()).map(this::toDomain).toList();
        return new ProductDraft(ownerId, product.name().trim(), product.category().trim(), product.price(), product.color(),
                trim(product.description()), trim(product.delivery()), product.file() == null ? null : toDomain(product.file()), photos);
    }

    private Upload toDomain(MultipartFile file) {
        try { return new Upload(file.getOriginalFilename(), file.getBytes()); }
        catch (IOException e) { throw new BadRequestException("That file could not be read."); }
    }

    private String trim(String text) { return text == null ? "" : text.trim(); }
}
