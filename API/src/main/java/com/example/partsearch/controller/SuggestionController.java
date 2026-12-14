package com.example.partsearch.controller;

import com.example.partsearch.controller.dto.ProblemResponse;
import com.example.partsearch.controller.dto.SuggestionsResponse;
import com.example.partsearch.service.SuggestionService;
import com.example.partsearch.service.dto.Suggestion;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Type-ahead for the search box. The browser sees the path under {@code /api}. */
@RestController
@RequiredArgsConstructor
class SuggestionController {

	private final SuggestionService service;

	@Operation(operationId = "suggest", summary = "Suggest searches for the text typed so far",
			description = "Categories first, then brands, then parts. Fewer than two characters give an empty list.")
	@ApiResponse(responseCode = "200", description = "The suggestions, possibly none.",
			content = @Content(mediaType = "application/json", schema = @Schema(implementation = SuggestionsResponse.class)))
	@ApiResponse(responseCode = "503", description = "Elasticsearch is down. Retry later.",
			content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemResponse.class)))
	@GetMapping("/search/suggestions")
	SuggestionsResponse suggest(@RequestParam(required = false) String q) {
		return new SuggestionsResponse(service.suggest(q).stream()
				.map(s -> new SuggestionsResponse.Suggestion(s.type().name(), s.text(), s.skuCode())).toList());
	}

}
