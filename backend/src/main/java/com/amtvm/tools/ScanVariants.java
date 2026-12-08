package com.amtvm.tools;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Random;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

/**
 * Produces harder copies of a synthetic certificate for the evaluation set.
 *
 * <p>These are still <strong>synthetic</strong> documents. They exist to measure how
 * the pipeline behaves on the kind of imperfect scan a real verifier receives: a
 * low-resolution photo, a sideways scan, a noisy scan, an extra blank page, or a QR
 * code that is present but cannot be read.</p>
 */
public final class ScanVariants {

    private ScanVariants() {
    }

    /** Renders page 0 of a PDF to a PNG at the given resolution. */
    public static void render(Path pdf, Path png, int dpi) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            BufferedImage image = new PDFRenderer(document)
                    .renderImageWithDPI(0, dpi, ImageType.RGB);
            ImageIO.write(image, "png", png.toFile());
        }
    }

    /** Writes a copy rotated exactly 90 degrees clockwise, without any interpolation. */
    public static void rotate90Clockwise(Path sourcePng, Path targetPng) throws IOException {
        BufferedImage source = ImageIO.read(sourcePng.toFile());
        int width = source.getWidth();
        int height = source.getHeight();
        BufferedImage rotated = new BufferedImage(height, width, BufferedImage.TYPE_INT_RGB);

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                rotated.setRGB(height - 1 - y, x, source.getRGB(x, y));
            }
        }
        ImageIO.write(rotated, "png", targetPng.toFile());
    }

    /**
     * Writes a copy with salt-and-pepper noise. The seed is fixed so the dataset is
     * reproducible: the same command always produces the same bytes.
     */
    public static void addSaltAndPepperNoise(Path sourcePng, Path targetPng,
                                             double probability, long seed) throws IOException {
        BufferedImage source = ImageIO.read(sourcePng.toFile());
        Random random = new Random(seed);
        BufferedImage noisy = new BufferedImage(source.getWidth(), source.getHeight(),
                BufferedImage.TYPE_INT_RGB);

        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                if (random.nextDouble() < probability) {
                    noisy.setRGB(x, y, random.nextBoolean() ? 0x000000 : 0xFFFFFF);
                } else {
                    noisy.setRGB(x, y, source.getRGB(x, y));
                }
            }
        }
        ImageIO.write(noisy, "png", targetPng.toFile());
    }

    /** Writes a copy with one extra blank A4 page appended. */
    public static void appendBlankPage(Path sourcePdf, Path targetPdf) throws IOException {
        try (PDDocument document = Loader.loadPDF(sourcePdf.toFile())) {
            document.addPage(new PDPage(PDRectangle.A4));
            document.save(targetPdf.toFile());
        }
    }
}
