package be.dries.festivalservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Smoke test: the application context must start with the Testcontainers database.
 * Runs on the "test" profile, so the seeder is off and the dev database is never touched.
 * @AutoConfigureMockMvc is only here to keep the configuration identical to the integration
 * tests: a different configuration would create a second context and start a second container.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class FestivalServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
