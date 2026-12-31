package com.mafoaka.store.service.video;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageException;
import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.InternalServerException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.product.Upload;
import com.mafoaka.store.model.video.StoredVideo;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class VideoStoreTest {
    private final Storage storage = mock(Storage.class);
    private final VideoStore store = new VideoStore("bucket", "dev/", () -> storage);

    private byte[] mp4() {
        byte[] content = new byte[16];
        System.arraycopy("ftypisom".getBytes(StandardCharsets.US_ASCII), 0, content, 4, 8);
        return content;
    }

    private byte[] webm() { return new byte[]{0x1A, 0x45, (byte) 0xDF, (byte) 0xA3, 0, 0}; }

    @Test void storesAnMp4AndAWebmWithTheirContentType() {
        String key = store.save(new Upload("a.mp4", mp4()));
        assertDoesNotThrow(() -> java.util.UUID.fromString(key));
        store.save(new Upload("a.webm", webm()));
        ArgumentCaptor<BlobInfo> info = ArgumentCaptor.forClass(BlobInfo.class);
        verify(storage, times(2)).create(info.capture(), any(byte[].class));
        assertEquals("video/mp4", info.getAllValues().get(0).getContentType());
        assertEquals("video/webm", info.getAllValues().get(1).getContentType());
        assertEquals("dev/videos/" + key, info.getAllValues().get(0).getName());
    }

    @Test void refusesAnotherFormatAnEmptyFileAndAnOversizedOne() {
        assertEquals("Upload an MP4 or WebM video.", assertThrows(BadRequestException.class, () -> store.save(new Upload("a.avi", new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12}))).getMessage());
        assertThrows(BadRequestException.class, () -> store.save(new Upload("a", new byte[0])));
        assertEquals("The video is too large (max 25 MB).", assertThrows(BadRequestException.class, () -> store.save(new Upload("a.mp4", new byte[25 * 1024 * 1024 + 1]))).getMessage());
    }

    @Test void refusesUploadsWhenNotConfigured() {
        assertEquals("Video uploads are not configured on this server.", assertThrows(InternalServerException.class, () -> new VideoStore("", "dev/", () -> storage).save(new Upload("a.mp4", mp4()))).getMessage());
    }

    @Test void reportsAStorageFailureAsBadGateway() {
        when(storage.create(any(BlobInfo.class), any(byte[].class))).thenThrow(new StorageException(500, "down"));
        assertThrows(BadGatewayException.class, () -> store.save(new Upload("a.mp4", mp4())));
    }

    @Test void readsAStoredVideoOrFailsWithNotFound() {
        String key = randomUUID().toString();
        Blob blob = mock(Blob.class);
        when(blob.getContent()).thenReturn(new byte[]{7});
        when(blob.getContentType()).thenReturn("video/mp4");
        when(storage.get(BlobId.of("bucket", "dev/videos/" + key))).thenReturn(blob);
        StoredVideo video = store.read(key);
        assertArrayEquals(new byte[]{7}, video.content());
        assertEquals("video/mp4", video.contentType());
        String missing = randomUUID().toString(), broken = randomUUID().toString();
        assertThrows(NotFoundException.class, () -> store.read(missing));
        when(storage.get(BlobId.of("bucket", "dev/videos/" + broken))).thenThrow(new StorageException(500, "down"));
        assertThrows(NotFoundException.class, () -> store.read(broken));
        assertThrows(NotFoundException.class, () -> store.read("../secret"));
    }

    @Test void deletesAVideoAndIgnoresAMissingKeyOrAFailure() {
        store.delete(null);
        verifyNoInteractions(storage);
        store.delete("k1");
        verify(storage).delete(BlobId.of("bucket", "dev/videos/k1"));
        when(storage.delete(BlobId.of("bucket", "dev/videos/k2"))).thenThrow(new StorageException(500, "down"));
        assertDoesNotThrow(() -> store.delete("k2"));
        new VideoStore("", "dev/", () -> storage).delete("k3");
        verify(storage, never()).delete(BlobId.of("bucket", "dev/videos/k3"));
    }

    @Test void springBuildsItWithTheBucketAndThePrefix() {
        assertThrows(InternalServerException.class, () -> new VideoStore("", "dev/").save(new Upload("a.mp4", mp4())));
    }
}
