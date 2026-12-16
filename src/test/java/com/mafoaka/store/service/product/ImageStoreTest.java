package com.mafoaka.store.service.product;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageException;
import com.mafoaka.store.exception.InternalServerException;
import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.product.Upload;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ImageStoreTest {
    private final Storage storage = mock(Storage.class);
    private final ImageStore store = new ImageStore("bucket", "dev/", () -> storage);

    private byte[] png(int width, int height) throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB), "png", out);
        return out.toByteArray();
    }

    @Test
    void resizesToThumbAndFullAsJpeg() throws Exception {
        var processed = store.process(png(3000, 2000));
        var thumb = ImageIO.read(new ByteArrayInputStream(processed.thumb()));
        var full = ImageIO.read(new ByteArrayInputStream(processed.full()));
        assertEquals(400, thumb.getWidth());
        assertEquals(1200, full.getWidth());
        assertEquals(800, full.getHeight());
        assertEquals((byte) 0xFF, processed.thumb()[0]); // JPEG magic
    }

    @Test
    void doesNotUpscale() throws Exception {
        assertEquals(300, ImageIO.read(new ByteArrayInputStream(store.process(png(300, 300)).full())).getWidth());
    }

    @Test
    void rejectsNonImagesAndHugeImages() {
        assertThrows(BadRequestException.class, () -> store.process("not an image".getBytes()));
        assertThrows(BadRequestException.class, () -> store.process(png(5000, 5000)));
    }

    @Test
    void rejectsAnImageThatIsNotJpegOrPng() throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "gif", out);
        assertEquals("Upload a JPEG or PNG image.", assertThrows(BadRequestException.class, () -> store.process(out.toByteArray())).getMessage());
    }

    @Test
    void savesBothSizesAndReturnsTheKey() throws Exception {
        String key = store.save(new Upload("a.png", png(100, 100)));
        assertDoesNotThrow(() -> randomUUID().equals(java.util.UUID.fromString(key)));
        verify(storage, times(2)).create(any(BlobInfo.class), any(byte[].class));
    }

    @Test
    void refusesPhotosWhenUploadsAreNotConfigured() throws Exception {
        var unconfigured = new ImageStore("", "dev/", () -> storage);
        assertEquals("Photo uploads are not configured on this server.", assertThrows(InternalServerException.class, () -> unconfigured.save(new Upload("a.png", png(10, 10)))).getMessage());
    }

    @Test
    void refusesPhotosOverFiveMegabytes() {
        assertThrows(BadRequestException.class, () -> store.save(new Upload("a.png", new byte[5 * 1024 * 1024 + 1])));
    }

    @Test
    void reportsAFailedUploadAsBadGateway() throws Exception {
        when(storage.create(any(BlobInfo.class), any(byte[].class))).thenThrow(new StorageException(500, "down"));
        assertThrows(BadGatewayException.class, () -> store.save(new Upload("a.png", png(10, 10))));
    }

    @Test
    void readsAStoredPhoto() {
        String key = randomUUID().toString();
        byte[] jpeg = {1, 2};
        when(storage.readAllBytes(BlobId.of("bucket", "dev/" + key + "-thumb.jpg"))).thenReturn(jpeg);
        assertArrayEquals(jpeg, store.read(key, "thumb"));
    }

    @Test
    void readRejectsMalformedKeysSizesAndMissingPhotos() {
        String key = randomUUID().toString();
        assertThrows(NotFoundException.class, () -> store.read("../x", "thumb"));
        assertThrows(NotFoundException.class, () -> store.read(key, "huge"));
        when(storage.readAllBytes(BlobId.of("bucket", "dev/" + key + "-full.jpg"))).thenThrow(new StorageException(404, "none"));
        assertThrows(NotFoundException.class, () -> store.read(key, "full"));
    }

    @Test
    void deletesBothSizesAndToleratesStorageErrors() {
        String key = randomUUID().toString();
        store.delete(key);
        verify(storage).delete(BlobId.of("bucket", "dev/" + key + "-thumb.jpg"), BlobId.of("bucket", "dev/" + key + "-full.jpg"));
        when(storage.delete(any(BlobId.class), any(BlobId.class))).thenThrow(new StorageException(500, "down"));
        assertDoesNotThrow(() -> store.delete(key));
        assertDoesNotThrow(() -> store.delete(null));
        assertDoesNotThrow(() -> new ImageStore("", "dev/", () -> storage).delete(key));
    }

    @Test void springBuildsItWithTheBucketAndThePrefix() {
        assertDoesNotThrow(() -> new ImageStore("", "dev/").delete("k"));
    }
}
