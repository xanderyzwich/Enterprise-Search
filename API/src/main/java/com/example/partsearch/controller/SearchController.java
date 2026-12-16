package com.example.partsearch.controller;

import com.example.partsearch.controller.dto.ProblemResponse;
import com.example.partsearch.controller.dto.SearchResponse;
import com.example.partsearch.service.SearchService;
import com.example.partsearch.service.dto.SearchCriteria;
import com.example.partsearch.service.dto.SearchPage;

import java.math.BigDecimal;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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

	@Operation(operationId = "search", summary = "Search the parts",
			description = "A vehicle limits the result to parts that fit it, and universal parts.")
	@ApiResponse(responseCode = "200", description = "One page of results, with the filters for them.",
			content = @Content(mediaType = "application/json", schema = @Schema(implementation = SearchResponse.class)))
	@ApiResponse(responseCode = "400", description = "A parameter is not valid.",
			content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemResponse.class)))
	@ApiResponse(responseCode = "503", description = "Elasticsearch or the catalog is down. Retry later.",
			content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemResponse.class)))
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

		boolean hasVehicleData = make != null || model != null || year != null || engine != null;
		SearchCriteria.Vehicle vehicle = hasVehicleData ? new SearchCriteria.Vehicle(make, model, year, engine) : null;
		SearchCriteria criteria = new SearchCriteria(q, vehicle, category, brand, brandType, minPrice, maxPrice, sort,
				page, pageSize);
		return toResponse(service.search(criteria, debug));
	}

	private static SearchResponse toResponse(SearchPage page) {
		List<SearchResponse.Item> items = page.items().stream()
				.map(SearchController::toItem)
				.toList();
		List<SearchResponse.Facet> facets = page.facets().stream()
				.map(SearchController::toFacet)
				.toList();

		return new SearchResponse(page.total(), page.page(), page.pageSize(), items, facets,
				toDebug(page.debug()), toRelaxation(page.relaxation()));
	}

	private static SearchResponse.Debug toDebug(SearchPage.Debug debug) {
		if (debug == null) {
			return null;
		}

		return new SearchResponse.Debug(debug.elasticsearchRequest(), debug.elasticsearchMillis());
	}

	private static SearchResponse.Relaxation toRelaxation(SearchPage.Relaxation relaxation) {
		if (relaxation == null) {
			return null;
		}

		return new SearchResponse.Relaxation(relaxation.kind().name(), relaxation.searchedText());
	}

	private static SearchResponse.Item toItem(SearchPage.Item i) {
		String brandType = i.brandIsOem() ? "OEM" : "AFTERMARKET";
		boolean inStock = i.onHand() > 0;

		return new SearchResponse.Item(i.skuCode(), i.name(), i.highlightedName(), i.snippet(), i.brand(),
				brandType, i.category(), i.price(), i.onHand(), inStock, i.interchangeGroupId(), i.universal());
	}

	private static SearchResponse.Facet toFacet(SearchPage.Facet f) {
		List<SearchResponse.FacetValue> values = f.values().stream()
				.map(v -> new SearchResponse.FacetValue(v.value(), v.count()))
				.toList();

		return new SearchResponse.Facet(f.name(), values);
	}

}
