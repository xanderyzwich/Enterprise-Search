package com.example.partsearch.controller;

import com.example.partsearch.TestcontainersConfiguration;
import com.example.partsearch.service.IndexService;
import com.example.partsearch.support.TestCatalog;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import javax.sql.DataSource;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The HTTP contract: paths, parameters, JSON shape and error responses. The frontend proxy
 * removes {@code /api}, so these paths have no prefix.
 */
@ExtendWith(OutputCaptureExtension.class)
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
class SearchEndpointTests {

	private final HttpClient http = HttpClient.newHttpClient();

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private DataSource dataSource;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private ElasticsearchClient client;

	@Autowired
	private IndexService indexService;

	private TestCatalog catalog;

	@BeforeEach
	void indexTheCatalog() throws IOException {
		catalog = new TestCatalog(jdbc, dataSource, client);
		catalog.reset();
		catalog.standardParts();
		indexService.rebuild();
	}

	@AfterEach
	void cleanUp() throws IOException {
		catalog.deleteIndices();
		catalog.clear();
	}

	@Test
	void searchReturnsItemsFacetsAndPaging() throws Exception {
		Response response = get("/search?q=brake+pads&make=Honda&model=Civic&year=2015");

		assertThat(response.status()).isEqualTo(200);
		assertThat(response.contentType()).startsWith("application/json");
		assertThat(json(response, "$.total", Integer.class)).isEqualTo(3);
		assertThat(json(response, "$.page", Integer.class)).isEqualTo(1);
		assertThat(json(response, "$.pageSize", Integer.class)).isEqualTo(24);
		List<String> codes = json(response, "$.items[*].skuCode", List.class);
		assertThat(codes).containsExactlyInAnyOrder("HON-BP-10001", "CAL-BP-20002", "BRI-BP-20003");
		assertThat(json(response, "$.facets[*].name", List.class)).containsExactly("category", "brand", "brand_type",
				"price");
	}

	@Test
	void anItemHasTheFieldsTheScreenNeeds() throws Exception {
		Response response = get("/search?q=ceramic");

		assertThat(json(response, "$.items[0].skuCode", String.class)).isEqualTo("CAL-BP-20002");
		assertThat(json(response, "$.items[0].brand", String.class)).isEqualTo("Calloway Parts");
		assertThat(json(response, "$.items[0].brandType", String.class)).isEqualTo("AFTERMARKET");
		assertThat(json(response, "$.items[0].category", String.class)).isEqualTo("Brake Pads");
		assertThat(json(response, "$.items[0].price", Double.class)).isEqualTo(59.99);
		assertThat(json(response, "$.items[0].onHand", Integer.class)).isEqualTo(8);
		assertThat(json(response, "$.items[0].inStock", Boolean.class)).isTrue();
		assertThat(json(response, "$.items[0].universal", Boolean.class)).isFalse();
		assertThat(json(response, "$.items[0].highlightedName", String.class)).contains("<mark>");
	}

	@Test
	void aUniversalPartSaysSo() throws Exception {
		Response response = get("/search?q=wiper+blade&make=Honda&model=Civic&year=2015");
		assertThat(json(response, "$.items[*].universal", List.class)).containsOnly(true);
	}

	@Test
	void anOutOfStockPartIsMarkedNotInStock() throws Exception {
		Response response = get("/search?q=hon-bp-10001");
		assertThat(json(response, "$.items[0].onHand", Integer.class)).isZero();
		assertThat(json(response, "$.items[0].inStock", Boolean.class)).isFalse();
	}

	@Test
	void filtersCanRepeat() throws Exception {
		Response response = get("/search?brand=Calloway+Parts&brand=Honda+OEM&category=Brake+Pads");
		assertThat(json(response, "$.items[*].skuCode", List.class)).containsExactlyInAnyOrder("CAL-BP-20002",
				"HON-BP-10001");
	}

	@Test
	void sortsAndPages() throws Exception {
		Response response = get("/search?sort=price-desc&pageSize=2&page=2");
		assertThat(json(response, "$.total", Integer.class)).isEqualTo(7);
		assertThat(json(response, "$.items.length()", Integer.class)).isEqualTo(2);
		assertThat(json(response, "$.page", Integer.class)).isEqualTo(2);
	}

	@Test
	void debugIsOffUnlessAskedFor() throws Exception {
		assertThat(get("/search?q=pads").body()).doesNotContain("elasticsearchRequest");
		Response debug = get("/search?q=pads&debug=true");
		assertThat(json(debug, "$.debug.elasticsearchRequest", String.class)).contains("post_filter");
	}

