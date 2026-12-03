package be.dries.festivalservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Incoming payload for creating a festival. Bean validation rejects blank or too long
 * names/locations and a missing start date before the request reaches the service layer.
 * The 255 limit matches the VARCHAR(255) columns of the entity, so an oversized value is
 * a client error (400) instead of a database error (500).
 */
public record FestivalRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 255) String location,
        @NotNull LocalDate startDate
) {
}
