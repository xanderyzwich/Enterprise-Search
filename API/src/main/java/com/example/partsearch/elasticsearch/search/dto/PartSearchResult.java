package com.example.partsearch.elasticsearch.search.dto;

import java.util.List;
import java.util.Map;

/** What the index returns for a search: ranked ids, facet counts and the query that ran. */
public record PartSearchResult(
		long total,
		List<Hit> hits,
		Map<String, List<Bucket>> facets,
		long tookMillis,
		String requestJson) {

	/** A hit holds no part data: the service reads the live record from Postgres. */
	public record Hit(long id, double score, String nameHighlight, String descriptionHighlight) {
	}

	public record Bucket(String value, long count) {
	}

}
