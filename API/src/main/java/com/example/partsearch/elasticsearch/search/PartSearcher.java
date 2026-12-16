package com.example.partsearch.elasticsearch.search;

import com.example.partsearch.elasticsearch.exception.IndexUnavailableException;
import com.example.partsearch.elasticsearch.index.PartIndex;
import com.example.partsearch.elasticsearch.search.dto.PartSearchQuery;
import com.example.partsearch.elasticsearch.search.dto.PartSearchResult;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregation;
import co.elastic.clients.elasticsearch._types.aggregations.AggregationRange;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.HighlightField;
import co.elastic.clients.elasticsearch.core.search.HighlighterEncoder;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.util.NamedValue;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Searches the {@code parts} alias. It knows the fields of the mapping and how to rank them,
 * and nothing about the business or about Postgres.
 *
 * <p>Ranking: a part number match beats a name match, which beats brand, category and
 * description matches. A vehicle is a filter, not a score.
 */
@Component
@RequiredArgsConstructor
public class PartSearcher {

	/** Facets, in the order they are returned. The key is the field that is counted. */
	private static final Map<String, String> FACET_FIELDS = new LinkedHashMap<>();

	static {
		FACET_FIELDS.put("category", "category");
		FACET_FIELDS.put("brand", "brand");
		FACET_FIELDS.put("brand_type", "brand_type");
	}

	private static final String PRICE_FACET = "price";

	/** Extra score when the category holds the whole typed phrase. */
	/**
	 * Most values of one facet that the index returns, so most checkboxes the page can show in one list.
	 * {@code SearchCriteria.MAX_FILTER_VALUES} must not be lower: a test checks it.
	 */
	public static final int FACET_SIZE = 50;

	private static final float CATEGORY_PHRASE_BOOST = 8f;

	/** Extra score when the name holds the whole typed phrase. Less than the category: see textQuery. */
	private static final float NAME_PHRASE_BOOST = 3f;

	private final ElasticsearchClient client;

	public PartSearchResult search(PartSearchQuery query) {
		SearchRequest request = build(query, false);
		SearchResponse<Void> response = run(request);

		// Only a looser search that found something is reported. When nothing is found there is nothing to explain.
		PartSearchResult.Relaxation relaxation = null;
		boolean nothingFound = total(response) == 0;
		boolean textHasSeveralWords = hasText(query.text()) && query.text().strip().contains(" ");
		if (nothingFound && textHasSeveralWords) {
			// Nothing has every word. Try once more with one word allowed to miss: "brake pds"
			// finds the brake parts, though no part says "pds".
			request = build(query, true);
			response = run(request);
			relaxation = new PartSearchResult.Relaxation(PartSearchResult.Relaxation.Kind.ONE_WORD_MAY_MISS, query.text().strip());

			String[] words = query.text().strip().split("\\s+");
			boolean stillNothingFound = total(response) == 0;
			if (stillNothingFound && words.length >= 3) {
				// Still nothing: two words are in no part ("oil pan gasket"). The last word is the product
				// and the words before it describe it, so look for the product alone.
				request = build(query.withText(words[words.length - 1]), false);
				response = run(request);
				relaxation = new PartSearchResult.Relaxation(PartSearchResult.Relaxation.Kind.PRODUCT_WORD_ONLY, words[words.length - 1]);
			}
		}

		List<PartSearchResult.Hit> hits = new ArrayList<>();
		for (Hit<Void> hit : response.hits().hits()) {
			hits.add(new PartSearchResult.Hit(Long.parseLong(hit.id()), hit.score() == null ? 0 : hit.score(),
					first(hit.highlight().get("name")), first(hit.highlight().get("description"))));
		}

		return new PartSearchResult(total(response) == 0 ? hits.size() : total(response), hits, facets(response), response.took(), json(request),
				total(response) == 0 ? null : relaxation);
	}

	private static long total(SearchResponse<Void> response) {
		return response.hits().total() == null ? response.hits().hits().size() : response.hits().total().value();
	}

	private SearchResponse<Void> run(SearchRequest request) {
		SearchResponse<Void> response;
		try {
			response = client.search(request, Void.class);
		}
		catch (IOException e) {
			throw new IndexUnavailableException("Elasticsearch cannot be reached: " + e.getMessage(), e);
		}
		catch (ElasticsearchException e) {
			// Down or overloaded (5xx, 429) or no index yet (404): retry can work. Anything else
			// (such as 400 for a rejected query) is our bug and must stay a plain error.
			boolean retryCanWork = e.status() >= 500 || e.status() == 429 || e.status() == 404;
			if (retryCanWork) {
				throw new IndexUnavailableException(
						"Elasticsearch answered " + e.status() + ": " + e.getMessage(), e);
			}
			throw e;
		}

		return response;
	}

	SearchRequest build(PartSearchQuery q) {
		return build(q, false);
	}

