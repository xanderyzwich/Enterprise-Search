package com.example.partsearch.elasticsearch.search;

import com.example.partsearch.TestcontainersConfiguration;
import com.example.partsearch.elasticsearch.search.dto.PartSearchQuery;
import com.example.partsearch.elasticsearch.search.dto.PartSearchResult;
import com.example.partsearch.service.IndexService;
import com.example.partsearch.support.TestCatalog;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.sql.DataSource;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ranking, the vehicle filter and facets, against a real index. See {@link TestCatalog} for
 * the parts and their prices.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class PartSearcherTests {

	private static final PartSearchQuery.Vehicle CIVIC_2015 = new PartSearchQuery.Vehicle("Honda", "Civic", 2015, null);

	@Autowired
	private DataSource dataSource;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private ElasticsearchClient client;

	@Autowired
	private IndexService indexService;

	@Autowired
	private PartSearcher searcher;

	private TestCatalog catalog;

	private Map<Long, String> codeById;

	@BeforeEach
	void indexTheCatalog() throws IOException {
		catalog = new TestCatalog(jdbc, dataSource, client);
		catalog.reset();
		catalog.standardParts();
		codeById = jdbc.queryForList("select id, sku_code from sku").stream()
				.collect(Collectors.toMap(row -> ((Number) row.get("id")).longValue(), row -> (String) row.get("sku_code")));
		indexService.rebuild();
	}

	@AfterEach
	void cleanUp() throws IOException {
		catalog.deleteIndices();
		catalog.clear();
	}

	// ---- text

	@Test
	void anExactPartNumberFindsThatPartWhateverTheCase() {
		assertThat(codes(query("hon-bp-10001"))).containsExactly("HON-BP-10001");
		assertThat(codes(query("HON-BP-10001"))).containsExactly("HON-BP-10001");
	}

	@Test
	void theStartOfAPartNumberFindsItsParts() {
		assertThat(codes(query("hon-bp"))).containsExactly("HON-BP-10001");
		assertThat(codes(query("CAL-BP"))).containsExactlyInAnyOrder("CAL-BP-20002");
	}

	@Test
	void wordsInTheNameMatchWithPluralsAndSynonyms() {
		List<String> pads = codes(query("brake pads"));
		assertThat(pads).containsExactlyInAnyOrder("HON-BP-10001", "CAL-BP-20002", "BRI-BP-20003", "TOY-BP-40001");
		assertThat(codes(query("windshield wiper"))).containsExactlyInAnyOrder("CAL-WB-50001", "BRI-WB-50002");
	}

	@Test
	void anOldOrUnusualNameFindsThePartTheCatalogCallsByAnotherName() {
		List<String> pads = codes(query("brake pads"));
		assertThat(codes(query("brake lining"))).containsExactlyInAnyOrderElementsOf(pads);
		assertThat(codes(query("disc pads"))).containsExactlyInAnyOrderElementsOf(pads);
		assertThat(codes(query("brake disk"))).containsExactly("CAL-BR-30001");
		assertThat(codes(query("disc rotor"))).containsExactly("CAL-BR-30001");
		assertThat(codes(query("windscreen wipers"))).containsExactlyInAnyOrder("CAL-WB-50001", "BRI-WB-50002");
		assertThat(codes(query("wiper insert"))).containsExactlyInAnyOrder("CAL-WB-50001", "BRI-WB-50002");
	}

	@Test
	void theWordWindshieldAloneFindsTheWipers() {
		assertThat(codes(query("windshield"))).containsExactlyInAnyOrder("CAL-WB-50001", "BRI-WB-50002");
	}

	@Test
	void anAliasWorksOneWayOnly() {
		List<String> pads = codes(query("brake pads"));
		// An old timer asks for brake shoes, and the catalog sells pads for the car.
		assertThat(codes(query("brake shoe"))).containsExactlyInAnyOrderElementsOf(pads);
		// A search for pads does not need shoes (the test catalog has none, and the rule must not add them).
		assertThat(codes(query("brake pads"))).doesNotContain("CAL-WB-50001");
		// "wiper" does not mean "wiper blade": a wiper search still finds the blade by its own name.
		assertThat(codes(query("wiper"))).containsExactlyInAnyOrder("CAL-WB-50001", "BRI-WB-50002");
	}

	@Test
	void everyWordOfAShortQueryMustMatch() {
		// "brake pads" is one clause (the synonym file keeps the two words together), so
		// "ceramic brake pads" has two clauses and both must match: only the ceramic pads.
		assertThat(codes(query("ceramic brake pads"))).containsExactly("CAL-BP-20002");
	}

	@Test
	void whenNoPartHasEveryWordTheSearchTriesAgainWithOneWordLess() {
		// No rotor is ceramic and no pad is a rotor, so nothing has both words. The second try finds
		// the parts with one of them. A search that finds a full match never gets here (see above).
		assertThat(codes(query("ceramic rotor"))).containsExactlyInAnyOrder("CAL-BR-30001", "CAL-BP-20002");
		assertThat(codes(query("zzzz qqqq"))).isEmpty();
		assertThat(codes(query("ceramic"))).containsExactly("CAL-BP-20002");
	}

	@Test
	void whenTwoWordsAreInNoPartTheProductAloneIsSearched() {
		// "zzz" and "qqq" are in no part, so even one word allowed to miss finds nothing. The last word
		// is the product: look for it alone. Two words (the retry above) never get here.
		assertThat(codes(query("zzz qqq rotor"))).containsExactly("CAL-BR-30001");
		assertThat(codes(query("zzz qqq xyzzy"))).isEmpty();
		assertThat(codes(query("zzz rotor"))).containsExactly("CAL-BR-30001");
	}

	@Test
	void aSearchThatMatchesAsTypedIsNotMarkedAsRelaxed() {
		assertThat(searcher.search(query("ceramic brake pads")).relaxation()).isNull();
		assertThat(searcher.search(query("ceramic")).relaxation()).isNull();
		assertThat(searcher.search(query(null)).relaxation()).isNull();
	}

	@Test
	void aRetryWithOneWordLessIsMarkedWithTheTypedText() {
		PartSearchResult.Relaxation relaxation = searcher.search(query("ceramic rotor")).relaxation();
		assertThat(relaxation.kind()).isEqualTo(PartSearchResult.Relaxation.Kind.ONE_WORD_MAY_MISS);
		assertThat(relaxation.searchedText()).isEqualTo("ceramic rotor");
	}

	@Test
	void aSearchForTheProductAloneIsMarkedWithThatWord() {
		PartSearchResult.Relaxation relaxation = searcher.search(query("zzz qqq rotor")).relaxation();
		assertThat(relaxation.kind()).isEqualTo(PartSearchResult.Relaxation.Kind.PRODUCT_WORD_ONLY);
		assertThat(relaxation.searchedText()).isEqualTo("rotor");
	}

	@Test
	void aSearchThatFindsNothingEvenAfterTheRetriesIsNotMarked() {
		// There is nothing to explain: the page says that no part was found.
		assertThat(searcher.search(query("zzzz qqqq")).relaxation()).isNull();
		assertThat(searcher.search(query("zzz qqq xyzzy")).relaxation()).isNull();
	}

	@Test
	void aBrandNameInTheTextNarrowsTheResults() {
		assertThat(codes(query("calloway brake"))).containsExactlyInAnyOrder("CAL-BP-20002", "CAL-BR-30001");
	}

	@Test
	void discontinuedPartsAreNeverReturned() {
		assertThat(codes(query("old brake pads"))).doesNotContain("CAL-BP-99999");
		assertThat(codes(query(null))).doesNotContain("CAL-BP-99999").hasSize(7);
	}

	@Test
	void matchesAreHighlighted() {
		PartSearchResult result = searcher.search(query("ceramic"));
		assertThat(result.hits()).hasSize(1);
		assertThat(result.hits().get(0).nameHighlight()).contains("<mark>Ceramic</mark>");
	}

	@Test
	void noMatchGivesAnEmptyPageWithFacets() {
		PartSearchResult result = searcher.search(query("zzzzqq"));
		assertThat(result.total()).isZero();
		assertThat(result.hits()).isEmpty();
		assertThat(result.facets()).containsKeys("category", "brand", "brand_type", "price");
	}

	@Test
	void highlightsEscapeHtmlInThePartText() {
		long brand = jdbc.queryForObject("select id from brand limit 1", Long.class);
		long category = jdbc.queryForObject("select id from category where is_leaf limit 1", Long.class);
		catalog.sku("EVL-1", "Evil <img src=x onerror=alert(1)> Spark Plug", brand, category, "5.00", true, 99);
		indexService.rebuild();

		PartSearchResult result = searcher.search(query("evil spark"));

		assertThat(result.hits()).hasSize(1);
		String highlight = result.hits().get(0).nameHighlight();
		assertThat(highlight).contains("<mark>Evil</mark>").contains("&lt;img").doesNotContain("<img");
	}

	// ---- vehicle

	@Test
	void aVehicleKeepsPartsThatFitItAndUniversalParts() {
		PartSearchResult result = searcher.search(withVehicle(null, CIVIC_2015));
		assertThat(codes(result)).containsExactlyInAnyOrder("HON-BP-10001", "CAL-BP-20002", "BRI-BP-20003",
				"CAL-BR-30001", "CAL-WB-50001", "BRI-WB-50002");
		// Not the Camry pads, and not the discontinued pads that also fit.
		assertThat(codes(result)).doesNotContain("TOY-BP-40001", "CAL-BP-99999");
	}

	@Test
	void aVehicleAndTextTogether() {
		assertThat(codes(searcher.search(withVehicle("brake pads", CIVIC_2015)))).containsExactlyInAnyOrder(
				"HON-BP-10001", "CAL-BP-20002", "BRI-BP-20003");
	}

	@Test
	void theVehicleFieldsMustMatchTheSameVehicle() {
		// The Honda pads fit a 2015 Civic and a 2017 Accord. No Civic from 2017 exists.
		PartSearchQuery.Vehicle civic2017 = new PartSearchQuery.Vehicle("Honda", "Civic", 2017, null);
		assertThat(codes(searcher.search(withVehicle("brake pads", civic2017)))).isEmpty();
		PartSearchQuery.Vehicle accord2017 = new PartSearchQuery.Vehicle("Honda", "Accord", 2017, null);
		assertThat(codes(searcher.search(withVehicle("brake pads", accord2017)))).containsExactly("HON-BP-10001");
	}

	@Test
	void aVehicleWithOnlyAMakeMatchesEveryModelOfIt() {
		PartSearchQuery.Vehicle honda = new PartSearchQuery.Vehicle("Honda", null, null, null);
		assertThat(codes(searcher.search(withVehicle("brake pads", honda)))).containsExactlyInAnyOrder("HON-BP-10001",
				"CAL-BP-20002", "BRI-BP-20003");
	}

	@Test
	void theEngineNarrowsTheVehicle() {
		PartSearchQuery.Vehicle wrongEngine = new PartSearchQuery.Vehicle("Honda", "Civic", 2015, "2.0L I4");
		assertThat(codes(searcher.search(withVehicle("brake pads", wrongEngine)))).isEmpty();
		PartSearchQuery.Vehicle rightEngine = new PartSearchQuery.Vehicle("Honda", "Civic", 2015, "1.8L I4");
		assertThat(codes(searcher.search(withVehicle("brake pads", rightEngine)))).hasSize(3);
	}

	// ---- filters and facets

	@Test
	void aBrandFilterKeepsOnlyThatBrand() {
		PartSearchResult result = searcher.search(filters(CIVIC_2015, List.of(), List.of("Calloway Parts"), List.of()));
		assertThat(codes(result)).containsExactlyInAnyOrder("CAL-BP-20002", "CAL-BR-30001", "CAL-WB-50001");
	}

	@Test
	void aFacetStillCountsTheValuesItsOwnFilterHides() {
		PartSearchResult result = searcher.search(filters(CIVIC_2015, List.of(), List.of("Calloway Parts"), List.of()));

		// The hit list is only Calloway, but the brand facet still shows the other brands, so a
		// shopper can add a second brand.
		assertThat(counts(result, "brand")).containsEntry("Calloway Parts", 3L).containsEntry("Brightwater Auto", 2L)
				.containsEntry("Honda OEM", 1L);
		// The other facets are counted inside the brand filter.
		assertThat(counts(result, "category")).containsEntry("Brake Pads", 1L).containsEntry("Brake Rotors", 1L)
				.containsEntry("Wiper Blades", 1L);
	}

	@Test
	void severalValuesOfOneFacetAreOrTogether() {
		PartSearchResult result = searcher.search(
				filters(CIVIC_2015, List.of(), List.of("Calloway Parts", "Honda OEM"), List.of()));
		assertThat(codes(result)).containsExactlyInAnyOrder("CAL-BP-20002", "CAL-BR-30001", "CAL-WB-50001",
				"HON-BP-10001");
	}

	@Test
	void differentFiltersAreAndedTogether() {
		PartSearchResult result = searcher.search(
				filters(CIVIC_2015, List.of("Brake Pads"), List.of("Calloway Parts"), List.of()));
		assertThat(codes(result)).containsExactly("CAL-BP-20002");
	}

	@Test
	void aBrandTypeFilterSeparatesOemFromAftermarket() {
		PartSearchResult oem = searcher.search(filters(null, List.of(), List.of(), List.of("OEM")));
		assertThat(codes(oem)).containsExactlyInAnyOrder("HON-BP-10001", "TOY-BP-40001");
		PartSearchResult aftermarket = searcher.search(filters(null, List.of(), List.of(), List.of("AFTERMARKET")));
		assertThat(aftermarket.total()).isEqualTo(5);
		assertThat(counts(aftermarket, "brand_type")).containsEntry("OEM", 2L).containsEntry("AFTERMARKET", 5L);
	}

	@Test
	void aPriceRangeFiltersAndThePriceFacetCountsTheWholeSet() {
		PartSearchQuery priced = new PartSearchQuery("brake pads", null, List.of(), List.of(), List.of(),
				new BigDecimal("50"), new BigDecimal("90"), PartSearchQuery.Sort.RELEVANCE, 0, 24);
		PartSearchResult result = searcher.search(priced);

		assertThat(codes(result)).containsExactlyInAnyOrder("HON-BP-10001", "CAL-BP-20002");
		// Buckets ignore the price filter itself: 44.50 is under 50, 95.00 is over 90.
		assertThat(counts(result, "price")).containsEntry("under-25", 0L).containsEntry("25-50", 1L)
				.containsEntry("50-100", 3L);
	}

	@Test
	void theFacetsOfAVehicleSearchCountOnlyWhatFits() {
		PartSearchResult result = searcher.search(withVehicle(null, CIVIC_2015));
		assertThat(counts(result, "category")).containsEntry("Brake Pads", 3L).containsEntry("Brake Rotors", 1L)
				.containsEntry("Wiper Blades", 2L);
	}

	// ---- sort and paging

	@Test
	void sortsByPriceBothWays() {
		assertThat(codes(searcher.search(sorted(PartSearchQuery.Sort.PRICE_ASC)))).containsExactly("BRI-WB-50002",
				"CAL-WB-50001", "BRI-BP-20003", "CAL-BP-20002", "HON-BP-10001", "CAL-BR-30001");
		assertThat(codes(searcher.search(sorted(PartSearchQuery.Sort.PRICE_DESC)))).containsExactly("CAL-BR-30001",
				"HON-BP-10001", "CAL-BP-20002", "BRI-BP-20003", "CAL-WB-50001", "BRI-WB-50002");
	}

	@Test
	void pagesDoNotOverlapAndTheTotalIsTheWholeSet() {
		PartSearchResult first = searcher.search(page(0, 3));
		PartSearchResult second = searcher.search(page(3, 3));
		PartSearchResult third = searcher.search(page(6, 3));

		assertThat(first.total()).isEqualTo(7);
		assertThat(first.hits()).hasSize(3);
		assertThat(second.hits()).hasSize(3);
		assertThat(third.hits()).hasSize(1);
		assertThat(codes(first)).doesNotContainAnyElementsOf(codes(second));
		assertThat(codes(second)).doesNotContainAnyElementsOf(codes(third));
	}

	@Test
	void theOrderIsTheSameOnEveryCall() {
		assertThat(codes(searcher.search(query(null)))).isEqualTo(codes(searcher.search(query(null))));
	}

	@Test
	void theDebugJsonShowsTheQueryAndThePostFilter() {
		String json = searcher.search(filters(CIVIC_2015, List.of(), List.of("Calloway Parts"), List.of()))
				.requestJson();
		assertThat(json).contains("post_filter").contains("fitment").contains("Calloway Parts");
	}

	// ---- helpers

	private static PartSearchQuery query(String text) {
		return new PartSearchQuery(text, null, List.of(), List.of(), List.of(), null, null,
				PartSearchQuery.Sort.RELEVANCE, 0, 24);
	}

	private static PartSearchQuery withVehicle(String text, PartSearchQuery.Vehicle vehicle) {
		return new PartSearchQuery(text, vehicle, List.of(), List.of(), List.of(), null, null,
				PartSearchQuery.Sort.RELEVANCE, 0, 24);
	}

	private static PartSearchQuery filters(PartSearchQuery.Vehicle vehicle, List<String> categories,
			List<String> brands, List<String> brandTypes) {
		return new PartSearchQuery(null, vehicle, categories, brands, brandTypes, null, null,
				PartSearchQuery.Sort.RELEVANCE, 0, 24);
	}

	private static PartSearchQuery sorted(PartSearchQuery.Sort sort) {
		return new PartSearchQuery(null, CIVIC_2015, List.of(), List.of(), List.of(), null, null, sort, 0, 24);
	}

	private static PartSearchQuery page(int from, int size) {
		return new PartSearchQuery(null, null, List.of(), List.of(), List.of(), null, null,
				PartSearchQuery.Sort.PRICE_ASC, from, size);
	}

	private List<String> codes(PartSearchQuery query) {
		return codes(searcher.search(query));
	}

	private List<String> codes(PartSearchResult result) {
		return result.hits().stream().map(hit -> codeById.get(hit.id())).toList();
	}

	private static Map<String, Long> counts(PartSearchResult result, String facet) {
		return result.facets().get(facet).stream()
				.collect(Collectors.toMap(PartSearchResult.Bucket::value, PartSearchResult.Bucket::count));
	}

}
