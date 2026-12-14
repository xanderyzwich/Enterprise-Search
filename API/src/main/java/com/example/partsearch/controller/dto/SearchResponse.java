package com.example.partsearch.controller.dto;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The JSON of {@code GET /search}. This is the contract with the frontend.
 *
 * <p>The {@code @Schema} annotations shape the OpenAPI description, and so the TypeScript
 * types of the frontend. Every field is required except the ones listed in
 * {@code OpenApiConfig.OPTIONAL_FIELDS}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SearchResponse(
		long total,
		int page,
		int pageSize,
		List<Item> items,
		List<Facet> facets,
		@Schema(description = "Only when the request has debug=true.") Debug debug,
		@Schema(description = "Only when no part matched the text as typed and a looser search ran. "
				+ "Absent when the search ran as typed, and when nothing was found.") Relaxation relaxation) {

	public record Relaxation(
			@Schema(description = "ONE_WORD_MAY_MISS: a part may lack one of the words. "
					+ "PRODUCT_WORD_ONLY: only the last word was searched.",
					allowableValues = { "ONE_WORD_MAY_MISS", "PRODUCT_WORD_ONLY" }) String kind,
			@Schema(description = "The text that was searched. For PRODUCT_WORD_ONLY it is the last word.") String searchedText) {
	}

	public record Item(
			String skuCode,
			String name,
			@Schema(description = "The name with matches in <mark> tags. The API escapes all the text, also when there are no matches.") String highlightedName,
			@Schema(description = "A text fragment with matches in <mark> tags. Absent when there is none.") String snippet,
			String brand,
			@Schema(allowableValues = { "OEM", "AFTERMARKET" }) String brandType,
			String category,
			BigDecimal price,
			@Schema(description = "Units in stock at this store.") int onHand,
			boolean inStock,
			long interchangeGroupId,
			@Schema(description = "The part fits any vehicle.") boolean universal) {
	}

	public record Facet(
			@Schema(allowableValues = { "category", "brand", "brand_type", "price" }) String name,
			List<FacetValue> values) {
	}

	public record FacetValue(String value, long count) {
	}

	public record Debug(String elasticsearchRequest, long elasticsearchMillis) {
	}

}
