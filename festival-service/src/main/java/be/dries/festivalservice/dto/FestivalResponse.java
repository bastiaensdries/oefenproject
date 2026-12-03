package be.dries.festivalservice.dto;

import java.time.LocalDate;

/**
 * Outgoing representation of a festival. A separate record keeps the entity out of the API.
 */
public record FestivalResponse(
        Long id,
        String name,
        String location,
        LocalDate startDate
) {
}
