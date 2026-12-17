package com.example.partsearch.controller.advice;

import com.example.partsearch.service.exception.SearchUnavailableException;
import com.example.partsearch.service.exception.SkuNotFoundException;

import java.net.URI;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * One error shape for the API: RFC 9457 problem details.
 *
 * <p>A 503 means a data store cannot answer now and a retry can work. It carries a
 * {@code Retry-After} header and two extra fields for the frontend: {@code code}
 * ({@code search-unavailable} or {@code catalog-unavailable}) and {@code retryable}. The
 * detail never names hosts or internal errors; those go to the log.
 */
@RestControllerAdvice
@Slf4j
@RequiredArgsConstructor
public class ApiExceptionHandler {

	static final String RETRY_AFTER_SECONDS = "5";

	private final MeterRegistry meters;

	@ExceptionHandler(IllegalArgumentException.class)
	ProblemDetail badRequest(IllegalArgumentException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
	}

	@ExceptionHandler(SkuNotFoundException.class)
	ProblemDetail notFound(SkuNotFoundException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
	}

	/** Elasticsearch cannot answer, or the index does not exist yet. */
	@ExceptionHandler(SearchUnavailableException.class)
	ResponseEntity<ProblemDetail> searchUnavailable(SearchUnavailableException e, HttpServletRequest request) {
		return unavailable("search-unavailable", "Search is unavailable",
				"Search is temporarily unavailable. Try again in a few seconds.", e, request);
	}

	/** Postgres cannot be reached (prices, stock, part lookups). */
	@ExceptionHandler({ DataAccessResourceFailureException.class, CannotCreateTransactionException.class })
	ResponseEntity<ProblemDetail> catalogUnavailable(RuntimeException e, HttpServletRequest request) {
		return unavailable("catalog-unavailable", "Catalog is unavailable",
				"The part catalog is temporarily unavailable. Try again in a few seconds.", e, request);
	}

	private ResponseEntity<ProblemDetail> unavailable(String code, String title, String detail, Exception cause,
			HttpServletRequest request) {

		String query = request.getQueryString();
		log.error("{} for {} {}{}: {}", code, request.getMethod(), request.getRequestURI(),
				query == null ? "" : "?" + query, rootMessage(cause));
		log.debug("Stack trace of the {} failure", code, cause);
		meters.counter("api.unavailable", "code", code).increment();

		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, detail);
		problem.setTitle(title);
		problem.setType(URI.create("urn:partsearch:problem:" + code));
		problem.setProperty("code", code);
		problem.setProperty("retryable", true);
		return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).header(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS)
				.body(problem);
	}

	private static String rootMessage(Throwable e) {
		Throwable root = e;
		while (root.getCause() != null && root.getCause() != root) {
			root = root.getCause();
		}
		return root.getClass().getSimpleName() + ": " + root.getMessage();
	}

}
