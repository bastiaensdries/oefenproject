package be.dries.festivalservice.controller;

import be.dries.festivalservice.TestcontainersConfiguration;
import be.dries.festivalservice.model.Festival;
import be.dries.festivalservice.repository.FestivalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests through the HTTP layer: controller, validation, service, mapper and the real
 * MySQL database from Testcontainers. Every test starts from an empty table because the database
 * is shared between test classes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class FestivalControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FestivalRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    @Test
    void getAllReturnsAllFestivals() throws Exception {
        repository.saveAll(List.of(
                festival("Tomorrowland", "Boom", LocalDate.of(2027, 7, 16)),
                festival("Rock Werchter", "Werchter", LocalDate.of(2027, 7, 1))
        ));

        mockMvc.perform(get("/festivals"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].name", containsInAnyOrder("Tomorrowland", "Rock Werchter")));
    }

    @Test
    void getByIdReturnsTheFestival() throws Exception {
        Festival saved = repository.save(
                festival("Pukkelpop", "Hasselt", LocalDate.of(2027, 8, 19)));

        mockMvc.perform(get("/festivals/{id}", saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getId()))
                .andExpect(jsonPath("$.name").value("Pukkelpop"))
                .andExpect(jsonPath("$.location").value("Hasselt"))
                .andExpect(jsonPath("$.startDate").value("2027-08-19"));
    }

    @Test
    void getByIdReturns404ForUnknownId() throws Exception {
        mockMvc.perform(get("/festivals/{id}", 999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Festival with id 999 was not found"))
                .andExpect(jsonPath("$.path").value("/festivals/999"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @Test
    void createReturns201AndPersistsTheFestival() throws Exception {
        String body = """
                {"name":"Graspop","location":"Dessel","startDate":"2027-06-18"}
                """;

        mockMvc.perform(post("/festivals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Graspop"))
                .andExpect(jsonPath("$.startDate").value("2027-06-18"));

        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.findAll())
                .singleElement()
                .satisfies(saved -> {
                    assertThat(saved.getName()).isEqualTo("Graspop");
                    assertThat(saved.getLocation()).isEqualTo("Dessel");
                    assertThat(saved.getStartDate()).isEqualTo(LocalDate.of(2027, 6, 18));
                });
    }

    @Test
    void createReturns400WithFieldErrorsForInvalidBody() throws Exception {
        String body = """
                {"name":"","location":"","startDate":null}
                """;

        mockMvc.perform(post("/festivals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.name").value("must not be blank"))
                .andExpect(jsonPath("$.fieldErrors.location").value("must not be blank"))
                .andExpect(jsonPath("$.fieldErrors.startDate").value("must not be null"));

        assertThat(repository.count()).isZero();
    }

    private Festival festival(String name, String location, LocalDate startDate) {
        return Festival.builder()
                .name(name)
                .location(location)
                .startDate(startDate)
                .build();
    }
}
