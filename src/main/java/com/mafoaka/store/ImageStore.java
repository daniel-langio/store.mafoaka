package com.mafoaka.store;

import com.google.cloud.storage.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.*;
import javax.imageio.plugins.jpeg.JPEGImageWriteParam;
import javax.imageio.stream.ImageInputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

/** Product photos: validated, re-encoded as JPEG (thumb + full) and kept in a private GCS bucket. */
@Service("imageStore")
public class ImageStore {
    private static final Logger log = LoggerFactory.getLogger(ImageStore.class);
    static final int THUMB_WIDTH = 400, FULL_WIDTH = 1200;
    static final long MAX_BYTES = 5L * 1024 * 1024, MAX_PIXELS = 16_000_000L;

    private final String bucket, prefix;
    private volatile Storage storage; // lazy: no Google credentials needed unless a photo is used

    ImageStore(@Value("${app.images.bucket}") String bucket, @Value("${app.images.prefix}") String prefix) {
        this.bucket = bucket; this.prefix = prefix;
    }

    public String thumb(String key) { return key == null ? null : "/img/" + key + "/thumb"; }
    public String full(String key) { return key == null ? null : "/img/" + key + "/full"; }

    record Processed(byte[] thumb, byte[] full) {}

    /** @throws IllegalArgumentException with a user-facing message */
    static Processed process(byte[] bytes) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw new IllegalArgumentException("Upload a JPEG or PNG image.");
            ImageReader r = readers.next();
            try {
                if (!List.of("jpeg", "png").contains(r.getFormatName().toLowerCase())) throw new IllegalArgumentException("Upload a JPEG or PNG image.");
                r.setInput(in);
                if ((long) r.getWidth(0) * r.getHeight(0) > MAX_PIXELS) throw new IllegalArgumentException("Image is too large (max 16 megapixels).");
                BufferedImage src = r.read(0);
                BufferedImage rgb = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D g = rgb.createGraphics();
                g.setColor(Color.WHITE); g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
                g.drawImage(src, 0, 0, null); g.dispose();
                return new Processed(jpeg(scale(rgb, THUMB_WIDTH)), jpeg(scale(rgb, FULL_WIDTH)));
            } finally { r.dispose(); }
        } catch (IOException | RuntimeException e) {
            if (e instanceof IllegalArgumentException iae) throw iae;
            throw new IllegalArgumentException("That image could not be read.");
        }
    }

    /** Halve repeatedly (keeps quality), never upscale. */
    private static BufferedImage scale(BufferedImage img, int width) {
        while (img.getWidth() > width) {
            int w = Math.max(width, img.getWidth() / 2), h = Math.max(1, Math.round(img.getHeight() * (w / (float) img.getWidth())));
            BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = out.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(img, 0, 0, w, h, null); g.dispose();
            img = out;
        }
        return img;
    }

    private static byte[] jpeg(BufferedImage img) throws IOException {
        ImageWriter w = ImageIO.getImageWritersByFormatName("jpeg").next();
        JPEGImageWriteParam p = new JPEGImageWriteParam(null);
        p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT); p.setCompressionQuality(0.85f);
        var out = new ByteArrayOutputStream();
        try (var ios = ImageIO.createImageOutputStream(out)) {
            w.setOutput(ios); w.write(null, new IIOImage(img, null, null), p);
        } finally { w.dispose(); }
        return out.toByteArray();
    }

    private Storage gcs() {
        if (storage == null) storage = StorageOptions.getDefaultInstance().getService();
        return storage;
    }

    private String name(String key, String size) { return prefix + key + "-" + size + ".jpg"; }

    /** Stores both sizes; returns the key kept on the product. */
    String save(MultipartFile file) {
        if (bucket.isBlank()) throw new IllegalArgumentException("Photo uploads are not configured.");
        if (file.getSize() > MAX_BYTES) throw new IllegalArgumentException("Photo is too large (max 5 MB).");
        Processed p;
        try { p = process(file.getBytes()); } catch (IOException e) { throw new IllegalArgumentException("That image could not be read."); }
        String key = UUID.randomUUID().toString();
        try {
            put(key, "thumb", p.thumb());
            put(key, "full", p.full());
        } catch (Exception e) {
            log.error("photo upload failed", e);
            throw new IllegalArgumentException("Could not store the photo, try again later.");
        }
        return key;
    }

    private void put(String key, String size, byte[] data) {
        gcs().create(BlobInfo.newBuilder(bucket, name(key, size)).setContentType("image/jpeg")
                .setCacheControl("public, max-age=31536000, immutable").build(), data);
    }

    /** null when missing. */
    byte[] read(String key, String size) {
        try { return gcs().readAllBytes(BlobId.of(bucket, name(key, size))); }
        catch (Exception e) { return null; }
    }

    void delete(String key) {
        if (key == null || bucket.isBlank()) return;
        try { gcs().delete(BlobId.of(bucket, name(key, "thumb")), BlobId.of(bucket, name(key, "full"))); }
        catch (Exception e) { log.warn("could not delete photo {}", key, e); }
    }
}
