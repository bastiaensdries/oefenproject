package be.dries.reviewservice.repository;

import be.dries.reviewservice.model.Review;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

/**
 * Mongo repository for reviews. The derived query findByFestivalId becomes { festivalId: <id> },
 * which is the only lookup this service needs.
 */
public interface ReviewRepository extends MongoRepository<Review, String> {

    List<Review> findByFestivalId(Long festivalId);
}
