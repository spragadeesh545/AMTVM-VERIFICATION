package com.amtvm.certificate;

/**
 * Result of safely storing an uploaded file.
 *
 * @param originalFilename the name supplied by the client (kept only for display)
 * @param storedFilename   the server-generated name actually used on disk
 * @param contentType      validated media type
 * @param size             size in bytes
 * @param sha256Hash       lowercase hex SHA-256 of the exact bytes
 * @param path             absolute path of the stored file
 */
public record StoredFile(String originalFilename,
                         String storedFilename,
                         String contentType,
                         long size,
                         String sha256Hash,
                         String path) {
}
