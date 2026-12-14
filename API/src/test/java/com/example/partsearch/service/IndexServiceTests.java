package com.example.partsearch.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.sql.DataSource;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import com.example.partsearch.TestcontainersConfiguration;
import com.example.partsearch.elasticsearch.index.PartIndex;
import com.example.partsearch.service.dto.IndexResult;
import com.example.partsearch.support.TestCatalog;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Builds the index from a small catalog in a real Postgres and a real Elasticsearch, then
 * searches it. This is the base for the relevance tests of the search work.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class IndexServiceTests {

	@Autowired
	private DataSource dataSource;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private ElasticsearchClient client;

	@Autowired
	private IndexService indexService;

	@Autowired
	private PartIndex partIndex;

	private TestCatalog catalog;

	@BeforeEach
	void catalog() throws IOException {
		catalog = new TestCatalog(jdbc, dataSource, client);
		catalog.reset();
		catalog.standardParts();
	}

	@AfterEach
	void cleanUp() throws IOException {
		catalog.deleteIndices();
		catalog.clear();
	}

	@Test
	void buildsTheIndexAndPointsTheAliasAtIt() {
		assertThat(indexService.isMissing()).isTrue();

		IndexResult result = indexService.rebuild();

		assertThat(result.documents()).isEqualTo(8);
		assertThat(partIndex.currentIndex()).contains(result.index());
		assertThat(indexService.isMissing()).isFalse();
		assertThat(partIndex.count(PartIndex.ALIAS)).isEqualTo(8);
	}

	@Test
	void findsAPartByItsNumberInAnyCaseAndByTheStartOfIt() throws IOException {
		indexService.rebuild();

		assertThat(skus(Query.of(q -> q.term(t -> t.field("sku_code").value("hon-bp-10001")))))
				.containsExactly("HON-BP-10001");
		assertThat(skus(Query.of(q -> q.term(t -> t.field("sku_code").value("HON-BP-10001")))))
				.containsExactly("HON-BP-10001");
		assertThat(skus(Query.of(q -> q.match(m -> m.field("sku_code.prefix").query("cal-bp")))))
				.contains("CAL-BP-20002");
	}

	@Test
	void matchesPluralsAndSynonyms() throws IOException {
		indexService.rebuild();

		// "pad" matches "Pads" through the stemmer.
		assertThat(skus(match("name", "brake pad", Operator.And))).containsExactlyInAnyOrder("HON-BP-10001",
				"CAL-BP-20002", "BRI-BP-20003", "TOY-BP-40001", "CAL-BP-99999");
		// "brake shoe" is a synonym of "brake pad" in synonyms.txt.
		assertThat(skus(match("name", "brake shoe", Operator.And))).containsExactlyInAnyOrder("HON-BP-10001",
				"CAL-BP-20002", "BRI-BP-20003", "TOY-BP-40001", "CAL-BP-99999");
		assertThat(skus(match("name", "windshield wiper", Operator.And))).containsExactlyInAnyOrder("CAL-WB-50001",
				"BRI-WB-50002");
	}

	@Test
	void matchesTheStartOfAWordForTypeAhead() throws IOException {
		indexService.rebuild();

		assertThat(skus(Query.of(q -> q.match(m -> m.field("name.prefix").query("cera"))))).containsExactly(
				"CAL-BP-20002");
	}

	@Test
	void fitmentIsMatchedOneVehicleAtATime() throws IOException {
		indexService.rebuild();

		assertThat(skus(fits("Civic", 2015))).containsExactlyInAnyOrder("HON-BP-10001", "CAL-BP-20002",
				"BRI-BP-20003", "CAL-BR-30001", "CAL-BP-99999");
		assertThat(skus(fits("Accord", 2017))).containsExactly("HON-BP-10001");
		// The OEM pads fit a Civic and a 2017 vehicle, but not a 2017 Civic. A flat mapping
		// would mix the two vehicles and wrongly match.
		assertThat(skus(fits("Civic", 2017))).isEmpty();
	}

	@Test
	void rebuildingMovesTheAliasAndKeepsTheLastTwoIndices() throws IOException {
		IndexResult first = indexService.rebuild();
		IndexResult second = indexService.rebuild();
		IndexResult third = indexService.rebuild();

		assertThat(partIndex.currentIndex()).contains(third.index());
		Set<String> indices = client.indices().get(g -> g.index("parts-*")).indices().keySet();
		assertThat(indices).containsExactlyInAnyOrder(second.index(), third.index());
		assertThat(indices).doesNotContain(first.index());
	}

	@Test
	void anEmptyCatalogFailsAndLeavesTheLiveIndexAlone() throws IOException {
		IndexResult good = indexService.rebuild();
		catalog.clear();

		assertThatThrownBy(() -> indexService.rebuild()).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("catalog is empty");

		assertThat(partIndex.currentIndex()).contains(good.index());
		assertThat(client.indices().get(g -> g.index("parts-*")).indices().keySet()).containsExactly(good.index());
		assertThat(partIndex.count(PartIndex.ALIAS)).isEqualTo(8);
	}

	// ---- helpers

	private static Query match(String field, String text, Operator operator) {
		return Query.of(q -> q.match(m -> m.field(field).query(text).operator(operator)));
	}

	private static Query fits(String model, int year) {
		return Query.of(q -> q.nested(n -> n.path("fitment").query(inner -> inner.bool(b -> b
				.filter(f -> f.term(t -> t.field("fitment.model").value(model)))
				.filter(f -> f.term(t -> t.field("fitment.year").value(year)))))));
	}

	private List<String> skus(Query query) throws IOException {
		var response = client.search(s -> s.index(PartIndex.ALIAS).query(query).size(50), Map.class);
		return response.hits().hits().stream().map(hit -> (String) hit.source().get("sku_code")).toList();
	}

}
