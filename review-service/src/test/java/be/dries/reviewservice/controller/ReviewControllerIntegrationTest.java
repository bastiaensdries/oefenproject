package be.dries.reviewservice.controller;

import be.dries.reviewservice.TestcontainersConfiguration;
import be.dries.reviewservice.model.Review;
import be.dries.reviewservice.repository.ReviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests through the HTTP layer: controller, validation, service, mapper and the real
 * MongoDB database from Testcontainers. Every test starts from an empty collection because the
 * database is shared between test classes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class ReviewControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ReviewRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    @Test
    void findByFestivalIdReturnsOnlyReviewsOfThatFestival() throws Exception {
        repository.saveAll(java.util.List.of(
                review(1L, "Sofie", 5, "Best edition so far."),
                review(1L, "Bram", 4, "Long bar queues."),
                review(2L, "Lena", 5, "Relaxed crowd.")
        ));

        mockMvc.perform(get("/reviews/festival/{festivalId}", 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].author", containsInAnyOrder("Sofie", "Bram")))
                .andExpect(jsonPath("$[*].festivalId", containsInAnyOrder(1, 1)));
    }

    @Test
    void findByFestivalIdReturnsEmptyListWhenThereAreNoReviews() throws Exception {
        // "No reviews yet" is a normal state: 200 with an empty array instead of a 404.
        mockMvc.perform(get("/reviews/festival/{festivalId}", 999))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void createReturns201AndPersistsTheReview() throws Exception {
        String body = """
                {"festivalId":3,"author":"Dries","rating":4,"comment":"Nice line-up."}
                """;

        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.festivalId").value(3))
                .andExpect(jsonPath("$.author").value("Dries"))
                .andExpect(jsonPath("$.rating").value(4));

        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.findAll())
                .singleElement()
                .satisfies(saved -> {
                    assertThat(saved.getFestivalId()).isEqualTo(3L);
                    assertThat(saved.getAuthor()).isEqualTo("Dries");
                    assertThat(saved.getRating()).isEqualTo(4);
                });
    }

    @Test
    void createReturns400WhenRatingIsOutOfRange() throws Exception {
        String body = """
                {"festivalId":1,"author":"Dries","rating":6,"comment":"Too high."}
                """;

        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.rating").value("must be less than or equal to 5"));

        assertThat(repository.count()).isZero();
    }

    @Test
    void createReturns400WhenAuthorIsBlank() throws Exception {
        String body = """
                {"festivalId":1,"author":"","rating":3,"comment":"No author."}
                """;

        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.author").value("must not be blank"));

        assertThat(repository.count()).isZero();
    }

    private Review review(Long festivalId, String author, int rating, String comment) {
        return Review.builder()
                .festivalId(festivalId)
                .author(author)
                .rating(rating)
                .comment(comment)
                .build();
    }
}
