package com.mafoaka.store.endpoint.web;

import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.service.product.ImageStore;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Legacy alias of /v1/images: the URLs are stored in rendered pages. */
@RestController
class ImageController {
    private final ImageStore images;

    ImageController(ImageStore images) { this.images = images; }

    @GetMapping("/img/{key}/{size}")
    ResponseEntity<byte[]> image(@PathVariable String key, @PathVariable String size) {
        try {
            return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG)
                    .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable()).body(images.read(key, size));
        } catch (NotFoundException e) {
            return ResponseEntity.notFound().build();
        }
    }
}
