package com.mafoaka.store.service.video;

import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.video.Video;
import com.mafoaka.store.model.video.VideoKind;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/** Tells what a page plays for a product or a link: an uploaded file, a direct video link, or a YouTube embed without end suggestions from other channels. */
@Component
public class VideoResolver {
    private static final int MAX_LINK = 2048;
    private static final Pattern YOUTUBE_ID = Pattern.compile("[A-Za-z0-9_-]{11}");
    private static final List<String> YOUTUBE_HOSTS = List.of("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "youtube-nocookie.com", "www.youtube-nocookie.com");
    private static final List<String> YOUTUBE_PATHS = List.of("embed", "shorts", "live", "v");
    private static final List<String> FILE_EXTENSIONS = List.of(".mp4", ".webm", ".ogv");
    private static final String EMBED = "https://www.youtube-nocookie.com/embed/%s?rel=0&modestbranding=1&playsinline=1&iv_load_policy=3&enablejsapi=1";

    public Optional<Video> of(Product product) {
        if (product.videoKey() != null) return Optional.of(new Video(VideoKind.UPLOAD, "/v1/videos/" + product.videoKey()));
        return product.videoUrl() == null ? Optional.empty() : fromLink(product.videoUrl());
    }

    /** Empty unless the link is an https YouTube address or an https link to an mp4, webm or ogv file. */
    public Optional<Video> fromLink(String link) {
        URI uri = parse(link == null ? "" : link.trim());
        if (uri == null) return Optional.empty();
        return youtubeId(uri).<Video>map(id -> new Video(VideoKind.YOUTUBE, EMBED.formatted(id)))
                .or(() -> isVideoFile(uri) ? Optional.of(new Video(VideoKind.LINK, link.trim())) : Optional.empty());
    }

    private URI parse(String link) {
        if (link.isEmpty() || link.length() > MAX_LINK) return null;
        try {
            URI uri = new URI(link);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null ? uri : null;
        } catch (URISyntaxException e) {
            return null;
        }
    }

    private Optional<String> youtubeId(URI uri) {
        String host = uri.getHost().toLowerCase();
        String[] segments = uri.getPath() == null ? new String[0] : uri.getPath().replaceFirst("^/", "").split("/");
        String id = null;
        if (host.equals("youtu.be")) id = segments[0];
        else if (YOUTUBE_HOSTS.contains(host) && segments[0].equals("watch")) id = UriComponentsBuilder.fromUri(uri).build().getQueryParams().getFirst("v");
        else if (YOUTUBE_HOSTS.contains(host) && segments.length > 1 && YOUTUBE_PATHS.contains(segments[0])) id = segments[1];
        return id != null && YOUTUBE_ID.matcher(id).matches() ? Optional.of(id) : Optional.empty();
    }

    private boolean isVideoFile(URI uri) {
        String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase();
        return FILE_EXTENSIONS.stream().anyMatch(path::endsWith);
    }
}
