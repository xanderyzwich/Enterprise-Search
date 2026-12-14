package com.example.partsearch.service.dto;

import java.math.BigDecimal;
import java.util.List;

import com.example.partsearch.elasticsearch.search.PartSearcher;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Rules for a search request. No containers needed. */
class SearchCriteriaTests {

	private static SearchCriteria criteria(String sort, int page, int pageSize) {
		return new SearchCriteria("pads", null, null, null, null, null, null, sort, page, pageSize);
	}

	@Test
	void usesRelevanceWhenNoSortIsGiven() {
		assertThat(criteria(null, 1, 24).sort()).isEqualTo("relevance");
		assertThat(criteria(" ", 1, 24).sort()).isEqualTo("relevance");
	}

	@Test
	void acceptsTheKnownSorts() {
		assertThat(criteria("price-asc", 1, 24).sort()).isEqualTo("price-asc");
		assertThat(criteria("price-desc", 1, 24).sort()).isEqualTo("price-desc");
	}

	@Test
	void rejectsAnUnknownSort() {
		assertThatThrownBy(() -> criteria("name", 1, 24)).isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("sort must be one of");
	}

	@Test
	void rejectsABadPageOrPageSize() {
		assertThatThrownBy(() -> criteria("relevance", 0, 24)).hasMessageContaining("page must be 1 or more");
		assertThatThrownBy(() -> criteria("relevance", 1, 0)).hasMessageContaining("pageSize");
		assertThatThrownBy(() -> criteria("relevance", 1, 101)).hasMessageContaining("pageSize");
		assertThat(criteria("relevance", 1, 100).pageSize()).isEqualTo(100);
	}

	@Test
	void rejectsPagingPastTheWindowOfTenThousandResults() {
		assertThat(criteria("relevance", 100, 100)).isNotNull();
		assertThatThrownBy(() -> criteria("relevance", 101, 100)).hasMessageContaining("cannot be paged");
	}

	@Test
	void rejectsBadPrices() {
		assertThatThrownBy(() -> new SearchCriteria(null, null, null, null, null, new BigDecimal("50"),
				new BigDecimal("10"), null, 1, 24)).hasMessageContaining("minPrice cannot be more than maxPrice");
		assertThatThrownBy(() -> new SearchCriteria(null, null, null, null, null, new BigDecimal("-1"), null, null, 1,
				24)).hasMessageContaining("negative");
	}

	@Test
	void brandTypesAreCaseInsensitiveAndChecked() {
		SearchCriteria ok = new SearchCriteria(null, null, null, null, List.of("oem", "Aftermarket"), null, null, null,
				1, 24);
		assertThat(ok.brandTypes()).containsExactly("OEM", "AFTERMARKET");
		assertThatThrownBy(() -> new SearchCriteria(null, null, null, null, List.of("used"), null, null, null, 1, 24))
				.hasMessageContaining("brandType");
	}

	@Test
	void limitsTheLengthOfTheTextAndTheSizeOfAFilter() {
		String longest = "x".repeat(SearchCriteria.MAX_TEXT_LENGTH);
		assertThat(new SearchCriteria(longest, null, null, null, null, null, null, null, 1, 24)).isNotNull();
		assertThatThrownBy(() -> new SearchCriteria(longest + "x", null, null, null, null, null, null, null, 1, 24))
				.hasMessageContaining("q must have at most 200");

		List<String> many = java.util.stream.IntStream.rangeClosed(1, SearchCriteria.MAX_FILTER_VALUES + 1)
				.mapToObj(i -> "brand " + i).toList();
		assertThatThrownBy(() -> new SearchCriteria(null, null, null, many, null, null, null, null, 1, 24))
				.hasMessageContaining("at most " + SearchCriteria.MAX_FILTER_VALUES + " values");
	}

	@Test
	void aFilterAcceptsEveryValueThatAFacetCanOffer() {
		// The page offers at most FACET_SIZE checkboxes in one list. If the cap were lower, ticking them
		// all would give a 400 error.
		assertThat(SearchCriteria.MAX_FILTER_VALUES).isGreaterThanOrEqualTo(PartSearcher.FACET_SIZE);
		List<String> all = java.util.stream.IntStream.rangeClosed(1, PartSearcher.FACET_SIZE)
				.mapToObj(i -> "brand " + i).toList();
		assertThat(new SearchCriteria(null, null, null, all, null, null, null, null, 1, 24)).isNotNull();
	}

	@Test
	void rejectsAVehicleYearOutsideTheCatalog() {
		assertThatThrownBy(() -> new SearchCriteria.Vehicle("Honda", "Civic", 1850, null))
				.hasMessageContaining("year");
	}

}
