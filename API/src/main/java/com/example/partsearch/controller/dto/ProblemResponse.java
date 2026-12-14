package com.example.partsearch.controller.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The JSON of an error response (RFC 9457 problem details). This record only describes the
 * body in the OpenAPI file. The real body is a Spring {@code ProblemDetail}, built in
 * {@code ApiExceptionHandler}. The tests there check the same fields.
 */
@Schema(description = "An error. A 503 also has code and retryable.")
public record ProblemResponse(
		String type,
		String title,
		Integer status,
		String detail,
		@Schema(allowableValues = { "search-unavailable", "catalog-unavailable" }) String code,
		@Schema(description = "True when the same request may work a few seconds later.") Boolean retryable) {
}
