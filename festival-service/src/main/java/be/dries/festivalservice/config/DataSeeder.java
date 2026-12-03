package be.dries.festivalservice.config;

import be.dries.festivalservice.model.Festival;
import be.dries.festivalservice.repository.FestivalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * Seeds test data on startup, but only when the table is empty. This keeps restarts idempotent:
 * existing (and user-created) rows are never duplicated.
 * The seeder can be switched off with app.seed.enabled=false, which the tests do so they control
 * their own fixtures. Without the property it stays on, so the dev and Docker setups are unchanged.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements CommandLineRunner {

    private final FestivalRepository repository;

    @Override
    public void run(String... args) {
        if (repository.count() > 0) {
            return;
        }
        repository.saveAll(List.of(
                Festival.builder()
                        .name("Tomorrowland")
                        .location("Boom")
                        .startDate(LocalDate.of(2027, 7, 16))
                        .build(),
                Festival.builder()
                        .name("Rock Werchter")
                        .location("Werchter")
                        .startDate(LocalDate.of(2027, 7, 1))
                        .build(),
                Festival.builder()
                        .name("Pukkelpop")
                        .location("Hasselt")
                        .startDate(LocalDate.of(2027, 8, 19))
                        .build()
        ));
    }
}
