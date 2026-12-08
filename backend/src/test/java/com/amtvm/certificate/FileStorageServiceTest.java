package com.amtvm.certificate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

/**
 * Safety tests for the upload boundary.
 *
 * <p>A verifier tool must reject bad input predictably: wrong type, fake type,
 * oversized file, empty file. These are not model rules, but they are part of the
 * platform being reliable.</p>
 */
class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("an empty upload is rejected")
    void emptyUploadIsRejected() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "file", "empty.pdf", "application/pdf", new byte[0]);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.store(file));
        assertTrue(error.getMessage().contains("No file"), error.getMessage());
    }

    @Test
    @DisplayName("a file over 10 MB is rejected")
    void oversizedUploadIsRejected() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());
        byte[] bytes = new byte[10 * 1024 * 1024 + 1];
        bytes[0] = 0x25;
        bytes[1] = 0x50;
        bytes[2] = 0x44;
        bytes[3] = 0x46;
        MockMultipartFile file = new MockMultipartFile(
                "file", "large.pdf", "application/pdf", bytes);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.store(file));
        assertTrue(error.getMessage().contains("10 MB"), error.getMessage());
    }

    @Test
    @DisplayName("an unsupported extension is rejected even with valid PDF bytes")
    void unsupportedExtensionIsRejected() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "file", "notes.txt", "text/plain", "%PDF-1.7 fake".getBytes(StandardCharsets.UTF_8));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.store(file));
        assertTrue(error.getMessage().contains("Unsupported file type"), error.getMessage());
    }

    @Test
    @DisplayName("a .pdf file whose bytes are not a PDF is rejected")
    void fakeContentTypeIsRejected() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "file", "notes.pdf", "application/pdf", "hello world".getBytes(StandardCharsets.UTF_8));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.store(file));
        assertTrue(error.getMessage().contains("content does not match"), error.getMessage());
    }

    @Test
    @DisplayName("a real PDF is stored with the sniffed type and its SHA-256")
    void pdfIsStoredWithHash() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());
        byte[] bytes = "%PDF-1.7\nabc".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file", "certificate.pdf", "application/pdf", bytes);

        StoredFile stored = service.store(file);

        assertEquals("application/pdf", stored.contentType());
        assertEquals(bytes.length, stored.size());
        assertEquals(64, stored.sha256Hash().length());
        assertTrue(Files.isRegularFile(Path.of(stored.path())));
        assertEquals(stored.sha256Hash(), sha256(bytes));
    }

    @Test
    @DisplayName("a PNG is accepted and identified from its magic bytes")
    void pngIsSniffed() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());
        byte[] bytes = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00};
        MockMultipartFile file = new MockMultipartFile(
                "file", "scan.png", "image/png", bytes);

        StoredFile stored = service.store(file);

        assertEquals("image/png", stored.contentType());
        assertTrue(stored.storedFilename().endsWith(".png"));
    }

    @Test
    @DisplayName("a JPEG is accepted and identified from its magic bytes")
    void jpegIsSniffed() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());
        byte[] bytes = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
        MockMultipartFile file = new MockMultipartFile(
                "file", "photo.jpg", "image/jpeg", bytes);

        StoredFile stored = service.store(file);

        assertEquals("image/jpeg", stored.contentType());
        assertTrue(stored.storedFilename().endsWith(".jpg"));
    }

    @Test
    @DisplayName("a path in the filename cannot escape the upload directory")
    void pathTraversalNameIsSanitised() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());
        byte[] bytes = "%PDF-1.7\nabc".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file", "..\\..\\evil.pdf", "application/pdf", bytes);

        StoredFile stored = service.store(file);

        assertFalse(stored.originalFilename().contains(".."), stored.originalFilename());
        assertFalse(stored.storedFilename().contains(".."), stored.storedFilename());
        assertTrue(Path.of(stored.path()).normalize().startsWith(tempDir.normalize()));
    }

    private static String sha256(byte[] bytes) throws Exception {
        java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
        return java.util.HexFormat.of().formatHex(digest.digest(bytes));
    }
}
