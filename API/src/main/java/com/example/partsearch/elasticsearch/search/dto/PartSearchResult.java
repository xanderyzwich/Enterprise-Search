package com.example.partsearch.elasticsearch.search.dto;

import java.util.List;
import java.util.Map;

/** What the index returns for a search: ranked ids, facet counts and the query that ran. */
public record PartSearchResult(
		long total,
		List<Hit> hits,
		Map<String, List<Bucket>> facets,
		long tookMillis,
		String requestJson,
		Relaxation relaxation) {

	/** The search found nothing as typed, so a looser search ran. See {@code PartSearcher.search}. */
	public record Relaxation(Kind kind, String searchedText) {

		public enum Kind {
			/** One word of the text could be missing from a part. */
			ONE_WORD_MAY_MISS,
			/** Only the last word, the product, was searched. */
			PRODUCT_WORD_ONLY
		}
	}

	/** A hit holds no part data: the service reads the live record from Postgres. */
	public record Hit(long id, double score, String nameHighlight, String descriptionHighlight) {
	}

	public record Bucket(String value, long count) {
	}

}
