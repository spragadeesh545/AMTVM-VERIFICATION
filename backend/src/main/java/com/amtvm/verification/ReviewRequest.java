package com.amtvm.verification;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of a manual review.
 *
 * <p>A review is a short, human explanation of what the verifier decided after
 * looking at a result the engine could not settle on its own. It is stored with the
 * verification so the next person can see why.</p>
 */
public record ReviewRequest(
        @NotBlank(message = "Write a short review note.")
        @Size(max = 500, message = "Keep the review note under 500 characters.")
        String note) {
}
