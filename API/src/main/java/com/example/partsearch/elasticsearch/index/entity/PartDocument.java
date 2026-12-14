package com.example.partsearch.elasticsearch.index.entity;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One document of the parts index, in the shape the mapping in {@code search/parts-index.json}
 * expects. It holds no live data: price and stock are read from Postgres when results are shown.
 */
public record PartDocument(
		long id,
		String skuCode,
		String name,
		String description,
		String brand,
		String brandType,
		String category,
		String categoryGroup,
		String categoryPath,
		Map<String, String> attributes,
		String attributesText,
		BigDecimal price,
		String status,
		boolean universal,
		long interchangeGroupId,
		List<Fitment> fitment) {

	public record Fitment(String make, String model, String generation, int year, String engine) {
	}

	/** The JSON body of the document, with the field names of the mapping. */
	public Map<String, Object> source() {
		Map<String, Object> doc = new LinkedHashMap<>();
		doc.put("id", id);
		doc.put("sku_code", skuCode);
		doc.put("name", name);
		doc.put("description", description);
		doc.put("brand", brand);
		doc.put("brand_type", brandType);
		doc.put("category", category);
		doc.put("category_group", categoryGroup);
		doc.put("category_path", categoryPath);
		doc.put("attributes", attributes);
		doc.put("attributes_text", attributesText);
		doc.put("price", price);
		doc.put("status", status);
		doc.put("universal", universal);
		doc.put("interchange_group_id", interchangeGroupId);
		doc.put("fitment", fitment.stream().map(f -> {
			Map<String, Object> v = new LinkedHashMap<>();
			v.put("make", f.make());
			v.put("model", f.model());
			v.put("generation", f.generation());
			v.put("year", f.year());
			v.put("engine", f.engine());
			return v;
		}).toList());
		return doc;
	}

}
