package com.example.partsearch.service;

import com.example.partsearch.TestcontainersConfiguration;
import com.example.partsearch.service.dto.SearchCriteria;
import com.example.partsearch.service.dto.SearchPage;
import com.example.partsearch.service.dto.WarehouseStock;
import com.example.partsearch.service.exception.SkuNotFoundException;
import com.example.partsearch.support.TestCatalog;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import javax.sql.DataSource;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The index ranks; Postgres supplies the live price and stock. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class SearchServiceTests {

	@Autowired
	private DataSource dataSource;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private ElasticsearchClient client;

	@Autowired
	private IndexService indexService;

	@Autowired
	private SearchService search;

	@Autowired
	private InventoryService inventory;

	@Autowired
	private MeterRegistry meters;

	private TestCatalog catalog;

	private TestCatalog.Parts parts;

	@BeforeEach
	void indexTheCatalog() throws IOException {
		catalog = new TestCatalog(jdbc, dataSource, client);
		catalog.reset();
		parts = catalog.standardParts();
		indexService.rebuild();
	}

	@AfterEach
	void cleanUp() throws IOException {
		catalog.deleteIndices();
		catalog.clear();
	}

	private static SearchCriteria text(String text) {
		return new SearchCriteria(text, null, null, null, null, null, null, null, 1, 24);
	}

	@Test
	void itemsCarryThePartStockAndInterchangeGroup() {
		SearchPage page = search.search(text("ceramic"), false);

		assertThat(page.total()).isEqualTo(1);
		SearchPage.Item item = page.items().get(0);
		assertThat(item.skuCode()).isEqualTo("CAL-BP-20002");
		assertThat(item.brand()).isEqualTo("Calloway Parts");
		assertThat(item.brandIsOem()).isFalse();
		assertThat(item.category()).isEqualTo("Brake Pads");
		assertThat(item.price()).isEqualByComparingTo("59.99");
		assertThat(item.onHand()).isEqualTo(8);
		assertThat(item.interchangeGroupId()).isEqualTo(1);
		assertThat(item.universal()).isFalse();
		assertThat(item.highlightedName()).contains("<mark>");
	}

	@Test
	void aNameWithNoHighlightIsEscapedLikeAHighlightedOne() {
		// A search with only filters has no text to highlight, so the service supplies the name itself.
		jdbc.update("update sku set name = ? where id = ?", "Pads <img src=x onerror=alert(1)> & \"Co\" it's", parts.callowayPads());
		SearchCriteria filterOnly = new SearchCriteria(null, null, List.of("Brake Pads"), null, null, null, null, null, 1, 24);

		SearchPage.Item item = search.search(filterOnly, false).items().stream()
				.filter(i -> i.skuCode().equals("CAL-BP-20002")).findFirst().orElseThrow();

		assertThat(item.highlightedName())
				.isEqualTo("Pads &lt;img src=x onerror=alert(1)&gt; &amp; &quot;Co&quot; it&#39;s")
				.doesNotContain("<");
	}

	@Test
	void priceAndStockAreReadLiveNotFromTheIndex() {
		catalog.setPrice(parts.callowayPads(), "49.95");
		jdbc.update("update inventory set on_hand = 1 where sku_id = ?", parts.callowayPads());

		SearchPage.Item item = search.search(text("ceramic brake pads"), false).items().get(0);

		// The index was built before these changes and still holds the old price.
		assertThat(item.price()).isEqualByComparingTo("49.95");
		assertThat(item.onHand()).isEqualTo(1);
	}

	@Test
	void aPartWithNoStockRowShowsZero() {
		jdbc.update("delete from inventory where sku_id = ?", parts.callowayPads());
		assertThat(search.search(text("ceramic brake pads"), false).items().get(0).onHand()).isZero();
	}

	@Test
	void aHitThatIsGoneFromPostgresIsSkippedAndCounted() {
		double before = meters.counter("search.stale.hits").count();
		catalog.deleteSku(parts.callowayPads());

		SearchPage page = search.search(text("brake pads"), false);

		assertThat(page.items()).extracting(SearchPage.Item::skuCode)
				.containsExactlyInAnyOrder("HON-BP-10001", "BRI-BP-20003", "TOY-BP-40001");
		assertThat(meters.counter("search.stale.hits").count()).isEqualTo(before + 1);
	}

	@Test
	void keepsTheOrderOfTheIndex() {
		SearchCriteria cheapestFirst = new SearchCriteria(null, null, null, null, null, null, null, "price-asc", 1, 24);
		assertThat(search.search(cheapestFirst, false).items()).extracting(SearchPage.Item::price)
				.isSortedAccordingTo(BigDecimal::compareTo);
	}

	@Test
	void aVehicleSearchReturnsFittingAndUniversalParts() {
		SearchCriteria civic = new SearchCriteria(null, new SearchCriteria.Vehicle("Honda", "Civic", 2015, null),
				null, null, null, null, null, null, 1, 24);

		SearchPage page = search.search(civic, false);

		assertThat(page.total()).isEqualTo(6);
		assertThat(page.items()).extracting(SearchPage.Item::skuCode).contains("CAL-WB-50001", "BRI-WB-50002")
				.doesNotContain("TOY-BP-40001");
	}

	@Test
	void universalPartsAreMarkedUniversal() {
		SearchPage page = search.search(text("wiper blade"), false);
		assertThat(page.items()).hasSize(2).allSatisfy(item -> assertThat(item.universal()).isTrue());
	}

	@Test
	void facetsComeBackInAFixedOrder() {
		assertThat(search.search(text(null), false).facets()).extracting(SearchPage.Facet::name)
				.containsExactly("category", "brand", "brand_type", "price");
	}

	@Test
	void pagingReturnsTheRequestedPage() {
		SearchCriteria second = new SearchCriteria(null, null, null, null, null, null, null, "price-asc", 2, 3);
		SearchPage page = search.search(second, false);
		assertThat(page.page()).isEqualTo(2);
		assertThat(page.pageSize()).isEqualTo(3);
		assertThat(page.total()).isEqualTo(7);
		assertThat(page.items()).hasSize(3);
	}

	@Test
	void debugDetailsAreOnlyReturnedWhenAsked() {
		assertThat(search.search(text("pads"), false).debug()).isNull();
		SearchPage.Debug debug = search.search(text("pads"), true).debug();
		assertThat(debug).isNotNull();
		assertThat(debug.elasticsearchRequest()).contains("post_filter");
	}

	@Test
	void countsSearchesAndZeroResultSearches() {
		double zeroBefore = meters.counter("search.zero.results").count();
		long timedBefore = meters.timer("search.requests").count();

		search.search(text("zzzzqq"), false);
		search.search(text("pads"), false);

		assertThat(meters.counter("search.zero.results").count()).isEqualTo(zeroBefore + 1);
		assertThat(meters.timer("search.requests").count()).isEqualTo(timedBefore + 2);
	}

	@Test
	void warehouseCheckReadsTheWarehouseCount() {
		WarehouseStock stock = inventory.warehouseCheck("CAL-BP-20002");
		assertThat(stock.warehouse()).isEqualTo(40);
		assertThat(stock.name()).isEqualTo("Calloway Parts Ceramic Brake Pads");
	}

	@Test
	void warehouseCheckOfAnUnknownPartFails() {
		assertThatThrownBy(() -> inventory.warehouseCheck("NOPE-1")).isInstanceOf(SkuNotFoundException.class)
				.hasMessageContaining("NOPE-1");
	}

	@Test
	void stockForManyPartsIsOneMapAndMissingPartsAreAbsent() {
		assertThat(inventory.onHand(List.of(parts.callowayPads(), parts.callowayWiper(), 9999L)))
				.containsEntry(parts.callowayPads(), 8).containsEntry(parts.callowayWiper(), 20)
				.doesNotContainKey(9999L);
	}

}
