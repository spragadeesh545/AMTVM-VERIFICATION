package com.amtvm.extraction;

import java.awt.image.BufferedImage;
import java.util.Arrays;

/**
 * Small image clean-up helpers for scanned documents.
 *
 * <p>Scans and photos often carry salt-and-pepper noise: isolated black or white
 * pixels that confuse both OCR and QR decoding. A 3x3 median filter removes those
 * isolated pixels while keeping text edges, so it is a safe retry step rather than a
 * blanket pre-processing pass.</p>
 */
public final class ImageCleaner {

    private ImageCleaner() {
    }

    /**
     * Returns a new image where each pixel is the median of its 3x3 neighbourhood,
     * computed per colour channel. Border pixels reuse the nearest edge pixel.
     */
    public static BufferedImage median3x3(BufferedImage source) {
        int width = source.getWidth();
        int height = source.getHeight();
        BufferedImage cleaned = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);

        int[] reds = new int[9];
        int[] greens = new int[9];
        int[] blues = new int[9];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int index = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    int ny = Math.max(0, Math.min(height - 1, y + dy));
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = Math.max(0, Math.min(width - 1, x + dx));
                        int rgb = source.getRGB(nx, ny);
                        reds[index] = (rgb >> 16) & 0xFF;
                        greens[index] = (rgb >> 8) & 0xFF;
                        blues[index] = rgb & 0xFF;
                        index++;
                    }
                }
                Arrays.sort(reds);
                Arrays.sort(greens);
                Arrays.sort(blues);
                cleaned.setRGB(x, y, (reds[4] << 16) | (greens[4] << 8) | blues[4]);
            }
        }
        return cleaned;
    }
}
