package be.dries.festivalservice.service;

import be.dries.festivalservice.dto.FestivalRequest;
import be.dries.festivalservice.dto.FestivalResponse;
import be.dries.festivalservice.exception.FestivalNotFoundException;
import be.dries.festivalservice.mapper.FestivalMapper;
import be.dries.festivalservice.model.Festival;
import be.dries.festivalservice.repository.FestivalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Business logic for festivals. Transactions live here (not in the controller or repository),
 * read-only methods are marked as such so Hibernate can skip dirty checking.
 */
@Service
@RequiredArgsConstructor
public class FestivalServiceImpl implements FestivalService {

    private final FestivalRepository repository;
    private final FestivalMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public List<FestivalResponse> findAll() {
        return repository.findAll().stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public FestivalResponse findById(Long id) {
        return repository.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new FestivalNotFoundException(id));
    }

    @Override
    @Transactional
    public FestivalResponse create(FestivalRequest request) {
        Festival saved = repository.save(mapper.toEntity(request));
        return mapper.toResponse(saved);
    }
}
