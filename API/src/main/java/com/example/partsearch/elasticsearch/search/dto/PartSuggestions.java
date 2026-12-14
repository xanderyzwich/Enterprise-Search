package com.example.partsearch.elasticsearch.search.dto;

import java.util.List;

import com.example.partsearch.service.dto.Part;

/** What the index offers for the start of a search text. Parts are in rank order. */
public record PartSuggestions(List<Part> parts, List<String> categories, List<String> brands) {

	public record Part(String name, String skuCode) {
	}

}
