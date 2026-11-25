package com.mafoaka.store;

import com.google.cloud.storage.*;
import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.Channels;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** Products' downloadable files: private GCS objects, only ever served through a Download token. */
@Service
class FileStore {
    static final long MAX_BYTES = 25L * 1024 * 1024;
    private final String bucket, prefix;
    private volatile Storage storage;

    FileStore(@Value("${app.images.bucket}") String bucket, @Value("${app.images.prefix}") String prefix) { this.bucket = bucket; this.prefix = prefix + "files/"; }

    private Storage gcs() {
        if (storage == null) storage = StorageOptions.getDefaultInstance().getService();
        return storage;
    }

    /** @throws IllegalArgumentException with a user-facing message */
    String save(MultipartFile f) {
        if (bucket.isBlank()) throw new IllegalArgumentException("File uploads are not configured.");
        if (f == null || f.isEmpty()) throw new IllegalArgumentException("Attach the file the buyer will receive.");
        if (f.getSize() > MAX_BYTES) throw new IllegalArgumentException("The product file is too large (max 25 MB).");
        String key = UUID.randomUUID().toString();
        try { gcs().create(BlobInfo.newBuilder(bucket, prefix + key).setContentType("application/octet-stream").build(), f.getBytes()); }
        catch (Exception e) { throw new IllegalArgumentException("Could not store the file, try again later."); }
        return key;
    }

    /** @throws IOException when the object is missing */
    InputStream open(String key) throws IOException {
        Blob b = gcs().get(BlobId.of(bucket, prefix + key));
        if (b == null) throw new IOException("missing file " + key);
        return Channels.newInputStream(b.reader());
    }
}
