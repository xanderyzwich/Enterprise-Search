package com.example.partsearch.elasticsearch.index.entity;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * One document of the parts index, in the shape the mapping in {@code search/parts-index.json}
 * expects. It holds no live data: price and stock are read from Postgres when results are shown.
 * The client writes it as JSON. {@code @JsonProperty} gives the names that are not the same as the
 * Java names. A test checks that every name is one of {@code IndexFields}.
 */
public record PartDocument(
		long id,
		@JsonProperty("sku_code") String skuCode,
		String name,
		String description,
		String brand,
		@JsonProperty("brand_type") String brandType,
		String category,
		@JsonProperty("category_group") String categoryGroup,
		@JsonProperty("category_path") String categoryPath,
		Map<String, String> attributes,
		@JsonProperty("attributes_text") String attributesText,
		BigDecimal price,
		String status,
		boolean universal,
		@JsonProperty("interchange_group_id") long interchangeGroupId,
		List<Fitment> fitment) {

	public record Fitment(String make, String model, String generation, int year, String engine) {
	}

}
