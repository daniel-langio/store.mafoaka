package com.mafoaka.store.endpoint.web;

import com.mafoaka.store.endpoint.rest.mapper.DownloadResponseMapper;
import com.mafoaka.store.exception.GoneException;
import com.mafoaka.store.exception.InternalServerException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.service.order.DownloadService;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/** Legacy alias of /v1/downloads: the links are already in customers' emails. */
@RestController
class DownloadController {
    private final DownloadService downloads;
    private final DownloadResponseMapper mapper;

    DownloadController(DownloadService downloads, DownloadResponseMapper mapper) { this.downloads = downloads; this.mapper = mapper; }

    @GetMapping("/download/{token}")
    ResponseEntity<StreamingResponseBody> get(@PathVariable String token) {
        try {
            return mapper.toResponse(downloads.open(token));
        } catch (NotFoundException e) {
            return ResponseEntity.notFound().build();
        } catch (GoneException | InternalServerException e) {
            return ResponseEntity.status(e.status()).contentType(MediaType.TEXT_PLAIN).body(out -> out.write(e.getMessage().getBytes(StandardCharsets.UTF_8)));
        }
    }
}
