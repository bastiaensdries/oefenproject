package be.dries.reviewservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Incoming payload for creating a review. Bean validation rejects an empty author, a missing or
 * non-positive festivalId, a rating outside 1-5 and an oversized comment before the service
 * layer is reached. comment is optional: @Size ignores null.
 *
 * Deliberate limitation: festivalId is only checked for presence and positivity, never for
 * existence. Verifying it would require a synchronous call to festival-service, which is
 * service-to-service communication and out of scope for this practice project.
 */
public record ReviewRequest(
        @NotNull @Positive Long festivalId,
        @NotBlank @Size(max = 100) String author,
        @NotNull @Min(1) @Max(5) Integer rating,
        @Size(max = 1000) String comment
) {
}
