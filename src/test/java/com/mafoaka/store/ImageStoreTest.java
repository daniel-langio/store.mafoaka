package com.mafoaka.store;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class ImageStoreTest {
    private static byte[] png(int w, int h) throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB), "png", out);
        return out.toByteArray();
    }

    @Test
    void resizesToThumbAndFullAsJpeg() throws Exception {
        var p = ImageStore.process(png(3000, 2000));
        var thumb = ImageIO.read(new ByteArrayInputStream(p.thumb()));
        var full = ImageIO.read(new ByteArrayInputStream(p.full()));
        assertEquals(400, thumb.getWidth());
        assertEquals(1200, full.getWidth());
        assertEquals(800, full.getHeight());
        assertEquals((byte) 0xFF, p.thumb()[0]); // JPEG magic
    }

    @Test
    void doesNotUpscale() throws Exception {
        assertEquals(300, ImageIO.read(new ByteArrayInputStream(ImageStore.process(png(300, 300)).full())).getWidth());
    }

    @Test
    void rejectsNonImagesAndHugeImages() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> ImageStore.process("not an image".getBytes()));
        assertThrows(IllegalArgumentException.class, () -> ImageStore.process(png(5000, 5000)));
    }
}
