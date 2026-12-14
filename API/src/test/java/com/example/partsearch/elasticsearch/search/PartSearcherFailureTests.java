package com.example.partsearch.elasticsearch.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.List;

import com.example.partsearch.elasticsearch.exception.IndexUnavailableException;
import com.example.partsearch.elasticsearch.search.dto.PartSearchQuery;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import co.elastic.clients.elasticsearch._types.ErrorResponse;
import co.elastic.clients.elasticsearch.core.SearchRequest;

import org.junit.jupiter.api.Test;

/**
 * Which Elasticsearch failures mean "try again later" and which are our bug. No containers
 * needed: the client is a mock.
 */
class PartSearcherFailureTests {

	private static final PartSearchQuery QUERY = new PartSearchQuery("pads", null, List.of(), List.of(), List.of(),
			null, null, PartSearchQuery.Sort.RELEVANCE, 0, 24);

	private final ElasticsearchClient client = mock(ElasticsearchClient.class);

	private final PartSearcher searcher = new PartSearcher(client);

	private static ElasticsearchException failure(int status) {
		ErrorResponse error = ErrorResponse.of(e -> e.status(status).error(er -> er.type("some_error").reason("why")));
		return new ElasticsearchException("search", error);
	}

	private void clientThrows(Exception e) throws IOException {
		when(client.search(any(SearchRequest.class), eq(Void.class))).thenThrow(e);
	}

	@Test
	void aConnectionFailureIsUnavailable() throws Exception {
		clientThrows(new IOException("Connection refused"));
		assertThatThrownBy(() -> searcher.search(QUERY)).isInstanceOf(IndexUnavailableException.class)
				.hasMessageContaining("cannot be reached").hasMessageContaining("Connection refused");
	}

	@Test
	void serverErrorsOverloadAndAMissingIndexAreUnavailable() throws Exception {
		for (int status : new int[] { 500, 502, 503, 429, 404 }) {
			clientThrows(failure(status));
			assertThatThrownBy(() -> searcher.search(QUERY)).as("status " + status)
					.isInstanceOf(IndexUnavailableException.class).hasMessageContaining(String.valueOf(status));
		}
	}

	@Test
	void aRejectedQueryIsOurBugAndIsNotHiddenAsUnavailable() throws Exception {
		clientThrows(failure(400));
		assertThatThrownBy(() -> searcher.search(QUERY)).isInstanceOf(ElasticsearchException.class)
				.satisfies(e -> assertThat(((ElasticsearchException) e).status()).isEqualTo(400));
	}

}
