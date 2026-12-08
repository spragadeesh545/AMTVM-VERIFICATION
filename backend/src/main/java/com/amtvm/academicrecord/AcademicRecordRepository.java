package com.amtvm.academicrecord;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AcademicRecordRepository extends JpaRepository<AcademicRecord, Long> {

    String ACTIVE = "ACTIVE";

    /**
     * Looks up the trusted record for a register number at a specific institution.
     * Register numbers are only unique within an institution, so both are required.
     */
    Optional<AcademicRecord> findByInstitutionIdAndRegisterNumber(Long institutionId, String registerNumber);

    /**
     * Active-only lookup used by verification. A retired record must no longer be
     * treated as trusted data.
     */
    Optional<AcademicRecord> findByInstitutionIdAndRegisterNumberAndRecordStatus(
            Long institutionId, String registerNumber, String recordStatus);

    /**
     * Finds records for a register number across all institutions. Used when the
     * issuing institution is not known from the document itself.
     */
    List<AcademicRecord> findByRegisterNumber(String registerNumber);

    List<AcademicRecord> findByRegisterNumberAndRecordStatus(String registerNumber, String recordStatus);

    boolean existsByInstitutionIdAndRegisterNumber(Long institutionId, String registerNumber);

    boolean existsByInstitutionIdAndRegisterNumberAndIdNot(Long institutionId, String registerNumber, Long id);

    /** Administration list: newest edits first, with the institution loaded. */
    @Query("""
            select record from AcademicRecord record
            join fetch record.institution
            order by record.institution.name asc, record.registerNumber asc
            """)
    List<AcademicRecord> findAllWithInstitution();
}
