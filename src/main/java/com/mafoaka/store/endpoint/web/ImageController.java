package com.mafoaka.store.endpoint.web;

import com.mafoaka.store.endpoint.rest.mapper.ImageResponseMapper;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.service.product.ImageStore;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Legacy alias of /v1/images: the URLs are stored in rendered pages. */
@RestController
class ImageController {
    private final ImageStore images;
    private final ImageResponseMapper mapper;

    ImageController(ImageStore images, ImageResponseMapper mapper) { this.images = images; this.mapper = mapper; }

    @GetMapping("/img/{key}/{size}")
    ResponseEntity<byte[]> image(@PathVariable String key, @PathVariable String size) {
        try {
            return mapper.toResponse(images.read(key, size));
        } catch (NotFoundException e) {
            return ResponseEntity.notFound().build();
        }
    }
}
