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
		int size,
		List<CategoryBoost> categoryBoosts) {

	/** A search without category boosts. */
	public PartSearchQuery(String text, Vehicle vehicle, List<String> categories, List<String> brands,
			List<String> brandTypes, BigDecimal minPrice, BigDecimal maxPrice, Sort sort, int from, int size) {

		this(text, vehicle, categories, brands, brandTypes, minPrice, maxPrice, sort, from, size, List.of());
	}

	/** The same search with other text. The category boosts are for the old text, so they are dropped. */
	public PartSearchQuery withText(String other) {
		return new PartSearchQuery(other, vehicle, categories, brands, brandTypes, minPrice, maxPrice, sort, from, size,
				List.of());
	}

	/** A category that the text names. It only raises the score of its parts; it is not a filter. */
	public record CategoryBoost(String category, float weight) {
	}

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
