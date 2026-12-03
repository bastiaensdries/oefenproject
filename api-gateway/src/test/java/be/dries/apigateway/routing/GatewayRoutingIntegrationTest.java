package be.dries.apigateway.routing;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

/**
 * Proves that the routing table in {@code application.properties} sends each path prefix to the
 * right service, keeps the path and the body intact, and does not forward unknown paths.
 *
 * <p>The services are replaced by WireMock stubs, so this test needs no database, no Docker and no
 * running festival- or review-service. A real embedded Tomcat is used ({@code RANDOM_PORT}) because
 * the gateway forwards over real HTTP: a mocked web environment would never reach the stub.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayRoutingIntegrationTest {

	private static final String FESTIVAL_JSON = """
			{"id":1,"name":"Tomorrowland","location":"Boom","startDate":"2026-07-17"}
			""";

	private static final String NEW_REVIEW_JSON = """
			{"festivalId":1,"author":"Dries","rating":5,"comment":"Great"}
			""";

	private static final String REVIEW_JSON = """
			{"id":"1","festivalId":1,"author":"Dries","rating":5,"comment":"Great"}
			""";

	// Started in a static initializer, not in @BeforeAll: @DynamicPropertySource is evaluated
	// while the Spring context is created, so the stub ports must already be known at that point.
	private static final WireMockServer FESTIVAL_STUB = new WireMockServer(
			WireMockConfiguration.options().dynamicPort());
	private static final WireMockServer REVIEW_STUB = new WireMockServer(
			WireMockConfiguration.options().dynamicPort());

	static {
		FESTIVAL_STUB.start();
		REVIEW_STUB.start();
	}

	@LocalServerPort
	private int gatewayPort;

	private RestClient gateway;

	@DynamicPropertySource
	static void serviceUrls(DynamicPropertyRegistry registry) {
		// The route URIs are ${FESTIVAL_SERVICE_URL:...} / ${REVIEW_SERVICE_URL:...} placeholders,
		// so overriding the variables points the real routes at the stubs.
		registry.add("FESTIVAL_SERVICE_URL", FESTIVAL_STUB::baseUrl);
		registry.add("REVIEW_SERVICE_URL", REVIEW_STUB::baseUrl);
	}

	@BeforeEach
	void setUp() {
		FESTIVAL_STUB.resetAll();
		REVIEW_STUB.resetAll();
		gateway = RestClient.create("http://localhost:" + gatewayPort);
	}

	@AfterAll
	static void stopStubs() {
		FESTIVAL_STUB.stop();
		REVIEW_STUB.stop();
	}

	@Test
	void getFestivalsIsForwardedToTheFestivalServiceOnly() {
		FESTIVAL_STUB.stubFor(get(urlEqualTo("/festivals")).willReturn(okJson("[]")));

		var response = gateway.get().uri("/festivals").retrieve().toEntity(String.class);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).isEqualTo("[]");
		FESTIVAL_STUB.verify(getRequestedFor(urlEqualTo("/festivals")));
		REVIEW_STUB.verify(0, anyRequestedFor(anyUrl()));
	}

	@Test
	void getFestivalByIdKeepsThePathWhenForwarding() {
		FESTIVAL_STUB.stubFor(get(urlEqualTo("/festivals/1")).willReturn(okJson(FESTIVAL_JSON)));

		var response = gateway.get().uri("/festivals/1").retrieve().toEntity(String.class);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).isEqualTo(FESTIVAL_JSON);
		FESTIVAL_STUB.verify(getRequestedFor(urlEqualTo("/festivals/1")));
	}

	@Test
	void postFestivalIsForwardedWithItsBodyAndStatusCode() {
		FESTIVAL_STUB.stubFor(post(urlEqualTo("/festivals")).willReturn(
				aResponse().withStatus(201)
						.withHeader("Content-Type", "application/json")
						.withBody(FESTIVAL_JSON)));

		var response = gateway.post()
				.uri("/festivals")
				.contentType(MediaType.APPLICATION_JSON)
				.body(FESTIVAL_JSON)
				.retrieve()
				.toEntity(String.class);

		assertThat(response.getStatusCode().value()).isEqualTo(201);
		assertThat(response.getBody()).isEqualTo(FESTIVAL_JSON);
		FESTIVAL_STUB.verify(postRequestedFor(urlEqualTo("/festivals"))
				.withRequestBody(equalToJson(FESTIVAL_JSON)));
	}

	@Test
	void reviewsAreForwardedToTheReviewServiceOnly() {
		REVIEW_STUB.stubFor(get(urlEqualTo("/reviews/festival/1")).willReturn(okJson("[]")));

		var response = gateway.get().uri("/reviews/festival/1").retrieve().toEntity(String.class);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).isEqualTo("[]");
		REVIEW_STUB.verify(getRequestedFor(urlEqualTo("/reviews/festival/1")));
		FESTIVAL_STUB.verify(0, anyRequestedFor(anyUrl()));
	}

	@Test
	void postReviewIsForwardedToTheReviewService() {
		REVIEW_STUB.stubFor(post(urlEqualTo("/reviews")).willReturn(
				aResponse().withStatus(201)
						.withHeader("Content-Type", "application/json")
						.withBody(REVIEW_JSON)));

		var response = gateway.post()
				.uri("/reviews")
				.contentType(MediaType.APPLICATION_JSON)
				.body(NEW_REVIEW_JSON)
				.retrieve()
				.toEntity(String.class);

		assertThat(response.getStatusCode().value()).isEqualTo(201);
		assertThat(response.getBody()).isEqualTo(REVIEW_JSON);
		REVIEW_STUB.verify(postRequestedFor(urlEqualTo("/reviews"))
				.withRequestBody(equalToJson(NEW_REVIEW_JSON)));
		FESTIVAL_STUB.verify(0, anyRequestedFor(anyUrl()));
	}

	@Test
	void unknownPathReturnsNotFoundAndIsNotForwarded() {
		HttpStatusCode status = gateway.get()
				.uri("/unknown")
				.exchange((request, response) -> response.getStatusCode());

		assertThat(status).isEqualTo(HttpStatus.NOT_FOUND);
		FESTIVAL_STUB.verify(0, anyRequestedFor(anyUrl()));
		REVIEW_STUB.verify(0, anyRequestedFor(anyUrl()));
	}

}
