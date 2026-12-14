package com.example.partsearch.elasticsearch.search.dto;

import com.example.partsearch.elasticsearch.search.PartSearcher;

import java.math.BigDecimal;
import java.util.List;

/**
 * A search as the index understands it: text, a vehicle, filters, a sort and a page. The
 * service builds it from the business criteria; {@link PartSearcher} turns it into
 * Elasticsearch JSON.
 *
 * <p>The vehicle is a strict filter: a part must fit it or be universal. The category, brand,
 * brand type and price filters are applied as a post filter, so each facet still counts the
 * values that its own filter would hide.
 */
public record PartSearchQuery(
		String text,
		Vehicle vehicle,
		List<String> categories,
		List<String> brands,
		List<String> brandTypes,
		BigDecimal minPrice,
		BigDecimal maxPrice,
		Sort sort,
		int from,
		int size) {

	/** Any field may be null: only the given fields must match. */
	public record Vehicle(String make, String model, Integer year, String engine) {

		public boolean isEmpty() {
			return make == null && model == null && year == null && engine == null;
		}

	}

	public enum Sort {
		RELEVANCE, PRICE_ASC, PRICE_DESC
	}

}
