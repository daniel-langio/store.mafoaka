package com.mafoaka.store.endpoint.rest.controller;

import com.mafoaka.store.endpoint.rest.mapper.ImageResponseMapper;
import com.mafoaka.store.service.product.ImageStore;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ImagesController {
    private final ImageStore images;
    private final ImageResponseMapper mapper;

    public ImagesController(ImageStore images, ImageResponseMapper mapper) { this.images = images; this.mapper = mapper; }

    @GetMapping("/v1/images/{imageKey}/{size}")
    public ResponseEntity<byte[]> getImage(@PathVariable String imageKey, @PathVariable String size) {
        return mapper.toResponse(images.read(imageKey, size));
    }
}
