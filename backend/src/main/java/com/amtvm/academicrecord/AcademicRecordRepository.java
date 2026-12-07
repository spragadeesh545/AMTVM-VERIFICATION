package com.amtvm.academicrecord;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AcademicRecordRepository extends JpaRepository<AcademicRecord, Long> {

    /**
     * Looks up the trusted record for a register number at a specific institution.
     * Register numbers are only unique within an institution, so both are required.
     */
    Optional<AcademicRecord> findByInstitutionIdAndRegisterNumber(Long institutionId, String registerNumber);

    /**
     * Finds records for a register number across all institutions. Used when the
     * issuing institution is not known from the document itself.
     */
    List<AcademicRecord> findByRegisterNumber(String registerNumber);
}
