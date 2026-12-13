package com.mafoaka.store.endpoint.rest.mapper;

import com.mafoaka.store.model.order.DownloadContent;
import com.mafoaka.store.service.order.DownloadService;
import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@Component
public class DownloadResponseMapper {
    private final DownloadService downloads;

    public DownloadResponseMapper(DownloadService downloads) { this.downloads = downloads; }

    public ResponseEntity<StreamingResponseBody> toResponse(DownloadContent download) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(download.fileName(), StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store").body(out -> downloads.write(download, out));
    }
}
