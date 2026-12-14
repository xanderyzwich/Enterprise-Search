package com.example.partsearch.controller.advice;

import com.example.partsearch.service.exception.SearchUnavailableException;
import com.example.partsearch.service.exception.SkuNotFoundException;

import static org.assertj.core.api.Assertions.assertThat;


import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.CannotCreateTransactionException;

/** What each failure turns into. No containers needed. */
@ExtendWith(OutputCaptureExtension.class)
class ApiExceptionHandlerTests {

	private final SimpleMeterRegistry meters = new SimpleMeterRegistry();

	private final ApiExceptionHandler handler = new ApiExceptionHandler(meters);

	private static MockHttpServletRequest request(String uri, String query) {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
		request.setQueryString(query);
		return request;
	}

	@Test
	void aPostgresOutageIs503WithTheCatalogCode(CapturedOutput output) {
		ResponseEntity<ProblemDetail> response = handler.catalogUnavailable(
				new DataAccessResourceFailureException("Connection to db:5432 refused"),
				request("/sku/warehouse-check/X-1", null));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(response.getHeaders().getFirst("Retry-After")).isEqualTo("5");
		ProblemDetail body = response.getBody();
		assertThat(body.getProperties()).containsEntry("code", "catalog-unavailable").containsEntry("retryable",
				true);
		// The caller learns nothing about hosts or ports.
		assertThat(body.getDetail()).doesNotContain("db:5432");
		assertThat(output.getOut()).contains("catalog-unavailable for GET /sku/warehouse-check/X-1")
				.contains("db:5432");
		assertThat(meters.counter("api.unavailable", "code", "catalog-unavailable").count()).isEqualTo(1);
	}

	@Test
	void aTransactionThatCannotStartIsTheSameOutage() {
		ResponseEntity<ProblemDetail> response = handler.catalogUnavailable(
				new CannotCreateTransactionException("Could not open JPA EntityManager"), request("/search", "q=a"));
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(response.getBody().getProperties()).containsEntry("code", "catalog-unavailable");
	}

	@Test
	void anIndexOutageIs503WithTheSearchCodeAndTheQueryInTheLog(CapturedOutput output) {
		ResponseEntity<ProblemDetail> response = handler.searchUnavailable(
				new SearchUnavailableException("Elasticsearch cannot be reached", new java.io.IOException("refused")),
				request("/search", "q=pads&make=Honda"));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(response.getBody().getProperties()).containsEntry("code", "search-unavailable");
		assertThat(response.getBody().getType().toString()).isEqualTo("urn:partsearch:problem:search-unavailable");
		assertThat(output.getOut()).contains("search-unavailable for GET /search?q=pads&make=Honda")
				.contains("IOException: refused");
		assertThat(meters.counter("api.unavailable", "code", "search-unavailable").count()).isEqualTo(1);
	}

	@Test
	void badInputAndUnknownPartsKeepTheirStatuses() {
		assertThat(handler.badRequest(new IllegalArgumentException("page must be 1 or more")).getStatus())
				.isEqualTo(400);
		assertThat(handler.notFound(new SkuNotFoundException("NOPE-1")).getStatus()).isEqualTo(404);
		assertThat(meters.getMeters()).isEmpty();
	}

}