	@Test
	void aLooserSearchIsReportedAndASearchAsTypedIsNot() throws Exception {
		assertThat(get("/search?q=brake+pads").body()).doesNotContain("relaxation");

		Response oneWord = get("/search?q=ceramic+rotor");
		assertThat(json(oneWord, "$.relaxation.kind", String.class)).isEqualTo("ONE_WORD_MAY_MISS");
		assertThat(json(oneWord, "$.relaxation.searchedText", String.class)).isEqualTo("ceramic rotor");

		Response product = get("/search?q=zzz+qqq+rotor");
		assertThat(json(product, "$.relaxation.kind", String.class)).isEqualTo("PRODUCT_WORD_ONLY");
		assertThat(json(product, "$.relaxation.searchedText", String.class)).isEqualTo("rotor");

		// Nothing found even by the retries: the page says so, with no notice.
		Response nothing = get("/search?q=zzzz+qqqq");
		assertThat(json(nothing, "$.total", Integer.class)).isZero();
		assertThat(nothing.body()).doesNotContain("relaxation");
	}

	@Test
	void badInputGivesProblemDetailsWithStatus400() throws Exception {
		for (String bad : List.of("/search?page=0", "/search?pageSize=500", "/search?sort=name",
				"/search?brandType=used", "/search?q=" + "x".repeat(201), "/search?minPrice=50&maxPrice=10", "/search?year=1850&make=Honda")) {
			Response response = get(bad);
			assertThat(response.status()).as(bad).isEqualTo(400);
			assertThat(response.contentType()).as(bad).contains("application/problem+json");
			assertThat(json(response, "$.detail", String.class)).as(bad).isNotBlank();
		}
	}

	@Test
	void aNonNumberWhereANumberIsExpectedIs400() throws Exception {
		assertThat(get("/search?page=abc").status()).isEqualTo(400);
		assertThat(get("/search?year=nineteen").status()).isEqualTo(400);
	}

	@Test
	void warehouseCheckGivesTheWarehouseCount() throws Exception {
		Response response = get("/sku/warehouse-check/CAL-BP-20002");

		assertThat(response.status()).isEqualTo(200);
		assertThat(json(response, "$.skuCode", String.class)).isEqualTo("CAL-BP-20002");
		assertThat(json(response, "$.warehouse", Integer.class)).isEqualTo(40);
	}

	@Test
	void warehouseCheckOfAnUnknownPartIs404() throws Exception {
		Response response = get("/sku/warehouse-check/NOPE-1");
		assertThat(response.status()).isEqualTo(404);
		assertThat(json(response, "$.detail", String.class)).contains("NOPE-1");
	}

	@Test
	void theOldStyleWarehousePathDoesNotExist() throws Exception {
		assertThat(get("/skus/CAL-BP-20002/warehouse").status()).isEqualTo(404);
	}

	@Test
	void searchIs503WithRetryInfoWhenThereIsNoIndex(CapturedOutput output) throws Exception {
		catalog.deleteIndices();

		Response response = get("/search?q=pads");

		assertThat(response.status()).isEqualTo(503);
		assertThat(response.contentType()).contains("application/problem+json");
		assertThat(response.retryAfter()).isEqualTo("5");
		assertThat(json(response, "$.code", String.class)).isEqualTo("search-unavailable");
		assertThat(json(response, "$.retryable", Boolean.class)).isTrue();
		assertThat(json(response, "$.type", String.class)).isEqualTo("urn:partsearch:problem:search-unavailable");
		assertThat(json(response, "$.status", Integer.class)).isEqualTo(503);
		// The answer does not leak internals; the log has them.
		assertThat(response.body()).doesNotContain("Elasticsearch").doesNotContain("index_not_found");
		assertThat(output.getOut()).contains("search-unavailable for GET /search?q=pads");
	}

	@Test
	void theWarehouseCheckStillWorksWhenSearchIsDown() throws Exception {
		catalog.deleteIndices();
		assertThat(get("/search?q=pads").status()).isEqualTo(503);
		assertThat(get("/sku/warehouse-check/CAL-BP-20002").status()).isEqualTo(200);
	}

	@Test
	void searchWorksAgainAfterTheIndexIsBuilt() throws Exception {
		catalog.deleteIndices();
		assertThat(get("/search?q=pads").status()).isEqualTo(503);
		indexService.rebuild();
		assertThat(get("/search?q=pads").status()).isEqualTo(200);
	}

	// ---- helpers

	private record Response(int status, String contentType, String retryAfter, String body) {
	}

	private Response get(String path) throws IOException, InterruptedException {
		HttpResponse<String> response = http.send(
				HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
				HttpResponse.BodyHandlers.ofString());
		return new Response(response.statusCode(), response.headers().firstValue("content-type").orElse(""),
				response.headers().firstValue("retry-after").orElse(null), response.body());
	}

	private static <T> T json(Response response, String path, Class<T> type) {
		return JsonPath.parse(response.body()).read(path, type);
	}

}