	/** {@code relaxed}: one word of the text may be missing from a part. */
	private SearchRequest build(PartSearchQuery q, boolean relaxed) {
		return SearchRequest.of(s -> {
			s.index(PartIndex.ALIAS).from(q.from()).size(q.size()).trackTotalHits(t -> t.enabled(true))
					.source(src -> src.fetch(false)).query(baseQuery(q, relaxed)).postFilter(facetFilter(q, null));
			sort(s, q.sort());

			s.aggregations(FACET_FIELDS.keySet().stream()
					.collect(LinkedHashMap::new, (map, name) -> map.put(name, termsFacet(q, name)), Map::putAll));
			s.aggregations(PRICE_FACET, priceFacet(q));

			// The html encoder escapes the part text, so the only tags in a highlight are <mark>.
			s.highlight(h -> h.encoder(HighlighterEncoder.Html).preTags("<mark>").postTags("</mark>").fields(NamedValue.of("name", HighlightField.of(f -> f.numberOfFragments(0))))
					.fields(NamedValue.of("description",
							HighlightField.of(f -> f.fragmentSize(140).numberOfFragments(1)))));

			return s;
		});
	}

	// ---- the query: text and vehicle (always applied, so they narrow the facets too)

	private static Query baseQuery(PartSearchQuery q, boolean relaxed) {
		List<Query> must = new ArrayList<>();
		List<Query> filter = new ArrayList<>();
		filter.add(Query.of(f -> f.term(t -> t.field("status").value("ACTIVE"))));

		if (hasText(q.text())) {
			must.add(textQuery(q.text().strip(), relaxed, q.categoryBoosts()));
		}

		boolean hasVehicle = q.vehicle() != null && !q.vehicle().isEmpty();
		if (hasVehicle) {
			filter.add(vehicleQuery(q.vehicle()));
		}

		return Query.of(b -> b.bool(bool -> {
			if (must.isEmpty()) {
				bool.must(m -> m.matchAll(a -> a));
			}
			return bool.must(must).filter(filter);
		}));
	}

	/** A part number, or the start of one, or words in the name, brand, category or description.
	 * Up to two words must all match; with more words, 75% of them must. */
	private static Query textQuery(String text, boolean relaxed, List<PartSearchQuery.CategoryBoost> categoryBoosts) {
		Query partNumber = Query.of(x -> x.term(t -> t.field("sku_code").value(text.toLowerCase()).boost(20f)));
		Query partNumberStart = Query.of(x -> x.match(m -> m.field("sku_code.prefix").query(text).operator(Operator.And).boost(4f)));
		Query words = Query.of(x -> x.multiMatch(m -> m
				.query(text)
				.fields("name^3", "brand.text^2", "category.text^2", "category_group.text", "description", "attributes_text")
				.minimumShouldMatch(relaxed ? "-1" : "2<75%")));
		// Rewards only: a part whose category or name holds the whole phrase comes first. Without it,
		// "synthetic oil" ranks Oil Filters ("Synthetic Oil Filter") above the Synthetic Oil category.
		Query categoryPhrase = Query.of(x -> x.matchPhrase(m -> m.field("category.text").query(text).boost(CATEGORY_PHRASE_BOOST)));
		Query namePhrase = Query.of(x -> x.matchPhrase(m -> m.field("name").query(text).boost(NAME_PHRASE_BOOST)));
		return Query.of(x -> x.bool(b -> {
			b.should(partNumber).should(partNumberStart).should(words).should(categoryPhrase).should(namePhrase);

			// The text names these categories (see CategoryMatcher): their parts rank higher.
			for (PartSearchQuery.CategoryBoost boost : categoryBoosts) {
				b.should(s -> s.term(t -> t.field("category").value(boost.category()).boost(boost.weight())));
			}

			return b.minimumShouldMatch("1");
		}));
	}

	/** The part fits this vehicle (one vehicle matches every given field) or fits any vehicle. */
	private static Query vehicleQuery(PartSearchQuery.Vehicle v) {
		List<Query> terms = new ArrayList<>();
		addTerm(terms, "fitment.make", v.make());
		addTerm(terms, "fitment.model", v.model());
		addTerm(terms, "fitment.engine", v.engine());

		if (v.year() != null) {
			terms.add(Query.of(t -> t.term(x -> x.field("fitment.year").value(v.year()))));
		}

		Query fits = Query.of(x -> x.nested(n -> n.path("fitment").query(inner -> inner.bool(b -> b.filter(terms)))));
		Query universal = Query.of(x -> x.term(t -> t.field("universal").value(true)));
		return Query.of(x -> x.bool(b -> b.should(fits).should(universal).minimumShouldMatch("1")));
	}

	private static void addTerm(List<Query> terms, String field, String value) {
		if (hasText(value)) {
			terms.add(Query.of(t -> t.term(x -> x.field(field).value(value))));
		}
	}

