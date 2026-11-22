package com.mafoaka.store;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
class ImageController {
    private final ImageStore images;

    ImageController(ImageStore images) { this.images = images; }

    @GetMapping("/img/{key}/{size}")
    ResponseEntity<byte[]> image(@PathVariable String key, @PathVariable String size) {
        // strict shape: keys are UUIDs we generated, so no path tricks reach the bucket
        if (!key.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}") || !(size.equals("thumb") || size.equals("full"))) return ResponseEntity.notFound().build();
        byte[] data = images.read(key, size);
        if (data == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable()).body(data);
    }
}
