package be.dries.festivalservice.repository;

import be.dries.festivalservice.model.Festival;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data generates the implementation; no custom queries are needed for now.
 */
public interface FestivalRepository extends JpaRepository<Festival, Long> {
}
