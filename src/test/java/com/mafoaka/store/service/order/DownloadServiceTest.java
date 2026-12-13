package com.mafoaka.store.service.order;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.mafoaka.store.exception.GoneException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.order.Download;
import com.mafoaka.store.model.order.DownloadContent;
import com.mafoaka.store.model.order.OrderRecord;
import com.mafoaka.store.repository.DownloadRepository;
import com.mafoaka.store.repository.OrderRepository;
import com.mafoaka.store.service.product.FileStore;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;

class DownloadServiceTest {
    private final DownloadRepository downloads = mock(DownloadRepository.class);
    private final OrderRepository orders = mock(OrderRepository.class);
    private final FileStore files = mock(FileStore.class);
    private final DownloadService service = new DownloadService(downloads, orders, files);

    private Download download(UUID orderId) {
        return Download.builder().token("t").orderId(orderId).productName("Patterns").fileKey("fk").fileName("a.zip").build();
    }

    @Test void opensAFileOnceAndBuildsTheReceipt() {
        UUID orderId = randomUUID();
        InputStream content = new ByteArrayInputStream(new byte[]{1});
        when(downloads.findByToken("t")).thenReturn(Optional.of(download(orderId)));
        when(files.open("fk")).thenReturn(content);
        when(downloads.consume(ArgumentMatchers.eq("t"), any())).thenReturn(true);
        when(orders.findById(orderId)).thenReturn(Optional.of(OrderRecord.builder().id(orderId).email("h@x.io").build()));
        DownloadContent opened = service.open("t");
        assertSame(content, opened.content());
        assertEquals("a.zip", opened.fileName());
        assertTrue(opened.receipt().startsWith("Licensed to h@x.io\nOrder " + orderId + "\nProduct Patterns\nDownloaded "));
    }

    @Test void failsWithNotFoundForAnUnknownToken() {
        when(downloads.findByToken("t")).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.open("t"));
    }

    @Test void failsWithGoneAndClosesTheFileWhenTheLinkIsUsedOrExpired() throws Exception {
        InputStream content = mock(InputStream.class);
        when(downloads.findByToken("t")).thenReturn(Optional.of(download(randomUUID())));
        when(files.open("fk")).thenReturn(content);
        when(downloads.consume(ArgumentMatchers.eq("t"), any())).thenReturn(false);
        assertThrows(GoneException.class, () -> service.open("t"));
        verify(content).close();
    }

    @Test void stillFailsWithGoneWhenClosingTheFileFails() throws Exception {
        InputStream content = mock(InputStream.class);
        doThrow(new IOException("x")).when(content).close();
        when(downloads.findByToken("t")).thenReturn(Optional.of(download(randomUUID())));
        when(files.open("fk")).thenReturn(content);
        assertThrows(GoneException.class, () -> service.open("t"));
    }

    @Test void failsWithNotFoundWhenTheOrderIsGone() {
        UUID orderId = randomUUID();
        when(downloads.findByToken("t")).thenReturn(Optional.of(download(orderId)));
        when(files.open("fk")).thenReturn(new ByteArrayInputStream(new byte[0]));
        when(downloads.consume(ArgumentMatchers.eq("t"), any())).thenReturn(true);
        when(orders.findById(orderId)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.open("t"));
    }

    @Test void zipKeepsEntriesAndGainsTheReceipt() throws Exception {
        var source = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(source)) { zip.putNextEntry(new ZipEntry("a.txt")); zip.write("hello".getBytes()); zip.closeEntry(); }
        var out = new ByteArrayOutputStream();
        service.write(new DownloadContent("a.ZIP", new ByteArrayInputStream(source.toByteArray()), "Licensed to x@y.z"), out);
        Map<String, String> entries = new HashMap<>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) entries.put(entry.getName(), new String(zip.readAllBytes()));
        }
        assertEquals("hello", entries.get("a.txt"));
        assertEquals("Licensed to x@y.z", entries.get("PURCHASE-RECEIPT.txt"));
    }

    @Test void otherFilesAreStreamedAsIs() {
        var out = new ByteArrayOutputStream();
        service.write(new DownloadContent("a.pdf", new ByteArrayInputStream(new byte[]{1, 2}), "r"), out);
        assertArrayEquals(new byte[]{1, 2}, out.toByteArray());
    }

    @Test void wrapsAnIoFailureInAnUncheckedException() throws Exception {
        InputStream broken = mock(InputStream.class);
        when(broken.transferTo(any())).thenThrow(new IOException("x"));
        assertThrows(UncheckedIOException.class, () -> service.write(new DownloadContent("a.pdf", broken, "r"), new ByteArrayOutputStream()));
    }
}
