package com.example.partsearch.service.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * A part as the business sees it: a SKU with its brand, category and the vehicles it fits.
 * This is not a table row and not a search document; the service maps between those.
 */
public record Part(
		long id,
		String skuCode,
		String name,
		String description,
		String brand,
		boolean brandIsOem,
		String category,
		String categoryGroup,
		String categoryPath,
		BigDecimal price,
		boolean active,
		boolean universal,
		Map<String, String> attributes,
		long interchangeGroupId,
		List<Fit> fits) {

	/** One vehicle a part fits. */
	public record Fit(String make, String model, String generation, int year, String engine) {
	}

}
