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
 * Stored copy of the trust engine's output for one verification.
 *
 * <p>The engine itself never touches the database; this entity is written by
 * {@link VerificationService} so the full reasoning can be shown again later.</p>
 */
@Entity
@Table(name = "trust_vectors")
public class TrustVectorRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "verification_request_id", nullable = false, unique = true)
    private Long verificationRequestId;

    @Column(name = "vector_json", columnDefinition = "json")
    private String vectorJson;

    @Column(name = "conflicts_json", columnDefinition = "json")
    private String conflictsJson;

    @Column(name = "weights_json", columnDefinition = "json")
    private String weightsJson;

    @Column(name = "final_score", precision = 5, scale = 4)
    private BigDecimal finalScore;

    @Column(precision = 5, scale = 4)
    private BigDecimal confidence;

    @Column(length = 30)
    private String decision;

    @Column(name = "model_version", nullable = false, length = 20)
    private String modelVersion;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected TrustVectorRecord() {
        // required by JPA
    }

    public TrustVectorRecord(Long verificationRequestId, String vectorJson, String conflictsJson,
                             String weightsJson, BigDecimal finalScore, BigDecimal confidence,
                             String decision, String modelVersion) {
        this.verificationRequestId = verificationRequestId;
        this.vectorJson = vectorJson;
        this.conflictsJson = conflictsJson;
        this.weightsJson = weightsJson;
        this.finalScore = finalScore;
        this.confidence = confidence;
        this.decision = decision;
        this.modelVersion = modelVersion;
    }

    public Long getId() {
        return id;
    }

    public Long getVerificationRequestId() {
        return verificationRequestId;
    }

    public String getVectorJson() {
        return vectorJson;
    }

    public String getConflictsJson() {
        return conflictsJson;
    }

    public String getWeightsJson() {
        return weightsJson;
    }

    public BigDecimal getFinalScore() {
        return finalScore;
    }

    public BigDecimal getConfidence() {
        return confidence;
    }

    public String getDecision() {
        return decision;
    }

    public String getModelVersion() {
        return modelVersion;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
