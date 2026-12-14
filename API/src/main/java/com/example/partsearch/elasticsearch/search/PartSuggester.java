package com.example.partsearch.elasticsearch.search;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import com.example.partsearch.elasticsearch.exception.IndexUnavailableException;
import com.example.partsearch.elasticsearch.index.PartIndex;
import com.example.partsearch.elasticsearch.search.dto.PartSuggestions;
import com.example.partsearch.service.dto.Part;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregation;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Finds what a shopper may be typing: parts whose name has the words typed so far (the last
 * word may be unfinished), parts whose number starts with the text, and the categories and
 * brands of those parts. It uses the prefix fields of the mapping, so it needs no extra index.
 */
@Component
@RequiredArgsConstructor
public class PartSuggester {

	private final ElasticsearchClient client;

	@SuppressWarnings("rawtypes")
	public PartSuggestions suggest(String text, int parts, int categories, int brands) {
		SearchRequest request = SearchRequest.of(s -> s.index(PartIndex.ALIAS).size(parts).query(query(text))
				.source(src -> src.filter(f -> f.includes("name", "sku_code")))
				.sort(o -> o.score(sc -> sc.order(SortOrder.Desc))).sort(o -> o.field(f -> f.field("id").order(SortOrder.Asc)))
				.aggregations("category", Aggregation.of(a -> a.terms(t -> t.field("category").size(categories))))
				.aggregations("brand", Aggregation.of(a -> a.terms(t -> t.field("brand").size(brands)))));
		SearchResponse<Map> response;
		try {
			response = client.search(request, Map.class);
		}
		catch (IOException e) {
			throw new IndexUnavailableException("Elasticsearch cannot be reached: " + e.getMessage(), e);
		}
		catch (ElasticsearchException e) {
			// Same rule as PartSearcher: only outages can be retried.
			if (e.status() >= 500 || e.status() == 429 || e.status() == 404) {
				throw new IndexUnavailableException("Elasticsearch answered " + e.status() + ": " + e.getMessage(), e);
			}
			throw e;
		}
		List<PartSuggestions.Part> hits = response.hits().hits().stream()
				.filter(h -> h.source() != null)
				.map(h -> new PartSuggestions.Part((String) h.source().get("name"), (String) h.source().get("sku_code")))
				.toList();
		return new PartSuggestions(hits, keys(response, "category"), keys(response, "brand"));
	}

	private static List<String> keys(SearchResponse<Map> response, String aggregation) {
		return response.aggregations().get(aggregation).sterms().buckets().array().stream()
				.map(b -> b.key().stringValue()).toList();
	}

	/** Active parts with every typed word starting a word of the name, or a part number that starts with the text. */
	private static Query query(String text) {
		Query words = Query.of(x -> x.match(m -> m.field("name.prefix").query(text).operator(Operator.And)));
		// sku_code is a lowercase keyword, so a prefix query works with any length, hyphens included.
		Query number = Query.of(x -> x.prefix(p -> p.field("sku_code").value(text.toLowerCase()).boost(3f)));
		Query active = Query.of(x -> x.term(t -> t.field("status").value("ACTIVE")));
		return Query.of(x -> x.bool(b -> b.filter(active).should(words).should(number).minimumShouldMatch("1")));
	}

}
