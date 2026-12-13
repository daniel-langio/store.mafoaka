package com.mafoaka.store.endpoint.rest.controller;

import com.mafoaka.store.endpoint.rest.mapper.DownloadResponseMapper;
import com.mafoaka.store.service.order.DownloadService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
public class DownloadsController {
    private final DownloadService downloads;
    private final DownloadResponseMapper mapper;

    public DownloadsController(DownloadService downloads, DownloadResponseMapper mapper) { this.downloads = downloads; this.mapper = mapper; }

    @GetMapping("/v1/downloads/{token}")
    public ResponseEntity<StreamingResponseBody> getDownloadByToken(@PathVariable String token) { return mapper.toResponse(downloads.open(token)); }
}
