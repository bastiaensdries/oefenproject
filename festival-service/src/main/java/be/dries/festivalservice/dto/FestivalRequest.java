package be.dries.festivalservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * Incoming payload for creating a festival. Bean validation rejects blank names/locations
 * and a missing start date before the request reaches the service layer.
 */
public record FestivalRequest(
        @NotBlank String name,
        @NotBlank String location,
        @NotNull LocalDate startDate
) {
}
