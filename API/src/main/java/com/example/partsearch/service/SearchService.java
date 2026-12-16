package com.example.partsearch.service;

import com.example.partsearch.elasticsearch.exception.IndexUnavailableException;
import com.example.partsearch.elasticsearch.search.PartSearcher;
import com.example.partsearch.elasticsearch.search.dto.PartSearchQuery;
import com.example.partsearch.elasticsearch.search.dto.PartSearchResult;
import com.example.partsearch.postgres.entity.SkuEntity;
import com.example.partsearch.postgres.repository.SkuRepository;
import com.example.partsearch.service.dto.SearchCriteria;
import com.example.partsearch.service.dto.SearchPage;
import com.example.partsearch.service.exception.SearchUnavailableException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

/**
 * Runs a search: the index ranks and counts, then Postgres supplies the live record of each
 * hit (price, stock). The index returns ids only, so a price change is visible at once.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SearchService {

	private final PartSearcher searcher;

	private final SkuRepository skus;

	private final InventoryService inventory;

	private final MeterRegistry meters;

	private final CategoryMatcher categoryMatcher;

	public SearchPage search(SearchCriteria criteria, boolean debug) {
		long start = System.nanoTime();
		PartSearchResult result;
		try {
			result = searcher.search(toQuery(criteria));
		}
		catch (IndexUnavailableException e) {
			throw new SearchUnavailableException(e.getMessage(), e);
		}

		List<Long> ids = result.hits().stream()
				.map(PartSearchResult.Hit::id)
				.toList();
		Map<Long, SkuEntity> records = skus.findAllWithDetails(ids).stream()
				.collect(Collectors.toMap(SkuEntity::getId, sku -> sku));
		Map<Long, Integer> onHand = inventory.onHand(ids);

		// Keep the order of the index. A hit without a record means the index is behind: skip it.
		List<SearchPage.Item> items = result.hits().stream()
				.map(hit -> {
					SkuEntity sku = records.get(hit.id());
					if (sku == null) {
						meters.counter("search.stale.hits").increment();
						log.warn("Hit {} is in the index but not in Postgres; skipped", hit.id());
						return null;
					}

					return toItem(hit, sku, onHand.getOrDefault(sku.getId(), 0));
				})
				.filter(Objects::nonNull)
				.toList();

		List<SearchPage.Facet> facets = result.facets().entrySet().stream()
				.map(e -> toFacet(e.getKey(), e.getValue()))
				.toList();

		long totalNanos = System.nanoTime() - start;
		recordMetrics(result, totalNanos);
		logSearch(criteria, result, totalNanos);

		SearchPage.Debug details = debug ? new SearchPage.Debug(result.requestJson(), result.tookMillis()) : null;

		return new SearchPage(result.total(), criteria.page(), criteria.pageSize(), items, facets, details,
				toRelaxation(result.relaxation()));
	}

	private static SearchPage.Facet toFacet(String name, List<PartSearchResult.Bucket> buckets) {
		List<SearchPage.FacetValue> values = buckets.stream()
				.map(b -> new SearchPage.FacetValue(b.value(), b.count()))
				.toList();

		return new SearchPage.Facet(name, values);
	}

	private void recordMetrics(PartSearchResult result, long totalNanos) {
		meters.timer("search.requests").record(totalNanos, TimeUnit.NANOSECONDS);
		if (result.total() == 0) {
			meters.counter("search.zero.results").increment();
		}
	}

	private static void logSearch(SearchCriteria criteria, PartSearchResult result, long totalNanos) {
		String text = criteria.text() == null ? "" : criteria.text();
		long totalMillis = totalNanos / 1_000_000;

		log.info("search q=\"{}\" vehicle={} categories={} brands={} brandTypes={} price={}..{} sort={} page={} hits={} "
				+ "esMs={} totalMs={}", text, criteria.vehicle(),
				criteria.categories(), criteria.brands(), criteria.brandTypes(), criteria.minPrice(),
				criteria.maxPrice(), criteria.sort(), criteria.page(), result.total(), result.tookMillis(),
				totalMillis);
	}

	private static SearchPage.Relaxation toRelaxation(PartSearchResult.Relaxation relaxation) {
		if (relaxation == null) {
			return null;
		}

		SearchPage.Relaxation.Kind kind = SearchPage.Relaxation.Kind.valueOf(relaxation.kind().name());

		return new SearchPage.Relaxation(kind, relaxation.searchedText());
	}

	/** One result line: the record from Postgres with the highlights of the index hit. */
	private static SearchPage.Item toItem(PartSearchResult.Hit hit, SkuEntity sku, int onHand) {
		String name = sku.getName();
		String highlightedName = hit.nameHighlight() != null ? hit.nameHighlight() : HtmlUtils.htmlEscape(name);
		boolean brandIsOem = "OEM".equals(sku.getBrand().getType());

		return new SearchPage.Item(sku.getId(), sku.getSkuCode(), name, highlightedName, hit.descriptionHighlight(),
				sku.getBrand().getName(), brandIsOem, sku.getCategory().getName(),
				sku.getPrice(), onHand, sku.getInterchangeGroupId(), sku.isUniversal());
	}

	private PartSearchQuery toQuery(SearchCriteria c) {
		PartSearchQuery.Sort sort = switch (c.sort()) {
			case "price-asc" -> PartSearchQuery.Sort.PRICE_ASC;
			case "price-desc" -> PartSearchQuery.Sort.PRICE_DESC;
			default -> PartSearchQuery.Sort.RELEVANCE;
		};

		return new PartSearchQuery(Strings.blankToNull(c.text()), toVehicle(c.vehicle()), c.categories(), c.brands(),
				c.brandTypes(), c.minPrice(), c.maxPrice(), sort, (c.page() - 1) * c.pageSize(), c.pageSize(),
				categoryMatcher.match(c.text()));
	}

	private static PartSearchQuery.Vehicle toVehicle(SearchCriteria.Vehicle vehicle) {
		if (vehicle == null) {
			return null;
		}

		return new PartSearchQuery.Vehicle(Strings.blankToNull(vehicle.make()), Strings.blankToNull(vehicle.model()),
				vehicle.year(), Strings.blankToNull(vehicle.engine()));
	}

}
