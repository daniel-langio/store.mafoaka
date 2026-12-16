package com.mafoaka.store.service.product;

import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageException;
import com.google.cloud.storage.StorageOptions;
import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.InternalServerException;
import com.mafoaka.store.model.product.Upload;
import java.io.InputStream;
import java.nio.channels.Channels;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** The downloadable files of the products: private GCS objects, served only through a download token. */
@Service
public class FileStore {
    private static final long MAX_BYTES = 25L * 1024 * 1024;
    private final String bucket, prefix;
    private final Supplier<Storage> storageSupplier;
    private volatile Storage storage;

    @Autowired
    FileStore(@Value("${app.images.bucket}") String bucket, @Value("${app.images.prefix}") String prefix) {
        this(bucket, prefix, () -> StorageOptions.getDefaultInstance().getService());
    }

    FileStore(String bucket, String prefix, Supplier<Storage> storageSupplier) {
        this.bucket = bucket; this.prefix = prefix + "files/"; this.storageSupplier = storageSupplier;
    }

    private Storage gcs() {
        if (storage == null) storage = storageSupplier.get();
        return storage;
    }

    /** Stores the file and returns its key. */
    String save(Upload file) {
        if (bucket.isBlank()) throw new InternalServerException("File uploads are not configured on this server.");
        if (file == null || file.size() == 0) throw new BadRequestException("Attach the file the buyer will receive.");
        if (file.size() > MAX_BYTES) throw new BadRequestException("The product file is too large (max 25 MB).");
        String key = UUID.randomUUID().toString();
        try { gcs().create(BlobInfo.newBuilder(bucket, prefix + key).setContentType("application/octet-stream").build(), file.content()); }
        catch (StorageException e) { throw new BadGatewayException("Could not store the file, try again later."); }
        return key;
    }

    public InputStream open(String key) {
        Blob blob = gcs().get(BlobId.of(bucket, prefix + key));
        if (blob == null) throw new InternalServerException("File unavailable, contact the store.");
        return Channels.newInputStream(blob.reader());
    }
}
