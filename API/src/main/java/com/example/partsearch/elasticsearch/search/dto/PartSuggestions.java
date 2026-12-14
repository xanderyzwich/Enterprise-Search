package com.example.partsearch.elasticsearch.search.dto;

import java.util.List;

/**
 * What the index offers for the start of a search text. Parts are in rank order. {@code texts} are
 * the typed text and the other names it may mean (see {@code SynonymRules}), so a caller can check
 * a category or brand against all of them.
 */
public record PartSuggestions(List<Part> parts, List<String> categories, List<String> brands, List<String> texts) {

	public record Part(String name, String skuCode) {
	}

}
