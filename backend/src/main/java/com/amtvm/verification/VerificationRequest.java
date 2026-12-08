package com.amtvm.verification;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import com.amtvm.certificate.Certificate;
import com.amtvm.institution.Institution;
import com.amtvm.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * One verification run for one uploaded certificate.
 *
 * <p>Phase 4 creates the request and stores the evidence. Phase 5 fills in the
 * decision, trust score and confidence.</p>
 */
@Entity
@Table(name = "verification_requests")
public class VerificationRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "certificate_id", nullable = false)
    private Certificate certificate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by", nullable = false)
    private User requestedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "institution_id")
    private Institution institution;

    @Column(name = "register_number", length = 40)
    private String registerNumber;

    @Column(nullable = false, length = 30)
    private String status = "PENDING";

    @Column(length = 30)
    private String decision;

    @Column(name = "trust_score", precision = 5, scale = 4)
    private BigDecimal trustScore;

    @Column(precision = 5, scale = 4)
    private BigDecimal confidence;

    @Column(name = "review_note", length = 500)
    private String reviewNote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    protected VerificationRequest() {
        // required by JPA
    }

    public VerificationRequest(Certificate certificate, User requestedBy,
                               Institution institution, String registerNumber) {
        this.certificate = certificate;
        this.requestedBy = requestedBy;
        this.institution = institution;
        this.registerNumber = registerNumber;
    }

    public Long getId() {
        return id;
    }

    public Certificate getCertificate() {
        return certificate;
    }

    public User getRequestedBy() {
        return requestedBy;
    }

    public Institution getInstitution() {
        return institution;
    }

    public String getRegisterNumber() {
        return registerNumber;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDecision() {
        return decision;
    }

    public void setDecision(String decision) {
        this.decision = decision;
    }

    public BigDecimal getTrustScore() {
        return trustScore;
    }

    public void setTrustScore(BigDecimal trustScore) {
        this.trustScore = trustScore;
    }

    public BigDecimal getConfidence() {
        return confidence;
    }

    public void setConfidence(BigDecimal confidence) {
        this.confidence = confidence;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public String getReviewNote() {
        return reviewNote;
    }

    public User getReviewedBy() {
        return reviewedBy;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    /** Records a human review: who looked at it, when, and what they concluded. */
    public void applyReview(User reviewer, String note, LocalDateTime when) {
        this.reviewedBy = reviewer;
        this.reviewNote = note;
        this.reviewedAt = when;
    }
}
