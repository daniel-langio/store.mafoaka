package com.mafoaka.store.service.video;

import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageException;
import com.google.cloud.storage.StorageOptions;
import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.InternalServerException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.product.Upload;
import com.mafoaka.store.model.video.StoredVideo;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** The uploaded videos of the products: MP4 or WebM files kept in the private GCS bucket and served through /v1/videos. */
@Service
public class VideoStore {
    private static final Logger log = LoggerFactory.getLogger(VideoStore.class);
    private static final long MAX_BYTES = 25L * 1024 * 1024;
    private static final String KEY_PATTERN = "[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}";
    private static final byte[] WEBM_HEADER = {0x1A, 0x45, (byte) 0xDF, (byte) 0xA3};
    private final String bucket, prefix;
    private final Supplier<Storage> storageSupplier;
    private volatile Storage storage;

    @Autowired
    VideoStore(@Value("${app.images.bucket}") String bucket, @Value("${app.images.prefix}") String prefix) {
        this(bucket, prefix, () -> StorageOptions.getDefaultInstance().getService());
    }

    VideoStore(String bucket, String prefix, Supplier<Storage> storageSupplier) {
        this.bucket = bucket; this.prefix = prefix + "videos/"; this.storageSupplier = storageSupplier;
    }

    private Storage gcs() {
        if (storage == null) storage = storageSupplier.get();
        return storage;
    }

    private String contentTypeOf(byte[] content) {
        if (content.length >= 12 && "ftyp".equals(new String(content, 4, 4, StandardCharsets.US_ASCII))) return "video/mp4";
        if (content.length >= WEBM_HEADER.length && Arrays.equals(Arrays.copyOf(content, WEBM_HEADER.length), WEBM_HEADER)) return "video/webm";
        throw new BadRequestException("Upload an MP4 or WebM video.");
    }

    /** Stores the video and returns the key kept on the product. */
    public String save(Upload video) {
        if (bucket.isBlank()) throw new InternalServerException("Video uploads are not configured on this server.");
        if (video.size() > MAX_BYTES) throw new BadRequestException("The video is too large (max 25 MB).");
        String contentType = contentTypeOf(video.content());
        String key = UUID.randomUUID().toString();
        try {
            gcs().create(BlobInfo.newBuilder(bucket, prefix + key).setContentType(contentType).setCacheControl("public, max-age=31536000, immutable").build(), video.content());
        } catch (StorageException e) {
            log.error("video upload failed", e);
            throw new BadGatewayException("Could not store the video, try again later.");
        }
        return key;
    }

    public StoredVideo read(String key) {
        if (!key.matches(KEY_PATTERN)) throw new NotFoundException("Video " + key + " does not exist.");
        Blob blob;
        try { blob = gcs().get(BlobId.of(bucket, prefix + key)); }
        catch (StorageException e) { throw new NotFoundException("Video " + key + " does not exist."); }
        if (blob == null) throw new NotFoundException("Video " + key + " does not exist.");
        return new StoredVideo(blob.getContent(), blob.getContentType());
    }

    public void delete(String key) {
        if (key == null || bucket.isBlank()) return;
        try { gcs().delete(BlobId.of(bucket, prefix + key)); }
        catch (StorageException e) { log.warn("could not delete video {}", key, e); }
    }
}
