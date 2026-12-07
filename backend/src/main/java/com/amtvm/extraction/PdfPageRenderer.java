package com.amtvm.extraction;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Renders PDF pages to images so QR codes can be decoded and OCR can run on
 * scanned documents.
 *
 * <p>Only the first N pages are rendered (configurable) to bound processing time.</p>
 */
@Service
public class PdfPageRenderer {

    private static final Logger log = LoggerFactory.getLogger(PdfPageRenderer.class);

    private final int maxPages;
    private final int dpi;

    public PdfPageRenderer(@Value("${app.extraction.max-pages:3}") int maxPages,
                           @Value("${app.extraction.render-dpi:300}") int dpi) {
        this.maxPages = Math.max(1, maxPages);
        this.dpi = Math.max(72, dpi);
    }

    public List<BufferedImage> render(Path file) {
        List<BufferedImage> images = new ArrayList<>();
        try (PDDocument document = Loader.loadPDF(file.toFile())) {
            PDFRenderer renderer = new PDFRenderer(document);
            int pages = Math.min(document.getNumberOfPages(), maxPages);
            for (int page = 0; page < pages; page++) {
                images.add(renderer.renderImageWithDPI(page, dpi, ImageType.RGB));
            }
        } catch (IOException ex) {
            log.warn("Could not render PDF pages: {}", ex.getMessage());
        }
        return images;
    }
}
