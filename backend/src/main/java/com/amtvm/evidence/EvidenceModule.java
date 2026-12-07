package com.amtvm.evidence;

/**
 * Contract implemented by every evidence source.
 *
 * <p>Implementations must be pure: same context in, same result out. No database,
 * no network, no clock. That makes each one straightforward to unit test.</p>
 */
public interface EvidenceModule {

    EvidenceType type();

    EvidenceResult evaluate(EvidenceContext context);
}
