package com.mafoaka.store.service.product;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.google.cloud.ReadChannel;
import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageException;
import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.InternalServerException;
import com.mafoaka.store.model.product.Upload;
import java.nio.ByteBuffer;
import org.junit.jupiter.api.Test;

class FileStoreTest {
    private final Storage storage = mock(Storage.class);
    private final FileStore store = new FileStore("bucket", "dev/", () -> storage);

    @Test void savesTheFileUnderAGeneratedKey() {
        String key = store.save(new Upload("a.zip", new byte[]{1}));
        assertDoesNotThrow(() -> java.util.UUID.fromString(key));
        verify(storage).create(any(BlobInfo.class), any(byte[].class));
    }

    @Test void rejectsAMissingEmptyOrOversizedFile() {
        assertThrows(BadRequestException.class, () -> store.save(null));
        assertThrows(BadRequestException.class, () -> store.save(new Upload("a", new byte[0])));
        assertThrows(BadRequestException.class, () -> store.save(new Upload("a", new byte[25 * 1024 * 1024 + 1])));
    }

    @Test void rejectsUploadsWhenNotConfigured() {
        assertEquals("File uploads are not configured on this server.", assertThrows(InternalServerException.class, () -> new FileStore("", "dev/", () -> storage).save(new Upload("a", new byte[]{1}))).getMessage());
    }

    @Test void reportsAStorageFailureAsBadGateway() {
        when(storage.create(any(BlobInfo.class), any(byte[].class))).thenThrow(new StorageException(500, "down"));
        assertThrows(BadGatewayException.class, () -> store.save(new Upload("a", new byte[]{1})));
    }

    @Test void opensAStoredFileOrFailsWithInternalServerError() throws Exception {
        Blob blob = mock(Blob.class);
        ReadChannel channel = mock(ReadChannel.class);
        when(channel.read(any(ByteBuffer.class))).thenReturn(-1);
        when(blob.reader()).thenReturn(channel);
        when(storage.get(BlobId.of("bucket", "dev/files/k1"))).thenReturn(blob);
        try (var in = store.open("k1")) { assertEquals(-1, in.read()); }
        assertThrows(InternalServerException.class, () -> store.open("missing"));
    }

    @Test void springBuildsItWithTheBucketAndThePrefix() {
        assertThrows(InternalServerException.class, () -> new FileStore("", "dev/").save(null));
    }
}
