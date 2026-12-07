package com.amtvm.evaluation;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

import org.springframework.web.multipart.MultipartFile;

/**
 * A {@link MultipartFile} backed by a file on disk.
 *
 * <p>The evaluation runner needs to feed the real upload workflow, but it has no HTTP
 * request. This adapter lets it reuse {@code CertificateService} exactly as the web
 * controller does, so the evaluation exercises the same storage and extraction code.</p>
 */
final class FileMultipartFile implements MultipartFile {

    private final Path path;
    private final String contentType;

    FileMultipartFile(Path path) {
        this.path = path;
        this.contentType = contentType(path);
    }

    @Override
    public String getName() {
        return "file";
    }

    @Override
    public String getOriginalFilename() {
        return path.getFileName().toString();
    }

    @Override
    public String getContentType() {
        return contentType;
    }

    @Override
    public boolean isEmpty() {
        return size() == 0;
    }

    @Override
    public long getSize() {
        return size();
    }

    @Override
    public byte[] getBytes() throws IOException {
        return Files.readAllBytes(path);
    }

    @Override
    public InputStream getInputStream() throws IOException {
        return Files.newInputStream(path);
    }

    @Override
    public void transferTo(File destination) throws IOException {
        Files.copy(path, destination.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private long size() {
        try {
            return Files.size(path);
        } catch (IOException ex) {
            return 0;
        }
    }

    private static String contentType(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".pdf")) {
            return "application/pdf";
        }
        if (name.endsWith(".png")) {
            return "image/png";
        }
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        return "application/octet-stream";
    }
}
