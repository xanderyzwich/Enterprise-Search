package com.example.partsearch.controller;

import java.math.BigDecimal;
import java.util.List;

import com.example.partsearch.service.SearchCriteria;
import com.example.partsearch.service.SearchPage;
import com.example.partsearch.service.SearchService;

import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Search endpoint. The browser calls {@code /api/search}; the frontend proxy removes
 * {@code /api}, so this controller maps {@code /search}.
 */
@RestController
@Validated
@RequiredArgsConstructor
class SearchController {

	private final SearchService service;

	@GetMapping("/search")
	SearchResponse search(
			@RequestParam(required = false) String q,
			@RequestParam(required = false) String make,
			@RequestParam(required = false) String model,
			@RequestParam(required = false) Integer year,
			@RequestParam(required = false) String engine,
			@RequestParam(required = false) List<String> category,
			@RequestParam(required = false) List<String> brand,
			@RequestParam(required = false) List<String> brandType,
			@RequestParam(required = false) BigDecimal minPrice,
			@RequestParam(required = false) BigDecimal maxPrice,
			@RequestParam(defaultValue = "relevance") String sort,
			@RequestParam(defaultValue = "1") int page,
			@RequestParam(defaultValue = "24") int pageSize,
			@RequestParam(defaultValue = "false") boolean debug) {
		SearchCriteria.Vehicle vehicle = make == null && model == null && year == null && engine == null ? null
				: new SearchCriteria.Vehicle(make, model, year, engine);
		SearchCriteria criteria = new SearchCriteria(q, vehicle, category, brand, brandType, minPrice, maxPrice, sort,
				page, pageSize);
		return toResponse(service.search(criteria, debug));
	}

	private static SearchResponse toResponse(SearchPage page) {
		List<SearchResponse.Item> items = page.items().stream()
				.map(i -> new SearchResponse.Item(i.skuCode(), i.name(), i.highlightedName(), i.snippet(), i.brand(),
						i.brandIsOem() ? "OEM" : "AFTERMARKET", i.category(), i.price(), i.onHand(), i.onHand() > 0,
						i.interchangeGroupId(), i.universal()))
				.toList();
		List<SearchResponse.Facet> facets = page.facets().stream().map(f -> new SearchResponse.Facet(f.name(),
				f.values().stream().map(v -> new SearchResponse.FacetValue(v.value(), v.count())).toList())).toList();
		SearchResponse.Debug debug = page.debug() == null ? null
				: new SearchResponse.Debug(page.debug().elasticsearchRequest(), page.debug().elasticsearchMillis());
		return new SearchResponse(page.total(), page.page(), page.pageSize(), items, facets, debug);
	}

}
