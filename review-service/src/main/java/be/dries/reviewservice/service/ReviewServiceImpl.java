package be.dries.reviewservice.service;

import be.dries.reviewservice.dto.ReviewRequest;
import be.dries.reviewservice.dto.ReviewResponse;
import be.dries.reviewservice.mapper.ReviewMapper;
import be.dries.reviewservice.model.Review;
import be.dries.reviewservice.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Business logic for reviews.
 *
 * Deliberately no @Transactional: MongoDB transactions require a replica set, while the dev
 * database is a single mongod. It is not needed either: every write touches exactly one
 * document, which is atomic on its own.
 *
 * Deliberately no check that festivalId exists in festival-service: that would require a call
 * between services, which is out of scope for this practice project. A review can therefore
 * point to a festival that does not exist.
 */
@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository repository;
    private final ReviewMapper mapper;

    @Override
    public List<ReviewResponse> findByFestivalId(Long festivalId) {
        return repository.findByFestivalId(festivalId).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Override
    public ReviewResponse create(ReviewRequest request) {
        Review saved = repository.save(mapper.toEntity(request));
        return mapper.toResponse(saved);
    }
}
