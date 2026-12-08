package com.amtvm.verification;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VerificationRequestRepository extends JpaRepository<VerificationRequest, Long> {

    Optional<VerificationRequest> findByIdAndRequestedById(Long id, Long requestedById);

    List<VerificationRequest> findByRequestedByIdOrderByCreatedAtDesc(Long requestedById);

    List<VerificationRequest> findAllByOrderByCreatedAtDesc();

    List<VerificationRequest> findByCertificateIdOrderByCreatedAtDesc(Long certificateId);

    boolean existsByCertificateId(Long certificateId);
}
