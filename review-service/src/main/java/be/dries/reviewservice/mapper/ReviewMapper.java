package be.dries.reviewservice.mapper;

import be.dries.reviewservice.dto.ReviewRequest;
import be.dries.reviewservice.dto.ReviewResponse;
import be.dries.reviewservice.model.Review;
import org.springframework.stereotype.Component;

/**
 * Hand-written mapper between document and DTOs (no MapStruct). Kept as a bean so it can be
 * injected and unit tested on its own.
 */
@Component
public class ReviewMapper {

    public Review toEntity(ReviewRequest request) {
        return Review.builder()
                .festivalId(request.festivalId())
                .author(request.author())
                .rating(request.rating())
                .comment(request.comment())
                .build();
    }

    public ReviewResponse toResponse(Review review) {
        return new ReviewResponse(
                review.getId(),
                review.getFestivalId(),
                review.getAuthor(),
                review.getRating(),
                review.getComment()
        );
    }
}
