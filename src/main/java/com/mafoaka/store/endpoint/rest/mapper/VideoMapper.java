package com.mafoaka.store.endpoint.rest.mapper;

import com.mafoaka.store.endpoint.rest.model.video.Video;
import com.mafoaka.store.model.video.StoredVideo;
import java.time.Duration;
import java.time.Instant;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class VideoMapper {
    public Video toRest(com.mafoaka.store.model.video.Video video, Instant deletedAt) {
        return new Video(video.kind().name().toLowerCase(), video.src(), deletedAt);
    }

    /** A Resource body lets Spring answer a Range request with 206, which browsers need to seek in a video. */
    public ResponseEntity<Resource> toResponse(StoredVideo video) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(video.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable()).body(new ByteArrayResource(video.content()));
    }
}
