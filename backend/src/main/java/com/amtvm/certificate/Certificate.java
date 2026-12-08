package com.amtvm.certificate;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import com.amtvm.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A stored certificate document.
 *
 * <p>The SHA-256 fingerprint is the document's identity: two uploads of the same
 * bytes produce the same hash. Phase 4 uses this for duplicate detection.</p>
 */
@Entity
@Table(name = "certificates")
public class Certificate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uploaded_by")
    private User uploadedBy;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "stored_filename", nullable = false, length = 255)
    private String storedFilename;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "file_size", nullable = false)
    private long fileSize;

    @Column(name = "sha256_hash", nullable = false, length = 64)
    private String sha256Hash;

    @Column(name = "storage_path", nullable = false, length = 500)
    private String storagePath;

    /**
     * A shared certificate belongs to the administrator's library: any verifier
     * may open and verify it. A private certificate is a verifier's own upload.
     */
    @Column(nullable = false)
    private boolean shared = false;

    /**
     * True for a document that was uploaded by an administrator into the library.
     * It stays true after {@link #shared} is cleared, so the administrator can
     * still list, restore or delete a removed document.
     */
    @Column(name = "library_document", nullable = false)
    private boolean libraryDocument = false;

    @CreationTimestamp
    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private LocalDateTime uploadedAt;

    protected Certificate() {
        // required by JPA
    }

    public Certificate(User uploadedBy, String originalFilename, String storedFilename,
                       String contentType, long fileSize, String sha256Hash, String storagePath) {
        this.uploadedBy = uploadedBy;
        this.originalFilename = originalFilename;
        this.storedFilename = storedFilename;
        this.contentType = contentType;
        this.fileSize = fileSize;
        this.sha256Hash = sha256Hash;
        this.storagePath = storagePath;
    }

    public Long getId() {
        return id;
    }

    public User getUploadedBy() {
        return uploadedBy;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getStoredFilename() {
        return storedFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public long getFileSize() {
        return fileSize;
    }

    public String getSha256Hash() {
        return sha256Hash;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public boolean isShared() {
        return shared;
    }

    public void setShared(boolean shared) {
        this.shared = shared;
    }

    public boolean isLibraryDocument() {
        return libraryDocument;
    }

    public void setLibraryDocument(boolean libraryDocument) {
        this.libraryDocument = libraryDocument;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }
}
