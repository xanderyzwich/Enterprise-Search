package com.example.partsearch.controller.dto;

import com.example.partsearch.service.dto.Suggestion;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

/** The JSON of {@code GET /search/suggestions}. */
public record SuggestionsResponse(List<Suggestion> suggestions) {

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Suggestion(
			@Schema(allowableValues = { "CATEGORY", "BRAND", "PART" }) String type,
			@Schema(description = "The text to put in the search box.") String text,
			@Schema(description = "The part number. Only for a PART.") String skuCode) {
	}

}
