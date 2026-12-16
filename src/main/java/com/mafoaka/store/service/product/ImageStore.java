package com.mafoaka.store.service.product;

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
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.plugins.jpeg.JPEGImageWriteParam;
import javax.imageio.stream.ImageInputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Product photos: validated, re-encoded as JPEG (thumb and full) and kept in a private GCS bucket. */
@Service
public class ImageStore {
    private static final Logger log = LoggerFactory.getLogger(ImageStore.class);
    private static final int THUMB_WIDTH = 400, FULL_WIDTH = 1200;
    private static final long MAX_BYTES = 5L * 1024 * 1024, MAX_PIXELS = 16_000_000L;
    private static final List<String> SIZES = List.of("thumb", "full");

    private final String bucket, prefix;
    private final Supplier<Storage> storageSupplier;
    private volatile Storage storage; // lazy: no Google credentials needed unless a photo is used

    @Autowired
    ImageStore(@Value("${app.images.bucket}") String bucket, @Value("${app.images.prefix}") String prefix) {
        this(bucket, prefix, () -> StorageOptions.getDefaultInstance().getService());
    }

    ImageStore(String bucket, String prefix, Supplier<Storage> storageSupplier) {
        this.bucket = bucket; this.prefix = prefix; this.storageSupplier = storageSupplier;
    }

    record Processed(byte[] thumb, byte[] full) { }

    Processed process(byte[] bytes) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw new BadRequestException("Upload a JPEG or PNG image.");
            ImageReader reader = readers.next();
            try {
                if (!List.of("jpeg", "png").contains(reader.getFormatName().toLowerCase())) throw new BadRequestException("Upload a JPEG or PNG image.");
                reader.setInput(in);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) throw new BadRequestException("Image is too large (max 16 megapixels).");
                BufferedImage source = reader.read(0);
                BufferedImage rgb = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics = rgb.createGraphics();
                graphics.setColor(Color.WHITE); graphics.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
                graphics.drawImage(source, 0, 0, null); graphics.dispose();
                return new Processed(jpeg(scale(rgb, THUMB_WIDTH)), jpeg(scale(rgb, FULL_WIDTH)));
            } finally { reader.dispose(); }
        } catch (IOException | IllegalArgumentException e) {
            throw new BadRequestException("That image could not be read.");
        }
    }

    /** Halves repeatedly (keeps quality) and never upscales. */
    private BufferedImage scale(BufferedImage image, int width) {
        BufferedImage scaled = image;
        while (scaled.getWidth() > width) {
            int w = Math.max(width, scaled.getWidth() / 2), h = Math.max(1, Math.round(scaled.getHeight() * (w / (float) scaled.getWidth())));
            BufferedImage next = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = next.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(scaled, 0, 0, w, h, null); graphics.dispose();
            scaled = next;
        }
        return scaled;
    }

    private byte[] jpeg(BufferedImage image) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        JPEGImageWriteParam param = new JPEGImageWriteParam(null);
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT); param.setCompressionQuality(0.85f);
        var out = new ByteArrayOutputStream();
        try (var ios = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(ios); writer.write(null, new IIOImage(image, null, null), param);
        } finally { writer.dispose(); }
        return out.toByteArray();
    }

    private Storage gcs() {
        if (storage == null) storage = storageSupplier.get();
        return storage;
    }

    private String objectName(String key, String size) { return prefix + key + "-" + size + ".jpg"; }

    /** Stores both sizes and returns the key kept on the product. */
    public String save(Upload photo) {
        if (bucket.isBlank()) throw new InternalServerException("Photo uploads are not configured on this server.");
        if (photo.size() > MAX_BYTES) throw new BadRequestException("Photo is too large (max 5 MB).");
        Processed processed = process(photo.content());
        String key = UUID.randomUUID().toString();
        try {
            put(key, "thumb", processed.thumb());
            put(key, "full", processed.full());
        } catch (StorageException e) {
            log.error("photo upload failed", e);
            throw new BadGatewayException("Could not store the photo, try again later.");
        }
        return key;
    }

    private void put(String key, String size, byte[] data) {
        gcs().create(BlobInfo.newBuilder(bucket, objectName(key, size)).setContentType("image/jpeg")
                .setCacheControl("public, max-age=31536000, immutable").build(), data);
    }

    /** The JPEG of a stored photo; keys are UUIDs we generated, so no path trick reaches the bucket. */
    public byte[] read(String key, String size) {
        if (!key.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}") || !SIZES.contains(size)) throw new NotFoundException("Image " + key + "/" + size + " does not exist.");
        try { return gcs().readAllBytes(BlobId.of(bucket, objectName(key, size))); }
        catch (StorageException e) { throw new NotFoundException("Image " + key + "/" + size + " does not exist."); }
    }

    public void delete(String key) {
        if (key == null || bucket.isBlank()) return;
        try { gcs().delete(BlobId.of(bucket, objectName(key, "thumb")), BlobId.of(bucket, objectName(key, "full"))); }
        catch (StorageException e) { log.warn("could not delete photo {}", key, e); }
    }
}
