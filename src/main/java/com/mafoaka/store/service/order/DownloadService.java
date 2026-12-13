package com.mafoaka.store.service.order;

import com.mafoaka.store.exception.GoneException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.order.Download;
import com.mafoaka.store.model.order.DownloadContent;
import com.mafoaka.store.model.order.OrderRecord;
import com.mafoaka.store.repository.DownloadRepository;
import com.mafoaka.store.repository.OrderRepository;
import com.mafoaka.store.service.product.FileStore;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.springframework.stereotype.Service;

/** Serves a purchased file once per link, before the link expires. A zip gets a receipt naming the buyer. */
@Service
public class DownloadService {
    private final DownloadRepository downloads;
    private final OrderRepository orders;
    private final FileStore files;

    DownloadService(DownloadRepository downloads, OrderRepository orders, FileStore files) {
        this.downloads = downloads; this.orders = orders; this.files = files;
    }

    public DownloadContent open(String token) {
        Download download = downloads.findByToken(token).orElseThrow(() -> new NotFoundException("This download link does not exist."));
        InputStream content = files.open(download.fileKey());
        if (!downloads.consume(token, Instant.now())) {
            close(content);
            throw new GoneException("This download link has expired or was already used.");
        }
        OrderRecord order = orders.findById(download.orderId()).orElseThrow(() -> new NotFoundException("Order " + download.orderId() + " does not exist."));
        String receipt = "Licensed to " + order.email() + "\nOrder " + order.id() + "\nProduct " + download.productName() + "\nDownloaded " + Instant.now() + "\n";
        return new DownloadContent(download.fileName(), content, receipt);
    }

    private void close(InputStream content) {
        try { content.close(); } catch (IOException ignored) { /* nothing is left to release */ }
    }

    /** Streams the file, a zip rewritten with one extra receipt entry. ponytail: only zips are fingerprinted; stamp PDFs and images if sellers need it. */
    public void write(DownloadContent download, OutputStream out) {
        try (InputStream in = download.content()) {
            if (!download.zip()) { in.transferTo(out); return; }
            ZipOutputStream zipOut = new ZipOutputStream(out);
            try (ZipInputStream zipIn = new ZipInputStream(in)) {
                for (ZipEntry entry; (entry = zipIn.getNextEntry()) != null; ) {
                    zipOut.putNextEntry(new ZipEntry(entry.getName()));
                    zipIn.transferTo(zipOut);
                    zipOut.closeEntry();
                }
            }
            zipOut.putNextEntry(new ZipEntry("PURCHASE-RECEIPT.txt"));
            zipOut.write(download.receipt().getBytes(StandardCharsets.UTF_8));
            zipOut.closeEntry();
            zipOut.finish();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
