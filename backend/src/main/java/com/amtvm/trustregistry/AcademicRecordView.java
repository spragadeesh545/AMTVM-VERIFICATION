package com.amtvm.trustregistry;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.amtvm.academicrecord.AcademicRecord;
import com.amtvm.institution.Institution;

/** One trusted academic record as shown in the administration table. */
public record AcademicRecordView(Long id,
                                 Long institutionId,
                                 String institutionCode,
                                 String institutionName,
                                 String registerNumber,
                                 String studentName,
                                 String course,
                                 String department,
                                 BigDecimal cgpa,
                                 Integer passingYear,
                                 String certificateId,
                                 String recordStatus,
                                 LocalDateTime createdAt,
                                 LocalDateTime updatedAt) {

    public static AcademicRecordView from(AcademicRecord record) {
        Institution institution = record.getInstitution();
        return new AcademicRecordView(
                record.getId(),
                institution == null ? null : institution.getId(),
                institution == null ? null : institution.getCode(),
                institution == null ? null : institution.getName(),
                record.getRegisterNumber(),
                record.getStudentName(),
                record.getCourse(),
                record.getDepartment(),
                record.getCgpa(),
                record.getPassingYear(),
                record.getCertificateId(),
                record.getRecordStatus(),
                record.getCreatedAt(),
                record.getUpdatedAt());
    }
}
