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
import com.example.partsearch.elasticsearch.PartIndex;

import org.flywaydb.core.Flyway;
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

	@BeforeEach
	void catalog() throws IOException {
		Flyway.configure().dataSource(dataSource).locations("filesystem:../DataSources/Postgres/migrations").load()
				.migrate();
		deleteIndices();
		clearCatalog();

		long honda = brand("Honda OEM", "OEM");
		long calloway = brand("Calloway Parts", "AFTERMARKET");
		long brakes = category(null, "brakes", "Brakes");
		long pads = category(brakes, "brakes/brake-pads", "Brake Pads");
		long wipers = category(null, "wipers", "Wipers");
		long civic2015 = vehicle("Honda", "Civic", "FB", 2015, "1.8L I4");
		long accord2017 = vehicle("Honda", "Accord", "CR", 2017, "2.4L I4");

		long oem = sku("HON-BP-10001", "Honda OEM Brake Pads", honda, pads, "89.99", false, 1);
		long aftermarket = sku("CAL-BP-20002", "Calloway Parts Ceramic Brake Pads", calloway, pads, "59.99", false, 1);
		long wiper = sku("CAL-WB-30003", "Calloway Parts Wiper Blade", calloway, wipers, "12.50", true, 2);
		// The OEM pads fit a 2015 Civic and a 2017 Accord, but no 2017 Civic.
		fit(oem, civic2015);
		fit(oem, accord2017);
		fit(aftermarket, civic2015);
		assertThat(wiper).isPositive();
	}

	@AfterEach
	void cleanUp() throws IOException {
		deleteIndices();
		clearCatalog();
	}

	@Test
	void buildsTheIndexAndPointsTheAliasAtIt() {
		assertThat(indexService.isMissing()).isTrue();

		IndexResult result = indexService.rebuild();

		assertThat(result.documents()).isEqualTo(3);
		assertThat(partIndex.currentIndex()).contains(result.index());
		assertThat(indexService.isMissing()).isFalse();
		assertThat(partIndex.count(PartIndex.ALIAS)).isEqualTo(3);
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
				"CAL-BP-20002");
		// "brake shoe" is a synonym of "brake pad" in synonyms.txt.
		assertThat(skus(match("name", "brake shoe", Operator.And))).containsExactlyInAnyOrder("HON-BP-10001",
				"CAL-BP-20002");
		assertThat(skus(match("name", "windshield wiper", Operator.And))).containsExactly("CAL-WB-30003");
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

		assertThat(skus(fits("Civic", 2015))).containsExactlyInAnyOrder("HON-BP-10001", "CAL-BP-20002");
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
		clearCatalog();

		assertThatThrownBy(() -> indexService.rebuild()).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("catalog is empty");

		assertThat(partIndex.currentIndex()).contains(good.index());
		assertThat(client.indices().get(g -> g.index("parts-*")).indices().keySet()).containsExactly(good.index());
		assertThat(partIndex.count(PartIndex.ALIAS)).isEqualTo(3);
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

	private void deleteIndices() throws IOException {
		// Elasticsearch refuses wildcard deletes, so list the names first.
		var existing = client.indices().get(g -> g.index("parts-*").ignoreUnavailable(true).allowNoIndices(true));
		for (String name : existing.indices().keySet()) {
			client.indices().delete(d -> d.index(name));
		}
	}

	private void clearCatalog() {
		jdbc.execute("truncate fitment, inventory, sku, vehicle, category, brand_make, brand restart identity cascade");
	}

	private long brand(String name, String type) {
		return jdbc.queryForObject("insert into brand (name, type) values (?, ?) returning id", Long.class, name, type);
	}

	private long category(Long parent, String path, String name) {
		return jdbc.queryForObject(
				"insert into category (parent_id, path, name, depth, is_leaf) values (?, ?, ?, ?, ?) returning id",
				Long.class, parent, path, name, parent == null ? 1 : 2, parent != null);
	}

	private long vehicle(String make, String model, String generation, int year, String engine) {
		return jdbc.queryForObject(
				"insert into vehicle (make, model, generation, year, engine) values (?, ?, ?, ?, ?) returning id",
				Long.class, make, model, generation, year, engine);
	}

	private long sku(String code, String name, long brand, long category, String price, boolean universal, long group) {
		return jdbc.queryForObject("""
				insert into sku (sku_code, name, description, brand_id, category_id, price, universal, attributes,
				                 interchange_group_id)
				values (?, ?, ?, ?, ?, ?::numeric, ?, '{"position":"front"}'::jsonb, ?) returning id
				""", Long.class, code, name, name + ". Test part.", brand, category, price, universal, group);
	}

	private void fit(long sku, long vehicle) {
		jdbc.update("insert into fitment (sku_id, vehicle_id) values (?, ?)", sku, vehicle);
	}

}