	// ---- facets and the post filter

	/**
	 * The filters of the facets, all of them except {@code skip}. The hit list uses all
	 * (skip is null). Each facet leaves out its own filter, so choosing a brand does not hide
	 * the other brands.
	 */
	private static Query facetFilter(PartSearchQuery q, String skip) {
		List<Query> filters = new ArrayList<>();
		addAny(filters, skip, "category", "category", q.categories());
		addAny(filters, skip, "brand", "brand", q.brands());
		addAny(filters, skip, "brand_type", "brand_type", q.brandTypes());

		boolean pricesAreSkipped = PRICE_FACET.equals(skip);
		boolean hasPriceRange = q.minPrice() != null || q.maxPrice() != null;
		if (!pricesAreSkipped && hasPriceRange) {
			filters.add(Query.of(f -> f.range(r -> r.number(n -> {
				n.field("price");
				if (q.minPrice() != null) {
					n.gte(q.minPrice().doubleValue());
				}
				if (q.maxPrice() != null) {
					n.lte(q.maxPrice().doubleValue());
				}
				return n;
			}))));
		}

		return filters.isEmpty() ? Query.of(f -> f.matchAll(a -> a)) : Query.of(f -> f.bool(b -> b.filter(filters)));
	}

	private static void addAny(List<Query> filters, String skip, String facet, String field, List<String> values) {
		boolean isSkipped = facet.equals(skip);
		boolean hasChoices = values != null && !values.isEmpty();
		if (!isSkipped && hasChoices) {
			List<FieldValue> chosen = values.stream()
					.map(FieldValue::of)
					.toList();
			filters.add(Query.of(f -> f.terms(t -> t.field(field).terms(v -> v.value(chosen)))));
		}
	}

	private static Aggregation termsFacet(PartSearchQuery q, String name) {
		return Aggregation.of(a -> a.filter(facetFilter(q, name)).aggregations("values",
				Aggregation.of(v -> v.terms(t -> t.field(FACET_FIELDS.get(name)).size(FACET_SIZE)))));
	}

	private static Aggregation priceFacet(PartSearchQuery q) {
		return Aggregation.of(a -> a.filter(facetFilter(q, PRICE_FACET)).aggregations("values",
				Aggregation.of(v -> v.range(r -> r.field("price")
						.ranges(range("under-25", null, 25.0), range("25-50", 25.0, 50.0),
								range("50-100", 50.0, 100.0), range("100-200", 100.0, 200.0),
								range("200-and-over", 200.0, null))))));
	}

	private static AggregationRange range(String key, Double from, Double to) {
		return AggregationRange.of(r -> {
			r.key(key);
			if (from != null) {
				r.from(from);
			}
			if (to != null) {
				r.to(to);
			}
			return r;
		});
	}

	private static Map<String, List<PartSearchResult.Bucket>> facets(SearchResponse<Void> response) {
		Map<String, List<PartSearchResult.Bucket>> out = new LinkedHashMap<>();
		for (String name : FACET_FIELDS.keySet()) {
			var values = response.aggregations().get(name).filter().aggregations().get("values").sterms();
			out.put(name, values.buckets().array().stream()
					.map(b -> new PartSearchResult.Bucket(b.key().stringValue(), b.docCount()))
					.toList());
		}

		var prices = response.aggregations().get(PRICE_FACET).filter().aggregations().get("values").range();
		out.put(PRICE_FACET, prices.buckets().array().stream()
				.map(b -> new PartSearchResult.Bucket(b.key(), b.docCount()))
				.toList());

		return out;
	}

	private static void sort(SearchRequest.Builder s, PartSearchQuery.Sort sort) {
		switch (sort == null ? PartSearchQuery.Sort.RELEVANCE : sort) {
			case PRICE_ASC -> s.sort(o -> o.field(f -> f.field("price").order(SortOrder.Asc)))
					.sort(o -> o.field(f -> f.field("id").order(SortOrder.Asc)));
			case PRICE_DESC -> s.sort(o -> o.field(f -> f.field("price").order(SortOrder.Desc)))
					.sort(o -> o.field(f -> f.field("id").order(SortOrder.Asc)));
			// Same score: lower price first, then id, so the order never changes between calls.
			default -> s.sort(o -> o.score(sc -> sc.order(SortOrder.Desc)))
					.sort(o -> o.field(f -> f.field("price").order(SortOrder.Asc)))
					.sort(o -> o.field(f -> f.field("id").order(SortOrder.Asc)));
		}
	}

	private static String first(List<String> values) {
		return values == null || values.isEmpty() ? null : values.get(0);
	}

	private static boolean hasText(String value) {
		return value != null && !value.isBlank();
	}

	private static String json(SearchRequest request) {
		String text = request.toString();
		int start = text.indexOf('{');
		return start < 0 ? text : text.substring(start);
	}

}
