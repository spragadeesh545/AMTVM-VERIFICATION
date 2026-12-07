package com.amtvm.verification;

import jakarta.validation.constraints.NotNull;

/**
 * Body of {@code POST /api/verifications}.
 */
public record VerifyRequest(
        @NotNull(message = "certificateId is required") Long certificateId) {
}
