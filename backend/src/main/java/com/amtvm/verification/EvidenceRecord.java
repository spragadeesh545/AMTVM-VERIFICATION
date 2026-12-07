package com.amtvm.verification;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Stored finding of one evidence source for one verification request.
 *
 * <p>The request is referenced by id rather than by an entity association: the rows
 * are written once and never navigated back to, so a plain id keeps the mapping
 * simple.</p>
 */
@Entity
@Table(name = "evidence_results")
public class EvidenceRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "verification_request_id", nullable = false)
    private Long verificationRequestId;

    @Column(name = "evidence_type", nullable = false, length = 40)
    private String evidenceType;

    @Column(nullable = false)
    private boolean available = true;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "trust_value", precision = 5, scale = 4)
    private BigDecimal trustValue;

    @Column(precision = 5, scale = 4)
    private BigDecimal weight;

    @Column(columnDefinition = "TEXT")
    private String explanation;

    @Column(columnDefinition = "json")
    private String details;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected EvidenceRecord() {
        // required by JPA
    }

    public EvidenceRecord(Long verificationRequestId, String evidenceType, boolean available,
                          String status, BigDecimal trustValue, BigDecimal weight,
                          String explanation, String details) {
        this.verificationRequestId = verificationRequestId;
        this.evidenceType = evidenceType;
        this.available = available;
        this.status = status;
        this.trustValue = trustValue;
        this.weight = weight;
        this.explanation = explanation;
        this.details = details;
    }

    public Long getId() {
        return id;
    }

    public Long getVerificationRequestId() {
        return verificationRequestId;
    }

    public String getEvidenceType() {
        return evidenceType;
    }

    public boolean isAvailable() {
        return available;
    }

    public String getStatus() {
        return status;
    }

    public BigDecimal getTrustValue() {
        return trustValue;
    }

    public BigDecimal getWeight() {
        return weight;
    }

    public String getExplanation() {
        return explanation;
    }

    public String getDetails() {
        return details;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
