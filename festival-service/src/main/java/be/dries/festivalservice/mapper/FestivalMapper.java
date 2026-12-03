package be.dries.festivalservice.mapper;

import be.dries.festivalservice.dto.FestivalRequest;
import be.dries.festivalservice.dto.FestivalResponse;
import be.dries.festivalservice.model.Festival;
import org.springframework.stereotype.Component;

/**
 * Hand-written mapper between entity and DTOs (no MapStruct). Kept as a bean so it can be
 * injected and unit tested on its own.
 */
@Component
public class FestivalMapper {

    public Festival toEntity(FestivalRequest request) {
        return Festival.builder()
                .name(request.name())
                .location(request.location())
                .startDate(request.startDate())
                .build();
    }

    public FestivalResponse toResponse(Festival festival) {
        return new FestivalResponse(
                festival.getId(),
                festival.getName(),
                festival.getLocation(),
                festival.getStartDate()
        );
    }
}
