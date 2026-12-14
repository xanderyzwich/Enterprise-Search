package com.example.partsearch.service.dto;

import java.math.BigDecimal;
import java.util.List;

/** One page of search results, with the live price and stock of each part. */
public record SearchPage(
		long total,
		int page,
		int pageSize,
		List<Item> items,
		List<Facet> facets,
		Debug debug,
		Relaxation relaxation) {

	/** The search found nothing as typed, so a looser one ran. */
	public record Relaxation(Kind kind, String searchedText) {

		public enum Kind {
			ONE_WORD_MAY_MISS,
			PRODUCT_WORD_ONLY
		}
	}

	/**
	 * @param universal the part fits any vehicle
	 * @param highlightedName the name with matches in {@code <mark>} tags, or the name, escaped the same way
	 * @param snippet part of the description with matches in {@code <mark>} tags, or null
	 */
	public record Item(
			long id,
			String skuCode,
			String name,
			String highlightedName,
			String snippet,
			String brand,
			boolean brandIsOem,
			String category,
			BigDecimal price,
			int onHand,
			long interchangeGroupId,
			boolean universal) {
	}

	public record Facet(String name, List<FacetValue> values) {
	}

	public record FacetValue(String value, long count) {
	}

	/** Present only when the caller asks for it. */
	public record Debug(String elasticsearchRequest, long elasticsearchMillis) {
	}

}
