package com.amtvm.trust;

import java.util.List;
import java.util.Map;

import com.amtvm.evidence.EvidenceType;

/**
 * The engine's complete, explainable output for one certificate.
 *
 * <p>Nothing here is hidden from the report: the score, the confidence, the decision,
 * the reason, every contradiction, and the share of the vote each source carried.</p>
 *
 * @param score          weighted support for the certificate, 0.0 .. 1.0
 * @param confidence     how much could be checked and how far the checks agreed
 * @param decision       one of the four allowed outcomes
 * @param reason         plain-language justification of the decision
 * @param coverage       share of total weight that was actually usable
 * @param recordConfirmed true when the trusted record was available and matched
 * @param conflicts      contradictions found, strongest first
 * @param weightShare    fraction of the available vote carried by each source
 * @param trustValues    the raw trust vector the score was computed from
 */
public record TrustVector(double score,
                          double confidence,
                          Decision decision,
                          String reason,
                          double coverage,
                          boolean recordConfirmed,
                          List<Conflict> conflicts,
                          Map<EvidenceType, Double> weightShare,
                          Map<EvidenceType, Double> trustValues) {

    public TrustVector {
        conflicts = conflicts == null ? List.of() : List.copyOf(conflicts);
        weightShare = weightShare == null ? Map.of() : Map.copyOf(weightShare);
        trustValues = trustValues == null ? Map.of() : Map.copyOf(trustValues);
    }

    public boolean hasConflicts() {
        return !conflicts.isEmpty();
    }
}
