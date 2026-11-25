package com.mafoaka.store;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/** Serves a purchased file once per link, before the link expires. ZIPs get a receipt naming the buyer. */
@RestController
class DownloadController {
    private final DownloadRepo downloads;
    private final OrderRepo orders;
    private final FileStore files;

    DownloadController(DownloadRepo downloads, OrderRepo orders, FileStore files) { this.downloads = downloads; this.orders = orders; this.files = files; }

    @GetMapping("/download/{token}")
    ResponseEntity<?> get(@PathVariable String token) {
        Download d = downloads.findByToken(token).orElse(null);
        if (d == null) return ResponseEntity.notFound().build();
        InputStream in;
        try { in = files.open(d.fileKey); } catch (IOException e) { return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("File unavailable, contact the store."); }
        if (downloads.consume(token, Instant.now()) != 1) {
            try { in.close(); } catch (IOException ignored) { }
            return ResponseEntity.status(HttpStatus.GONE).body("This download link has expired or was already used.");
        }
        OrderRecord o = orders.findById(d.orderId).orElseThrow();
        String receipt = "Licensed to " + o.email + "\nOrder " + o.getId() + "\nProduct " + d.productName + "\nDownloaded " + Instant.now() + "\n";
        boolean zip = d.fileName.toLowerCase().endsWith(".zip");
        StreamingResponseBody body = out -> { try (in) { if (zip) copyWithReceipt(in, out, receipt); else in.transferTo(out); } };
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(d.fileName, StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store").body(body);
    }

    /** Rewrites the zip with one extra entry. ponytail: only zips are fingerprinted; add PDF/image stamping if sellers need it. */
    static void copyWithReceipt(InputStream in, OutputStream out, String receipt) throws IOException {
        ZipOutputStream zo = new ZipOutputStream(out);
        try (ZipInputStream zi = new ZipInputStream(in)) {
            for (ZipEntry e; (e = zi.getNextEntry()) != null; ) {
                zo.putNextEntry(new ZipEntry(e.getName()));
                zi.transferTo(zo);
                zo.closeEntry();
            }
        }
        zo.putNextEntry(new ZipEntry("PURCHASE-RECEIPT.txt"));
        zo.write(receipt.getBytes(StandardCharsets.UTF_8));
        zo.closeEntry();
        zo.finish();
    }
}
