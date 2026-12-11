package com.example.partsearch.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import com.example.partsearch.elasticsearch.PartSearchQuery;
import com.example.partsearch.elasticsearch.PartSearchResult;
import com.example.partsearch.elasticsearch.PartSearcher;
import com.example.partsearch.postgres.SkuEntity;
import com.example.partsearch.postgres.SkuRepository;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Runs a search: the index ranks and counts, then Postgres supplies the live record of each
 * hit (price, stock). The index returns ids only, so a price change is visible at once.
 */
@Service
public class SearchService {

	private static final Logger log = LoggerFactory.getLogger(SearchService.class);

	private final PartSearcher searcher;

	private final SkuRepository skus;

	private final InventoryService inventory;

	private final Timer timer;

	private final Counter zeroResults;

	private final Counter staleHits;

	public SearchService(PartSearcher searcher, SkuRepository skus, InventoryService inventory,
			MeterRegistry meters) {
		this.searcher = searcher;
		this.skus = skus;
		this.inventory = inventory;
		this.timer = Timer.builder("search.requests").description("Time to answer a search").register(meters);
		this.zeroResults = Counter.builder("search.zero.results").description("Searches with no hits")
				.register(meters);
		this.staleHits = Counter.builder("search.stale.hits")
				.description("Hits whose SKU is no longer in Postgres (the index is behind)").register(meters);
	}

	public SearchPage search(SearchCriteria criteria, boolean debug) {
		long start = System.nanoTime();
		PartSearchResult result = searcher.search(toQuery(criteria));

		List<Long> ids = result.hits().stream().map(PartSearchResult.Hit::id).toList();
		Map<Long, SkuEntity> records = skus.findAllWithDetails(ids).stream()
				.collect(Collectors.toMap(SkuEntity::getId, sku -> sku));
		Map<Long, Integer> onHand = inventory.onHand(ids);

		// Keep the order of the index. A hit without a record means the index is behind: skip it.
		List<SearchPage.Item> items = result.hits().stream().map(hit -> {
			SkuEntity sku = records.get(hit.id());
			if (sku == null) {
				staleHits.increment();
				log.warn("Hit {} is in the index but not in Postgres; skipped", hit.id());
				return null;
			}
			return new SearchPage.Item(sku.getId(), sku.getSkuCode(), sku.getName(),
					hit.nameHighlight() != null ? hit.nameHighlight() : sku.getName(), hit.descriptionHighlight(),
					sku.getBrand().getName(), "OEM".equals(sku.getBrand().getType()), sku.getCategory().getName(),
					sku.getPrice(), onHand.getOrDefault(sku.getId(), 0), sku.getInterchangeGroupId());
		}).filter(Objects::nonNull).toList();

		List<SearchPage.Facet> facets = result.facets().entrySet().stream()
				.map(e -> new SearchPage.Facet(e.getKey(),
						e.getValue().stream().map(b -> new SearchPage.FacetValue(b.value(), b.count())).toList()))
				.toList();

		long totalNanos = System.nanoTime() - start;
		timer.record(totalNanos, java.util.concurrent.TimeUnit.NANOSECONDS);
		if (result.total() == 0) {
			zeroResults.increment();
		}
		log.info("search q=\"{}\" vehicle={} categories={} brands={} brandTypes={} price={}..{} sort={} page={} hits={} "
				+ "esMs={} totalMs={}", criteria.text() == null ? "" : criteria.text(), criteria.vehicle(),
				criteria.categories(), criteria.brands(), criteria.brandTypes(), criteria.minPrice(),
				criteria.maxPrice(), criteria.sort(), criteria.page(), result.total(), result.tookMillis(),
				totalNanos / 1_000_000);

		SearchPage.Debug details = debug ? new SearchPage.Debug(result.requestJson(), result.tookMillis()) : null;
		return new SearchPage(result.total(), criteria.page(), criteria.pageSize(), items, facets, details);
	}

	private static PartSearchQuery toQuery(SearchCriteria c) {
		PartSearchQuery.Vehicle vehicle = c.vehicle() == null ? null
				: new PartSearchQuery.Vehicle(blankToNull(c.vehicle().make()), blankToNull(c.vehicle().model()),
						c.vehicle().year(), blankToNull(c.vehicle().engine()));
		PartSearchQuery.Sort sort = switch (c.sort()) {
			case "price-asc" -> PartSearchQuery.Sort.PRICE_ASC;
			case "price-desc" -> PartSearchQuery.Sort.PRICE_DESC;
			default -> PartSearchQuery.Sort.RELEVANCE;
		};
		return new PartSearchQuery(blankToNull(c.text()), vehicle, c.categories(), c.brands(), c.brandTypes(),
				c.minPrice(), c.maxPrice(), sort, (c.page() - 1) * c.pageSize(), c.pageSize());
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
