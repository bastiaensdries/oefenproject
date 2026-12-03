package be.dries.reviewservice.config;

import be.dries.reviewservice.model.Review;
import be.dries.reviewservice.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Seeds test data on startup, but only when the collection is empty. This keeps restarts
 * idempotent: existing (and user-created) reviews are never duplicated.
 * festivalId refers to the rows seeded by festival-service (1 = Tomorrowland,
 * 2 = Rock Werchter, 3 = Pukkelpop).
 * The seeder can be switched off with app.seed.enabled=false, which the tests do so they control
 * their own fixtures. Without the property it stays on, so the dev and Docker setups are unchanged.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements CommandLineRunner {

    private final ReviewRepository repository;

    @Override
    public void run(String... args) {
        if (repository.count() > 0) {
            return;
        }
        repository.saveAll(List.of(
                Review.builder()
                        .festivalId(1L)
                        .author("Sofie")
                        .rating(5)
                        .comment("Best edition so far, the main stage line-up was incredible.")
                        .build(),
                Review.builder()
                        .festivalId(1L)
                        .author("Bram")
                        .rating(4)
                        .comment("Great atmosphere, but the queues at the bar were very long.")
                        .build(),
                Review.builder()
                        .festivalId(2L)
                        .author("Lena")
                        .rating(5)
                        .comment("Perfect sound and a very relaxed crowd.")
                        .build()
        ));
    }
}
