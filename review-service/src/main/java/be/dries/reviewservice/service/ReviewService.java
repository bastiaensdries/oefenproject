package be.dries.reviewservice.service;

import be.dries.reviewservice.dto.ReviewRequest;
import be.dries.reviewservice.dto.ReviewResponse;

import java.util.List;

/**
 * Business operations on reviews. The controller only knows this interface, never the
 * implementation or the repository.
 */
public interface ReviewService {

    List<ReviewResponse> findByFestivalId(Long festivalId);

    ReviewResponse create(ReviewRequest request);
}
