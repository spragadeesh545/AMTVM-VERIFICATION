package com.amtvm.extraction;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.imageio.ImageIO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Runs the full extraction pipeline for one uploaded document.
 *
 * <p>Pipeline:</p>
 * <ol>
 *   <li>PDF: read the text layer with PDFBox.</li>
 *   <li>Render pages to images for QR decoding.</li>
 *   <li>If there is no usable text layer, run OCR on the rendered pages.</li>
 *   <li>Images: decode QR and OCR directly.</li>
 *   <li>Parse academic fields from whatever text was recovered.</li>
 * </ol>
 *
 * <p>Every failure is reported as a warning. A certificate that cannot be read is
 * not a fraudulent certificate; it is a document with unavailable evidence.</p>
 */
@Service
public class CertificateExtractor {

    private static final Logger log = LoggerFactory.getLogger(CertificateExtractor.class);

    private final PdfTextExtractor pdfTextExtractor;
    private final PdfPageRenderer pageRenderer;
    private final QrCodeReader qrCodeReader;
    private final OcrService ocrService;
    private final CertificateFieldParser fieldParser;
    private final int minTextLength;

    public CertificateExtractor(PdfTextExtractor pdfTextExtractor,
                                PdfPageRenderer pageRenderer,
                                QrCodeReader qrCodeReader,
                                OcrService ocrService,
                                CertificateFieldParser fieldParser,
                                @Value("${app.extraction.min-text-length:40}") int minTextLength) {
        this.pdfTextExtractor = pdfTextExtractor;
        this.pageRenderer = pageRenderer;
        this.qrCodeReader = qrCodeReader;
        this.ocrService = ocrService;
        this.fieldParser = fieldParser;
        this.minTextLength = minTextLength;
    }

    public ExtractionResult extract(Path file, String contentType) {
        List<String> warnings = new ArrayList<>();
        Set<String> qrPayloads = new LinkedHashSet<>();
        StringBuilder text = new StringBuilder();
        String textSource = "NONE";
        int pageCount = 0;

        try {
            if ("application/pdf".equals(contentType)) {
                PdfText pdf = pdfTextExtractor.extract(file);
                pageCount = pdf.pageCount();

                List<BufferedImage> pages = pageRenderer.render(file);
                pages.forEach(image -> qrPayloads.addAll(qrCodeReader.decode(image)));

                String pdfText = pdf.text() == null ? "" : pdf.text().trim();
                if (pdfText.length() >= minTextLength) {
                    text.append(pdfText);
                    textSource = "PDF_TEXT";
                } else {
                    warnings.add("No usable PDF text layer found; OCR was used instead.");
                    String ocrText = runOcr(pages);
                    if (!ocrText.isBlank()) {
                        text.append(ocrText);
                        textSource = "OCR";
                    }
                }
            } else {
                pageCount = 1;
                BufferedImage image = ImageIO.read(file.toFile());
                if (image == null) {
                    warnings.add("The image could not be decoded.");
                } else {
                    qrPayloads.addAll(qrCodeReader.decode(image));
                    String ocrText = runOcr(List.of(image));
                    if (!ocrText.isBlank()) {
                        text.append(ocrText);
                        textSource = "OCR";
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Extraction failed for {}: {}", file.getFileName(), ex.getMessage());
            warnings.add("Extraction failed: " + ex.getMessage());
        }

        if (qrPayloads.isEmpty()) {
            warnings.add("No QR code was detected in this document.");
        }
        if (!ocrService.isEnabled()) {
            warnings.add("OCR is disabled in configuration.");
        }

        String fullText = text.toString().trim();
        if (fullText.isEmpty()) {
            warnings.add("No text could be extracted from this document.");
        }

        ExtractedFields fields = fieldParser.parse(fullText);

        return new ExtractionResult(fullText, textSource, pageCount,
                List.copyOf(qrPayloads), fields, List.copyOf(warnings));
    }

    private String runOcr(List<BufferedImage> pages) {
        StringBuilder ocrText = new StringBuilder();
        for (BufferedImage page : pages) {
            ocrText.append(ocrService.extractText(page)).append('\n');
        }
        return ocrText.toString().trim();
    }
}
