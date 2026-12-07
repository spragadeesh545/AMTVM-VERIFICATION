package com.amtvm.verification;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportRecordRepository extends JpaRepository<ReportRecord, Long> {

    Optional<ReportRecord> findByVerificationRequestId(Long verificationRequestId);

    boolean existsByVerificationRequestId(Long verificationRequestId);
}
