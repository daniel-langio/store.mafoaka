package com.mafoaka.store.endpoint.rest.mapper;

import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class ImageResponseMapper {
    public ResponseEntity<byte[]> toResponse(byte[] jpeg) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable()).body(jpeg);
    }
}
