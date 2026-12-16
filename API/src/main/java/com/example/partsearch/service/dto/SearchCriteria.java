package com.example.partsearch.service.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

/**
 * What a shopper asks for. The constructor rejects values that make no sense, so the
 * controller and the tests get the same rules.
 *
 * @param text free text or a part number (may be empty when only filtering)
 * @param vehicle the vehicle the part must fit; universal parts always match
 * @param page first page is 1
 * @param sort {@code relevance}, {@code price-asc} or {@code price-desc}
 */
public record SearchCriteria(
		String text,
		Vehicle vehicle,
		List<String> categories,
		List<String> brands,
		List<String> brandTypes,
		BigDecimal minPrice,
		BigDecimal maxPrice,
		String sort,
		int page,
		int pageSize) {

	public static final int MAX_PAGE_SIZE = 100;

	/** Longest search text. Real queries are far below it. */
	public static final int MAX_TEXT_LENGTH = 200;

	/**
	 * Most values for one filter. It equals the number of values a facet can list ({@code PartSearcher.FACET_SIZE}),
	 * so a shopper can never tick more boxes than the API accepts. A test checks the two numbers together.
	 */
	public static final int MAX_FILTER_VALUES = 50;

	/** Elasticsearch does not page past this many results by default. */
	static final int MAX_WINDOW = 10_000;

	private static final Set<String> SORTS = Set.of("relevance", "price-asc", "price-desc");

	private static final Set<String> BRAND_TYPES = Set.of("OEM", "AFTERMARKET");

	public record Vehicle(String make, String model, Integer year, String engine) {

		public Vehicle {
			boolean yearOutOfRange = year != null && (year < 1980 || year > 2100);
			if (yearOutOfRange) {
				throw new IllegalArgumentException("year must be between 1980 and 2100");
			}
		}

	}

	public SearchCriteria {
		categories = categories == null ? List.of() : List.copyOf(categories);
		brands = brands == null ? List.of() : List.copyOf(brands);
		brandTypes = brandTypes == null ? List.of() : brandTypes.stream()
				.map(String::toUpperCase)
				.toList();

		if (text != null && text.length() > MAX_TEXT_LENGTH) {
			throw new IllegalArgumentException("q must have at most " + MAX_TEXT_LENGTH + " characters");
		}

		boolean tooManyFilterValues = categories.size() > MAX_FILTER_VALUES || brands.size() > MAX_FILTER_VALUES
				|| brandTypes.size() > MAX_FILTER_VALUES;
		if (tooManyFilterValues) {
			throw new IllegalArgumentException("a filter can have at most " + MAX_FILTER_VALUES + " values");
		}

		boolean noSortGiven = sort == null || sort.isBlank();
		sort = noSortGiven ? "relevance" : sort;
		if (!SORTS.contains(sort)) {
			List<String> allowedSorts = SORTS.stream()
					.sorted()
					.toList();
			throw new IllegalArgumentException("sort must be one of " + allowedSorts);
		}
		if (!BRAND_TYPES.containsAll(brandTypes)) {
			throw new IllegalArgumentException("brandType must be OEM or AFTERMARKET");
		}

		if (page < 1) {
			throw new IllegalArgumentException("page must be 1 or more");
		}
		if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
			throw new IllegalArgumentException("pageSize must be between 1 and " + MAX_PAGE_SIZE);
		}
		if ((long) page * pageSize > MAX_WINDOW) {
			throw new IllegalArgumentException("results after position " + MAX_WINDOW + " cannot be paged; narrow the search");
		}

		boolean minPriceIsNegative = minPrice != null && minPrice.signum() < 0;
		boolean maxPriceIsNegative = maxPrice != null && maxPrice.signum() < 0;
		if (minPriceIsNegative || maxPriceIsNegative) {
			throw new IllegalArgumentException("prices cannot be negative");
		}

		boolean bothPricesGiven = minPrice != null && maxPrice != null;
		if (bothPricesGiven && minPrice.compareTo(maxPrice) > 0) {
			throw new IllegalArgumentException("minPrice cannot be more than maxPrice");
		}
	}

}
