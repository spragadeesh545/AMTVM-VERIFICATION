package com.amtvm.extraction;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * OCR for scanned documents.
 *
 * <p>This calls the installed Tesseract executable rather than binding to native
 * libraries. That keeps the build portable: the same jar works on any machine
 * with Tesseract on the PATH, and OCR can be disabled by configuration.</p>
 */
@Service
public class OcrService {

    private static final Logger log = LoggerFactory.getLogger(OcrService.class);

    private final boolean enabled;
    private final String tesseractPath;
    private final String languages;
    private final String tessdataDir;
    private final int timeoutSeconds;

    public OcrService(@Value("${app.ocr.enabled:true}") boolean enabled,
                      @Value("${app.ocr.tesseract-path:tesseract}") String tesseractPath,
                      @Value("${app.ocr.languages:eng}") String languages,
                      @Value("${app.ocr.tessdata-dir:}") String tessdataDir,
                      @Value("${app.ocr.timeout-seconds:60}") int timeoutSeconds) {
        this.enabled = enabled;
        this.tesseractPath = tesseractPath;
        this.languages = languages;
        this.tessdataDir = tessdataDir;
        this.timeoutSeconds = timeoutSeconds;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * @return recognised text, or an empty string if OCR is disabled or fails
     */
    public String extractText(BufferedImage image) {
        if (!enabled || image == null) {
            return "";
        }

        Path tempFile = null;
        try {
            tempFile = Files.createTempFile("amtvm-ocr-", ".png");
            ImageIO.write(image, "png", tempFile.toFile());

            List<String> command = new ArrayList<>(List.of(
                    tesseractPath, tempFile.toString(), "stdout", "-l", languages));
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.redirectError(ProcessBuilder.Redirect.DISCARD);
            if (tessdataDir != null && !tessdataDir.isBlank()) {
                builder.environment().put("TESSDATA_PREFIX", tessdataDir);
            }

            Process process = builder.start();
            String output;
            try (InputStream input = process.getInputStream()) {
                output = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }

            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                log.warn("OCR timed out after {} seconds", timeoutSeconds);
                return "";
            }
            return output;

        } catch (IOException ex) {
            log.warn("OCR could not run (is Tesseract installed and on PATH?): {}", ex.getMessage());
            return "";
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return "";
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                    // best effort
                }
            }
        }
    }
}
