package com.example.partsearch.controller;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/** The JSON of {@code GET /search}. This is the contract with the frontend. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SearchResponse(
		long total,
		int page,
		int pageSize,
		List<Item> items,
		List<Facet> facets,
		Debug debug) {

	public record Item(
			String skuCode,
			String name,
			String highlightedName,
			String snippet,
			String brand,
			String brandType,
			String category,
			BigDecimal price,
			int onHand,
			boolean inStock,
			long interchangeGroupId,
			boolean universal) {
	}

	public record Facet(String name, List<FacetValue> values) {
	}

	public record FacetValue(String value, long count) {
	}

	public record Debug(String elasticsearchRequest, long elasticsearchMillis) {
	}

}
