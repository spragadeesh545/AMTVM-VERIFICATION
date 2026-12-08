package com.amtvm.certificate;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CertificateRepository extends JpaRepository<Certificate, Long> {

    Optional<Certificate> findFirstBySha256Hash(String sha256Hash);

    boolean existsBySha256Hash(String sha256Hash);

    long countBySha256Hash(String sha256Hash);

    List<Certificate> findBySharedTrueOrderByUploadedAtDesc();

    List<Certificate> findByLibraryDocumentTrueOrderByUploadedAtDesc();
}
