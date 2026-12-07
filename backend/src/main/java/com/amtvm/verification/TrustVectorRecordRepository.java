package com.amtvm.verification;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TrustVectorRecordRepository extends JpaRepository<TrustVectorRecord, Long> {

    Optional<TrustVectorRecord> findByVerificationRequestId(Long verificationRequestId);
}
