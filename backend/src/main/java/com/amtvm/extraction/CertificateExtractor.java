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
    private final boolean denoiseRetry;

    public CertificateExtractor(PdfTextExtractor pdfTextExtractor,
                                PdfPageRenderer pageRenderer,
                                QrCodeReader qrCodeReader,
                                OcrService ocrService,
                                CertificateFieldParser fieldParser,
                                @Value("${app.extraction.min-text-length:40}") int minTextLength,
                                @Value("${app.extraction.denoise-retry:true}") boolean denoiseRetry) {
        this.pdfTextExtractor = pdfTextExtractor;
        this.pageRenderer = pageRenderer;
        this.qrCodeReader = qrCodeReader;
        this.ocrService = ocrService;
        this.fieldParser = fieldParser;
        this.minTextLength = minTextLength;
        this.denoiseRetry = denoiseRetry;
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
                pages.forEach(image -> qrPayloads.addAll(decodeQr(image, warnings)));

                String pdfText = pdf.text() == null ? "" : pdf.text().trim();
                if (pdfText.length() >= minTextLength) {
                    text.append(pdfText);
                    textSource = "PDF_TEXT";
                } else {
                    warnings.add("No usable PDF text layer found; OCR was used instead.");
                    String ocrText = runOcr(pages, warnings);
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
                    qrPayloads.addAll(decodeQr(image, warnings));
                    String ocrText = runOcr(List.of(image), warnings);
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

    private static final int PLAUSIBILITY_CHECKS = 5;

    /**
     * Decodes QR codes, retrying once on a median-cleaned copy when the first read
     * finds nothing. The retry only runs on failure, so a clean document is never
     * pre-processed and its timing is unchanged.
     */
    private List<String> decodeQr(BufferedImage image, List<String> warnings) {
        List<String> payloads = qrCodeReader.decode(image);
        if (!payloads.isEmpty() || !denoiseRetry) {
            return payloads;
        }
        List<String> retried = qrCodeReader.decode(ImageCleaner.median3x3(image));
        if (!retried.isEmpty()) {
            addOnce(warnings, "The scan was noisy; a median clean-up retry was needed to read the QR code.");
        }
        return retried;
    }

    /**
     * Runs OCR, and on a weak first read retries once on median-cleaned pages.
     *
     * <p>A noisy scan often yields text that parses into fields with the wrong values,
     * so counting fields alone is not enough. A first read is accepted unchanged only
     * when all seven fields are present and the values are structurally plausible
     * (register format, CGPA range, year range, two-word name, certificate ID).
     * Otherwise the cleaned copy is read too, and the better candidate wins by field
     * count, then plausibility, then text length.</p>
     */
    private String runOcr(List<BufferedImage> pages, List<String> warnings) {
        String firstPass = ocrPages(pages);
        if (!denoiseRetry || isStrongRead(firstPass)) {
            return firstPass;
        }

        List<BufferedImage> cleaned = pages.stream()
                .map(ImageCleaner::median3x3)
                .toList();
        String cleanedPass = ocrPages(cleaned);
        if (isBetterRead(cleanedPass, firstPass)) {
            addOnce(warnings, "The scan was noisy; a median clean-up retry recovered a better read.");
            return cleanedPass;
        }
        return firstPass;
    }

    private String ocrPages(List<BufferedImage> pages) {
        StringBuilder text = new StringBuilder();
        for (BufferedImage page : pages) {
            text.append(ocrService.extractText(page)).append('\n');
        }
        return text.toString().trim();
    }

    private boolean isStrongRead(String text) {
        return fieldsFound(text) == 7 && plausibility(text) == PLAUSIBILITY_CHECKS;
    }

    private boolean isBetterRead(String candidate, String current) {
        int candidateFields = fieldsFound(candidate);
        int currentFields = fieldsFound(current);
        if (candidateFields != currentFields) {
            return candidateFields > currentFields;
        }

        int candidatePlausibility = plausibility(candidate);
        int currentPlausibility = plausibility(current);
        if (candidatePlausibility != currentPlausibility) {
            return candidatePlausibility > currentPlausibility;
        }
        return candidate.length() > current.length();
    }

    /** Counts the structural checks that pass, 0..{@link #PLAUSIBILITY_CHECKS}. */
    private int plausibility(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        ExtractedFields fields = fieldParser.parse(text);
        int score = 0;

        if (fields.registerNumber() != null
                && fields.registerNumber().trim().matches("[0-9]{2}[A-Za-z]{2}[0-9]{3}")) {
            score++;
        }
        Double cgpa = parseDouble(fields.cgpa());
        if (cgpa != null && cgpa >= 0.0 && cgpa <= 10.0) {
            score++;
        }
        Integer year = parseInteger(fields.passingYear());
        if (year != null && year >= 1980 && year <= 2100) {
            score++;
        }
        if (fields.studentName() != null
                && fields.studentName().trim().split("\\s+").length >= 2) {
            score++;
        }
        if (notBlank(fields.certificateId())) {
            score++;
        }
        return score;
    }

    private int fieldsFound(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        ExtractedFields fields = fieldParser.parse(text);
        int count = 0;
        if (notBlank(fields.studentName())) {
            count++;
        }
        if (notBlank(fields.registerNumber())) {
            count++;
        }
        if (notBlank(fields.course())) {
            count++;
        }
        if (notBlank(fields.department())) {
            count++;
        }
        if (notBlank(fields.cgpa())) {
            count++;
        }
        if (notBlank(fields.passingYear())) {
            count++;
        }
        if (notBlank(fields.certificateId())) {
            count++;
        }
        return count;
    }

    private static Double parseDouble(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Integer parseInteger(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static void addOnce(List<String> warnings, String warning) {
        if (!warnings.contains(warning)) {
            warnings.add(warning);
        }
    }
}
