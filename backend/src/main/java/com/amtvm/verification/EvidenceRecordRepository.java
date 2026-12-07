package com.amtvm.verification;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EvidenceRecordRepository extends JpaRepository<EvidenceRecord, Long> {

    List<EvidenceRecord> findByVerificationRequestIdOrderByIdAsc(Long verificationRequestId);
}
