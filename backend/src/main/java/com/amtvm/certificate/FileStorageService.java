package com.amtvm.certificate;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Stores uploaded certificates safely.
 *
 * <p>Rules:</p>
 * <ul>
 *   <li>Only PDF, PNG and JPEG are accepted, checked by content sniffing (magic bytes),
 *       not merely by the client-supplied content type.</li>
 *   <li>The file is written under a generated UUID name, so a malicious filename
 *       cannot escape the upload directory or overwrite another document.</li>
 *   <li>The SHA-256 fingerprint is computed while streaming, without loading the
 *       whole file into memory.</li>
 * </ul>
 */
@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);

    private static final long MAX_BYTES = 10L * 1024 * 1024; // 10 MB
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "png", "jpg", "jpeg");

    private final Path root;

    public FileStorageService(@Value("${app.storage.upload-dir:uploads}") String uploadDir) throws IOException {
        this.root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(this.root);
        log.info("Certificate storage directory: {}", this.root);
    }

    public StoredFile store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("No file was provided.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("File is larger than the 10 MB limit.");
        }

        String originalName = sanitizeName(file.getOriginalFilename());
        String extension = extensionOf(originalName);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("Unsupported file type. Allowed: PDF, PNG, JPG.");
        }

        String detectedType = detectContentType(file);
        if (detectedType == null) {
            throw new IllegalArgumentException("File content does not match a supported document type.");
        }

        String storedName = UUID.randomUUID() + "." + extension;
        Path target = root.resolve(storedName).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Invalid file path.");
        }

        try (InputStream input = file.getInputStream();
             DigestInputStream digesting = new DigestInputStream(input, MessageDigest.getInstance("SHA-256"));
             OutputStream output = Files.newOutputStream(target)) {

            digesting.transferTo(output);
            String hash = HexFormat.of().formatHex(digesting.getMessageDigest().digest());

            return new StoredFile(originalName, storedName, detectedType, file.getSize(), hash,
                    target.toString());

        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available in this JVM", ex);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not store the uploaded file.", ex);
        }
    }

    /**
     * Deletes a stored document. Only paths inside the configured upload directory
     * are removed; the database row is deleted by the caller first.
     */
    public void delete(String storedPath) {
        if (storedPath == null || storedPath.isBlank()) {
            return;
        }
        Path target = Paths.get(storedPath).toAbsolutePath().normalize();
        if (!target.startsWith(root)) {
            log.warn("Refusing to delete a file outside the upload directory: {}", target);
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            log.warn("Could not delete stored file {}: {}", target, ex.getMessage());
        }
    }

    /**
     * Sniffs the first bytes of the file. Client-supplied content types are easy to
     * fake, so the bytes are the authority.
     */
    private String detectContentType(MultipartFile file) {
        byte[] header = new byte[8];
        try (InputStream input = file.getInputStream()) {
            int read = input.read(header);
            if (read < 4) {
                return null;
            }
        } catch (IOException ex) {
            return null;
        }

        // %PDF
        if (header[0] == 0x25 && header[1] == 0x50 && header[2] == 0x44 && header[3] == 0x46) {
            return "application/pdf";
        }
        // PNG: 89 50 4E 47
        if ((header[0] & 0xFF) == 0x89 && header[1] == 0x50 && header[2] == 0x4E && header[3] == 0x47) {
            return "image/png";
        }
        // JPEG: FF D8 FF
        if ((header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        return null;
    }

    private String sanitizeName(String name) {
        if (name == null || name.isBlank()) {
            return "certificate";
        }
        // Keep only the final path segment, then strip anything unusual.
        String base = Paths.get(name).getFileName().toString();
        return base.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
    }
}
