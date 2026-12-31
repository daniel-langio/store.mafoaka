package com.mafoaka.store.service.video;

import static org.junit.jupiter.api.Assertions.*;

import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.video.Video;
import com.mafoaka.store.model.video.VideoKind;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class VideoResolverTest {
    private final VideoResolver resolver = new VideoResolver();
    private static final String EMBED = "https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?rel=0&modestbranding=1&playsinline=1&iv_load_policy=3&enablejsapi=1";

    @Test void readsEveryFormOfAYouTubeAddress() {
        for (String link : new String[]{"https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=5", "https://youtu.be/dQw4w9WgXcQ", "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
                "https://www.youtube.com/embed/dQw4w9WgXcQ", "https://www.youtube.com/shorts/dQw4w9WgXcQ", "https://www.youtube.com/live/dQw4w9WgXcQ",
                "https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ", " https://youtu.be/dQw4w9WgXcQ "})
            assertEquals(Optional.of(new Video(VideoKind.YOUTUBE, EMBED)), resolver.fromLink(link), link);
    }

    @Test void keepsADirectVideoFileLinkAsIs() {
        assertEquals(Optional.of(new Video(VideoKind.LINK, "https://cdn.example/v/clip.MP4?sig=1")), resolver.fromLink("https://cdn.example/v/clip.MP4?sig=1"));
        assertEquals(VideoKind.LINK, resolver.fromLink("https://cdn.example/clip.webm").orElseThrow().kind());
        assertEquals(VideoKind.LINK, resolver.fromLink("https://cdn.example/clip.ogv").orElseThrow().kind());
    }

    @Test void refusesAnythingElse() {
        for (String link : new String[]{null, "", "  ", "http://youtu.be/dQw4w9WgXcQ", "https://vimeo.com/123456", "https://www.youtube.com/watch", "https://www.youtube.com/watch?v=short",
                "https://www.youtube.com/channel/UC123", "https://www.youtube.com", "https://youtu.be/", "not a url", "https://cdn.example/clip.mov", "https://cdn.example", "ftp://x.example/a.mp4",
                "https://example.com/" + "a".repeat(2050) + ".mp4", "mailto:a@b.c"})
            assertTrue(resolver.fromLink(link).isEmpty(), String.valueOf(link));
    }

    @Test void resolvesTheVideoOfAProduct() {
        assertEquals(Optional.of(new Video(VideoKind.UPLOAD, "/v1/videos/k1")), resolver.of(Product.builder().videoKey("k1").videoUrl("https://youtu.be/dQw4w9WgXcQ").build()));
        assertEquals(Optional.of(new Video(VideoKind.YOUTUBE, EMBED)), resolver.of(Product.builder().videoUrl("https://youtu.be/dQw4w9WgXcQ").build()));
        assertTrue(resolver.of(Product.builder().build()).isEmpty());
    }
}
