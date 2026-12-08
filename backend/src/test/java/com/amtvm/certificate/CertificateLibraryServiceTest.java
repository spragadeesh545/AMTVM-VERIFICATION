package com.amtvm.certificate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.amtvm.user.UserRepository;
import com.amtvm.verification.VerificationRequestRepository;

@ExtendWith(MockitoExtension.class)
class CertificateLibraryServiceTest {

    @Mock private CertificateRepository certificateRepository;
    @Mock private VerificationRequestRepository requestRepository;
    @Mock private UserRepository userRepository;
    @Mock private CertificateService certificateService;
    @Mock private FileStorageService storageService;

    private CertificateLibraryService service;

    @BeforeEach
    void setUp() {
        service = new CertificateLibraryService(certificateRepository, requestRepository,
                userRepository, certificateService, storageService);
    }

    @Test
    @DisplayName("removing a library document turns off shared access but keeps the file")
    void removeFromLibraryKeepsFile() {
        Certificate certificate = certificate(5L, "/uploads/5.pdf");
        when(certificateRepository.findById(5L)).thenReturn(Optional.of(certificate));

        service.removeFromLibrary(5L);

        assertFalse(certificate.isShared());
        assertTrue(certificate.isLibraryDocument());
        verify(certificateRepository).save(certificate);
        verify(storageService, never()).delete("/uploads/5.pdf");
    }

    @Test
    @DisplayName("restoring a removed document shares it again")
    void restoreToLibrarySharesAgain() {
        Certificate certificate = certificate(5L, "/uploads/5.pdf");
        certificate.setShared(false);
        when(certificateRepository.findById(5L)).thenReturn(Optional.of(certificate));

        service.restoreToLibrary(5L);

        assertTrue(certificate.isShared());
        verify(certificateRepository).save(certificate);
    }

    @Test
    @DisplayName("a verifier's private upload is not part of the library")
    void removeRejectsPrivateCertificate() {
        Certificate certificate = certificate(5L, "/uploads/5.pdf");
        certificate.setLibraryDocument(false);
        when(certificateRepository.findById(5L)).thenReturn(Optional.of(certificate));

        assertThrows(IllegalArgumentException.class, () -> service.removeFromLibrary(5L));
        verify(certificateRepository, never()).save(certificate);
    }

    @Test
    @DisplayName("deleting a document with verification history is refused")
    void deleteRefusesDocumentWithHistory() {
        Certificate certificate = certificate(5L, "/uploads/5.pdf");
        when(certificateRepository.findById(5L)).thenReturn(Optional.of(certificate));
        when(requestRepository.existsByCertificateId(5L)).thenReturn(true);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.delete(5L));

        assertTrue(ex.getMessage().contains("Remove access"));
        verify(certificateRepository, never()).delete(certificate);
        verify(storageService, never()).delete("/uploads/5.pdf");
    }

    @Test
    @DisplayName("deleting an unverified document removes the row and the stored file")
    void deleteRemovesRowAndFile() {
        Certificate certificate = certificate(5L, "/uploads/5.pdf");
        when(certificateRepository.findById(5L)).thenReturn(Optional.of(certificate));
        when(requestRepository.existsByCertificateId(5L)).thenReturn(false);

        service.delete(5L);

        verify(certificateRepository).delete(certificate);
        verify(storageService).delete("/uploads/5.pdf");
    }

    @Test
    @DisplayName("a removed document can still be deleted when nobody verified it")
    void deleteRemovedDocumentWithoutHistory() {
        Certificate certificate = certificate(5L, "/uploads/5.pdf");
        certificate.setShared(false);
        when(certificateRepository.findById(5L)).thenReturn(Optional.of(certificate));
        when(requestRepository.existsByCertificateId(5L)).thenReturn(false);

        service.delete(5L);

        verify(certificateRepository).delete(certificate);
        verify(storageService).delete("/uploads/5.pdf");
    }

    private static Certificate certificate(Long id, String storagePath) {
        Certificate certificate = new Certificate(null, "certificate.pdf", "5.pdf",
                "application/pdf", 100L, "hash", storagePath);
        certificate.setShared(true);
        certificate.setLibraryDocument(true);
        ReflectionTestUtils.setField(certificate, "id", id);
        return certificate;
    }
}
