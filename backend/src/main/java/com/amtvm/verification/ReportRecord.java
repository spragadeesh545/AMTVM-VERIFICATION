package com.amtvm.verification;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A generated PDF report for one verification.
 *
 * <p>One report per request, enforced by the unique key on
 * {@code verification_request_id}. Regenerating returns the existing document
 * instead of creating a second one.</p>
 */
@Entity
@Table(name = "verification_reports")
public class ReportRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "verification_request_id", nullable = false, unique = true)
    private Long verificationRequestId;

    @Column(name = "report_reference", nullable = false, unique = true, length = 40)
    private String reportReference;

    @Column(name = "generated_by")
    private Long generatedBy;

    @Column(name = "generated_at", nullable = false)
    private LocalDateTime generatedAt = LocalDateTime.now();

    @Column(name = "file_path", length = 500)
    private String filePath;

    @Column(columnDefinition = "TEXT")
    private String summary;

    protected ReportRecord() {
        // required by JPA
    }

    public ReportRecord(Long verificationRequestId, String reportReference, Long generatedBy,
                        String filePath, String summary) {
        this.verificationRequestId = verificationRequestId;
        this.reportReference = reportReference;
        this.generatedBy = generatedBy;
        this.filePath = filePath;
        this.summary = summary;
    }

    public Long getId() {
        return id;
    }

    public Long getVerificationRequestId() {
        return verificationRequestId;
    }

    public String getReportReference() {
        return reportReference;
    }

    public Long getGeneratedBy() {
        return generatedBy;
    }

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    public String getFilePath() {
        return filePath;
    }

    public String getSummary() {
        return summary;
    }
}
