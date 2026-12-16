package com.example.partsearch.elasticsearch.search;

import com.example.partsearch.elasticsearch.exception.IndexUnavailableException;
import com.example.partsearch.elasticsearch.index.PartIndex;
import com.example.partsearch.elasticsearch.index.SynonymRules;
import com.example.partsearch.elasticsearch.search.dto.PartSuggestions;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
 * The other names the typed text may mean ("windshield" for a wiper) are searched too, but rank below
 * a direct match.
 */
@Component
@RequiredArgsConstructor
public class PartSuggester {

	/** An alias ranks below a name that has the typed words itself. */
	private static final float ALIAS_BOOST = 0.5f;

	private final ElasticsearchClient client;

	private final SynonymRules synonyms;

	@SuppressWarnings("rawtypes")
	public PartSuggestions suggest(String text, int parts, int categories, int brands) {
		List<String> alternatives = alternatives(text);
		SearchRequest request = request(text, alternatives, parts, categories, brands);
		SearchResponse<Map> response;
		try {
			response = client.search(request, Map.class);
		}
		catch (IOException e) {
			throw new IndexUnavailableException("Elasticsearch cannot be reached: " + e.getMessage(), e);
		}
		catch (ElasticsearchException e) {
			// Same rule as PartSearcher: only outages can be retried.
			boolean retryCanWork = e.status() >= 500 || e.status() == 429 || e.status() == 404;
			if (retryCanWork) {
				throw new IndexUnavailableException("Elasticsearch answered " + e.status() + ": " + e.getMessage(), e);
			}
			throw e;
		}

		List<PartSuggestions.Part> hits = response.hits().hits().stream()
				.filter(h -> h.source() != null)
				.map(h -> new PartSuggestions.Part((String) h.source().get("name"), (String) h.source().get("sku_code")))
				.toList();
		List<String> texts = new ArrayList<>(List.of(text));
		texts.addAll(alternatives);
		return new PartSuggestions(hits, keys(response, "category"), keys(response, "brand"), texts);
	}

	/** The best parts for the text, with the categories and brands of the parts that match. */
	private static SearchRequest request(String text, List<String> alternatives, int parts, int categories, int brands) {
		Query matchingParts = query(text, alternatives);
		Aggregation categoryFacet = termsFacet("category", categories);
		Aggregation brandFacet = termsFacet("brand", brands);
		return SearchRequest.of(s -> {
			s.index(PartIndex.ALIAS);
			s.size(parts);
			s.query(matchingParts);
			s.source(src -> src.filter(f -> f.includes("name", "sku_code")));

			// Best score first. The id keeps the order the same between calls.
			s.sort(o -> o.score(sc -> sc.order(SortOrder.Desc)));
			s.sort(o -> o.field(f -> f.field("id").order(SortOrder.Asc)));

			s.aggregations("category", categoryFacet);
			s.aggregations("brand", brandFacet);
			return s;
		});
	}

	private static Aggregation termsFacet(String field, int size) {
		return Aggregation.of(a -> a.terms(t -> t.field(field).size(size)));
	}

	/**
	 * The other names to try: the aliases of the text, and the text with its last word in the
	 * singular ("shocks" finds "Shock Absorber": the prefix fields do not stem).
	 */
	private List<String> alternatives(String text) {
		String singular = singularLastWord(text);
		Set<String> found = new LinkedHashSet<>(synonyms.alternatives(text));
		if (!singular.equals(text)) {
			found.add(singular);
			found.addAll(synonyms.alternatives(singular));
		}

		found.remove(text);
		return List.copyOf(found);
	}

	private static String singularLastWord(String text) {
		int space = text.lastIndexOf(' ');
		String last = text.substring(space + 1);
		boolean endsInPluralS = last.endsWith("s") && !last.endsWith("ss");
		if (last.length() > 3 && endsInPluralS) {
			return text.substring(0, space + 1) + last.substring(0, last.length() - 1);
		}

		return text;
	}

	private static List<String> keys(SearchResponse<Map> response, String aggregation) {
		return response.aggregations().get(aggregation).sterms().buckets().array().stream()
				.map(b -> b.key().stringValue())
				.toList();
	}

	/**
	 * Active parts with every typed word starting a word of the name, or with the words of an
	 * alternative name, or a part number that starts with the text.
	 */
	private static Query query(String text, List<String> alternatives) {
		List<Query> names = new ArrayList<>();
		names.add(Query.of(x -> x.match(m -> m.field("name.prefix").query(text).operator(Operator.And))));
		alternatives.forEach(alternative -> names.add(
				Query.of(x -> x.match(m -> m.field("name.prefix").query(alternative).operator(Operator.And).boost(ALIAS_BOOST)))));

		Query words = Query.of(x -> x.bool(b -> b.should(names).minimumShouldMatch("1")));
		// sku_code is a lowercase keyword, so a prefix query works with any length, hyphens included.
		Query number = Query.of(x -> x.prefix(p -> p.field("sku_code").value(text.toLowerCase()).boost(3f)));
		Query active = Query.of(x -> x.term(t -> t.field("status").value("ACTIVE")));
		return Query.of(x -> x.bool(b -> b.filter(active).should(words).should(number).minimumShouldMatch("1")));
	}

}
