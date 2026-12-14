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

		List<Long> ids = result.hits().stream().map(PartSearchResult.Hit::id).toList();
		Map<Long, SkuEntity> records = skus.findAllWithDetails(ids).stream()
				.collect(Collectors.toMap(SkuEntity::getId, sku -> sku));
		Map<Long, Integer> onHand = inventory.onHand(ids);

		// Keep the order of the index. A hit without a record means the index is behind: skip it.
		List<SearchPage.Item> items = result.hits().stream().map(hit -> {
			SkuEntity sku = records.get(hit.id());
			if (sku == null) {
				meters.counter("search.stale.hits").increment();
				log.warn("Hit {} is in the index but not in Postgres; skipped", hit.id());
				return null;
			}
			return new SearchPage.Item(sku.getId(), sku.getSkuCode(), sku.getName(),
					hit.nameHighlight() != null ? hit.nameHighlight() : HtmlUtils.htmlEscape(sku.getName()), hit.descriptionHighlight(),
					sku.getBrand().getName(), "OEM".equals(sku.getBrand().getType()), sku.getCategory().getName(),
					sku.getPrice(), onHand.getOrDefault(sku.getId(), 0), sku.getInterchangeGroupId(), sku.isUniversal());
		}).filter(Objects::nonNull).toList();

		List<SearchPage.Facet> facets = result.facets().entrySet().stream()
				.map(e -> new SearchPage.Facet(e.getKey(),
						e.getValue().stream().map(b -> new SearchPage.FacetValue(b.value(), b.count())).toList()))
				.toList();

		long totalNanos = System.nanoTime() - start;
		meters.timer("search.requests").record(totalNanos, TimeUnit.NANOSECONDS);
		if (result.total() == 0) {
			meters.counter("search.zero.results").increment();
		}
		log.info("search q=\"{}\" vehicle={} categories={} brands={} brandTypes={} price={}..{} sort={} page={} hits={} "
				+ "esMs={} totalMs={}", criteria.text() == null ? "" : criteria.text(), criteria.vehicle(),
				criteria.categories(), criteria.brands(), criteria.brandTypes(), criteria.minPrice(),
				criteria.maxPrice(), criteria.sort(), criteria.page(), result.total(), result.tookMillis(),
				totalNanos / 1_000_000);

		SearchPage.Debug details = debug ? new SearchPage.Debug(result.requestJson(), result.tookMillis()) : null;
		SearchPage.Relaxation relaxation = result.relaxation() == null ? null
				: new SearchPage.Relaxation(SearchPage.Relaxation.Kind.valueOf(result.relaxation().kind().name()),
						result.relaxation().searchedText());
		return new SearchPage(result.total(), criteria.page(), criteria.pageSize(), items, facets, details, relaxation);
	}

	private PartSearchQuery toQuery(SearchCriteria c) {
		PartSearchQuery.Vehicle vehicle = c.vehicle() == null ? null
				: new PartSearchQuery.Vehicle(blankToNull(c.vehicle().make()), blankToNull(c.vehicle().model()),
						c.vehicle().year(), blankToNull(c.vehicle().engine()));
		PartSearchQuery.Sort sort = switch (c.sort()) {
			case "price-asc" -> PartSearchQuery.Sort.PRICE_ASC;
			case "price-desc" -> PartSearchQuery.Sort.PRICE_DESC;
			default -> PartSearchQuery.Sort.RELEVANCE;
		};
		return new PartSearchQuery(blankToNull(c.text()), vehicle, c.categories(), c.brands(), c.brandTypes(),
				c.minPrice(), c.maxPrice(), sort, (c.page() - 1) * c.pageSize(), c.pageSize(),
				categoryMatcher.match(c.text()));
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
