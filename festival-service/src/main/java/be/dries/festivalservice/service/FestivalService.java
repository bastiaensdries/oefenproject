package be.dries.festivalservice.service;

import be.dries.festivalservice.dto.FestivalRequest;
import be.dries.festivalservice.dto.FestivalResponse;

import java.util.List;

/**
 * Contract used by the controller. The controller never depends on the implementation.
 */
public interface FestivalService {

    List<FestivalResponse> findAll();

    FestivalResponse findById(Long id);

    FestivalResponse create(FestivalRequest request);
}
