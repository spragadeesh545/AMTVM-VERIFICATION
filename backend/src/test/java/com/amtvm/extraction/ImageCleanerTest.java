package com.amtvm.extraction;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.image.BufferedImage;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the median clean-up used as a retry step on noisy scans.
 *
 * <p>The filter must remove isolated noise pixels while leaving solid areas
 * unchanged, because it is only ever applied as a second attempt.</p>
 */
class ImageCleanerTest {

    @Test
    @DisplayName("an isolated noise pixel is replaced by its neighbours")
    void isolatedNoiseIsRemoved() {
        BufferedImage image = solid(5, 5, 0xFFFFFF);
        image.setRGB(2, 2, 0x000000);

        BufferedImage cleaned = ImageCleaner.median3x3(image);

        assertEquals(0xFFFFFF, cleaned.getRGB(2, 2) & 0xFFFFFF);
    }

    @Test
    @DisplayName("a solid image is returned unchanged")
    void solidImageIsUnchanged() {
        BufferedImage image = solid(4, 4, 0x336699);

        BufferedImage cleaned = ImageCleaner.median3x3(image);

        for (int y = 0; y < 4; y++) {
            for (int x = 0; x < 4; x++) {
                assertEquals(0x336699, cleaned.getRGB(x, y) & 0xFFFFFF);
            }
        }
    }

    @Test
    @DisplayName("the source image is not modified")
    void sourceIsNotMutated() {
        BufferedImage image = solid(3, 3, 0xFFFFFF);
        image.setRGB(1, 1, 0x000000);

        ImageCleaner.median3x3(image);

        assertEquals(0x000000, image.getRGB(1, 1) & 0xFFFFFF);
    }

    @Test
    @DisplayName("a one-pixel image is handled without error")
    void onePixelImageIsSafe() {
        BufferedImage image = solid(1, 1, 0x112233);

        BufferedImage cleaned = ImageCleaner.median3x3(image);

        assertEquals(0x112233, cleaned.getRGB(0, 0) & 0xFFFFFF);
    }

    private static BufferedImage solid(int width, int height, int rgb) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, rgb);
            }
        }
        return image;
    }
}
