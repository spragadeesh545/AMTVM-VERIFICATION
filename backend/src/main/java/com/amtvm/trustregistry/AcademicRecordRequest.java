package com.amtvm.trustregistry;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Administrator form for one trusted academic record.
 *
 * <p>These records are MOCK trusted data in the prototype. They are the data a
 * verifier's certificate is checked against.</p>
 */
public record AcademicRecordRequest(
        @NotNull(message = "Choose an institution.")
        Long institutionId,

        @NotBlank(message = "Register number is required.")
        @Size(max = 40, message = "Register number must be at most 40 characters.")
        @Pattern(regexp = "[A-Za-z0-9._/-]{1,40}",
                message = "Register number may contain letters, numbers, dot, dash, slash or underscore.")
        String registerNumber,

        @NotBlank(message = "Student name is required.")
        @Size(max = 150, message = "Student name must be at most 150 characters.")
        String studentName,

        @NotBlank(message = "Course is required.")
        @Size(max = 120, message = "Course must be at most 120 characters.")
        String course,

        @Size(max = 120, message = "Department must be at most 120 characters.")
        String department,

        @DecimalMin(value = "0.00", message = "CGPA must be between 0 and 10.")
        @DecimalMax(value = "10.00", message = "CGPA must be between 0 and 10.")
        BigDecimal cgpa,

        @Min(value = 1950, message = "Passing year must be between 1950 and 2100.")
        @Max(value = 2100, message = "Passing year must be between 1950 and 2100.")
        Integer passingYear,

        @Size(max = 60, message = "Certificate ID must be at most 60 characters.")
        String certificateId) {
}
