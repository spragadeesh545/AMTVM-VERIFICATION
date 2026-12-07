package com.amtvm.evidence;

/**
 * Plain snapshot of an institution's trusted academic record.
 *
 * <p>Evidence modules receive this instead of the JPA entity, so they can be unit
 * tested without a database.</p>
 */
public record TrustedRecord(String registerNumber,
                            String studentName,
                            String course,
                            String department,
                            String cgpa,
                            Integer passingYear,
                            String certificateId,
                            String institutionCode,
                            String institutionName,
                            String verificationChannel) {
}
