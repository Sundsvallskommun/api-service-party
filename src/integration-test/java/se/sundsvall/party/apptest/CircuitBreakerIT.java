package se.sundsvall.party.apptest;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import se.sundsvall.dept44.test.AbstractAppTest;
import se.sundsvall.dept44.test.annotation.wiremock.WireMockAppTestSuite;
import se.sundsvall.party.Application;
import se.sundsvall.party.apptest.configuration.NoRetryHttpClientConfiguration;

import static io.github.resilience4j.circuitbreaker.CircuitBreaker.State.CLOSED;
import static io.github.resilience4j.circuitbreaker.CircuitBreaker.State.OPEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpStatus.BAD_GATEWAY;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;
import static se.sundsvall.party.integration.citizen.configuration.CitizenConfiguration.CLIENT_ID;

/**
 * Verifies how the citizen circuit breaker reacts to error responses from the citizen integration.
 */
@Import(NoRetryHttpClientConfiguration.class)
@WireMockAppTestSuite(files = "classpath:/CircuitBreakerIT/", classes = Application.class)
class CircuitBreakerIT extends AbstractAppTest {

	private static final String SERVICE_PATH = "/2281/PRIVATE/197806010123/partyId";

	// Matches dept44 defaults: minimumNumberOfCalls=5, failureRateThreshold=50, slidingWindowSize=10
	private static final int MINIMUM_NUMBER_OF_CALLS = 5;

	@Autowired
	private CircuitBreakerRegistry circuitBreakerRegistry;

	private CircuitBreaker circuitBreaker;

	@BeforeEach
	void setUp() {
		circuitBreaker = circuitBreakerRegistry.circuitBreaker(CLIENT_ID);
		circuitBreaker.reset();
	}

	@AfterEach
	void tearDown() {
		// Spring context may be shared with other IT classes, never leave the breaker open
		circuitBreaker.reset();
	}

	@Test
	void test01_serverErrorOpensCircuitBreaker() {
		for (var i = 0; i < MINIMUM_NUMBER_OF_CALLS; i++) {
			assertThat(circuitBreaker.getState()).isEqualTo(CLOSED);
			callAndExpect(BAD_GATEWAY);
		}

		assertThat(circuitBreaker.getState()).isEqualTo(OPEN);
		assertThat(circuitBreaker.getMetrics().getNumberOfFailedCalls()).isEqualTo(MINIMUM_NUMBER_OF_CALLS);

		// Next call is short-circuited and never reaches citizen
		final var response = restTemplate.getForEntity(SERVICE_PATH, String.class);
		assertThat(response.getStatusCode()).isEqualTo(SERVICE_UNAVAILABLE);
		assertThat(circuitBreaker.getMetrics().getNumberOfNotPermittedCalls()).isOne();
		assertThat(circuitBreaker.getMetrics().getNumberOfFailedCalls()).isEqualTo(MINIMUM_NUMBER_OF_CALLS);
	}

	@Test
	void test02_notFoundDoesNotOpenCircuitBreaker() {
		for (var i = 0; i < MINIMUM_NUMBER_OF_CALLS * 2; i++) {
			callAndExpect(NOT_FOUND);
		}

		assertThat(circuitBreaker.getState()).isEqualTo(CLOSED);
		assertThat(circuitBreaker.getMetrics().getNumberOfFailedCalls()).isZero();
	}

	private void callAndExpect(final HttpStatus status) {
		setupCall()
			.withServicePath(SERVICE_PATH)
			.withHttpMethod(GET)
			.withExpectedResponseStatus(status)
			.sendRequestAndVerifyResponse();
	}
}
