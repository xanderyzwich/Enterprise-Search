package com.example.partsearch.elasticsearch.index;

import com.example.partsearch.elasticsearch.index.entity.PartDocument;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Optional;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.BulkRequest;
import co.elastic.clients.elasticsearch.core.BulkResponse;
import co.elastic.clients.elasticsearch.core.bulk.BulkResponseItem;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Everything the API does to the parts index itself: create a versioned index, bulk write
 * documents, and move the {@code parts} alias. Searching is not here.
 *
 * <p>Readers always use the alias. A rebuild writes a new index {@code parts-<timestamp>}
 * and moves the alias in one atomic step, so search never sees a half built index.
 */
@Component
@RequiredArgsConstructor
public class PartIndex {

	public static final String ALIAS = "parts";

	/** Prefix of the versioned index names. */
	public static final String INDEX_PREFIX = ALIAS + "-";

	/** Indices kept after a switch: the new one and the one before it (for a manual roll back). */
	private static final int KEEP = 2;

	private final ElasticsearchClient client;

	private final IndexDefinition definition;

	public void create(String index) {
		call(() -> client.indices().create(c -> c.index(index).withJson(new StringReader(definition.json()))));
	}

	/** Writes the documents in one bulk request and fails if any document is rejected. */
	public void write(String index, List<PartDocument> documents) {
		if (documents.isEmpty()) {
			return;
		}

		BulkRequest.Builder bulk = new BulkRequest.Builder();
		for (PartDocument document : documents) {
			bulk.operations(op -> op.index(i -> i.index(index).id(String.valueOf(document.id()))
					.document(document.source())));
		}

		BulkResponse response = call(() -> client.bulk(bulk.build()));
		if (response.errors()) {
			String first = response.items().stream()
					.filter(item -> item.error() != null)
					.map(PartIndex::describe)
					.findFirst()
					.orElse("unknown error");
			throw new IllegalStateException("Elasticsearch rejected documents. First error: " + first);
		}
	}

	public void refresh(String index) {
		call(() -> client.indices().refresh(r -> r.index(index)));
	}

	public long count(String index) {
		return call(() -> client.count(c -> c.index(index))).count();
	}

	/**
	 * Points the alias at {@code index} (removing it from any other index in the same atomic
	 * request), then deletes all but the newest {@value #KEEP} versioned indices.
	 */
	public void switchAliasTo(String index) {
		List<String> before = aliasedIndices();
		call(() -> client.indices().updateAliases(u -> {
			u.actions(a -> a.add(add -> add.index(index).alias(ALIAS)));
			before.stream()
					.filter(old -> !old.equals(index))
					.forEach(old -> u.actions(a -> a.remove(remove -> remove.index(old).alias(ALIAS))));
			return u;
		}));

		var indices = call(() -> client.indices().get(g -> g.index(INDEX_PREFIX + "*"))).indices();
		List<String> versions = indices.keySet().stream()
				.sorted()
				.toList();
		versions.stream()
				.limit(Math.max(0, versions.size() - KEEP))
				.filter(old -> !old.equals(index))
				.forEach(this::delete);
	}

	/** The index the alias points at now, if the alias exists. */
	public Optional<String> currentIndex() {
		return aliasedIndices().stream().findFirst();
	}

	public void delete(String index) {
		call(() -> client.indices().delete(d -> d.index(index).ignoreUnavailable(true)));
	}

	private List<String> aliasedIndices() {
		boolean exists = call(() -> client.indices().existsAlias(e -> e.name(ALIAS))).value();
		if (!exists) {
			return List.of();
		}
		return call(() -> client.indices().getAlias(g -> g.name(ALIAS))).aliases().keySet().stream()
				.sorted()
				.toList();
	}

	private static String describe(BulkResponseItem item) {
		return "id " + item.id() + ": " + item.error().type() + " - " + item.error().reason();
	}

	private interface Call<T> {

		T run() throws IOException;

	}

	private static <T> T call(Call<T> call) {
		try {
			return call.run();
		}
		catch (IOException e) {
			throw new UncheckedIOException("Elasticsearch request failed: " + e.getMessage(), e);
		}
	}

}
