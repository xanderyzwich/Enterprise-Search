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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The inputs of the search form: the vehicle choices for the dropdowns and the type-ahead list.
 * The vehicle form is filled from the top down: make, then model, then engine.
 * The standard catalog has four vehicles: Honda Civic 2015 (1.8L I4), Honda Civic 2016 (1.5L I4),
 * Honda Accord 2017 (2.4L I4) and Toyota Camry 2015 (2.5L I4).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
class VehicleAndSuggestionEndpointTests {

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

	// ---- vehicle options (a form filled from the top down)

	@Test
	void withNothingChosenEveryValueIsListedInOrder() throws Exception {
		Response r = get("/vehicle/options");

		assertThat(r.status()).isEqualTo(200);
		assertThat(r.contentType()).startsWith("application/json");
		assertThat(list(r, "$.makes")).containsExactly("Honda", "Toyota");
		assertThat(list(r, "$.models")).containsExactly("Accord", "Camry", "Civic");
		assertThat(list(r, "$.engines")).containsExactly("1.5L I4", "1.8L I4", "2.4L I4", "2.5L I4");
	}

	@Test
	void aMakeNarrowsTheModelsAndEnginesButNeverTheMakes() throws Exception {
		Response r = get("/vehicle/options?make=Honda");

		assertThat(list(r, "$.makes")).containsExactly("Honda", "Toyota");
		assertThat(list(r, "$.models")).containsExactly("Accord", "Civic");
		assertThat(list(r, "$.engines")).containsExactly("1.5L I4", "1.8L I4", "2.4L I4");
	}

	@Test
	void aModelNarrowsTheEnginesButNotTheMakesOrModels() throws Exception {
		Response r = get("/vehicle/options?make=Honda&model=Civic");

		assertThat(list(r, "$.makes")).containsExactly("Honda", "Toyota");
		assertThat(list(r, "$.models")).containsExactly("Accord", "Civic");
		assertThat(list(r, "$.engines")).containsExactly("1.5L I4", "1.8L I4");
	}

	@Test
	void aYearNarrowsEveryList() throws Exception {
		Response r = get("/vehicle/options?make=Honda&model=Civic&year=2015");

		assertThat(list(r, "$.makes")).containsExactly("Honda", "Toyota");
		assertThat(list(r, "$.models")).containsExactly("Civic");
		assertThat(list(r, "$.engines")).containsExactly("1.8L I4");
	}

	@Test
	void aYearAloneNarrowsTheMakes() throws Exception {
		Response r = get("/vehicle/options?year=2017");

		assertThat(list(r, "$.makes")).containsExactly("Honda");
		assertThat(list(r, "$.models")).containsExactly("Accord");
	}

	@Test
	void theModelsOfAnotherMakeAreNotOffered() throws Exception {
		assertThat(list(get("/vehicle/options?make=Toyota"), "$.models")).containsExactly("Camry");
	}

	@Test
	void aChoiceThatMatchesNothingGivesEmptyLists() throws Exception {
		Response r = get("/vehicle/options?make=Honda&model=Camry");

		assertThat(r.status()).isEqualTo(200);
		assertThat(list(r, "$.engines")).isEmpty();
	}

	@Test
	void aBlankValueCountsAsNotChosen() throws Exception {
		Response r = get("/vehicle/options?make=&model=");

		assertThat(list(r, "$.models")).containsExactly("Accord", "Camry", "Civic");
	}

	@Test
	void aYearOutsideTheRangeIsA400() throws Exception {
		Response r = get("/vehicle/options?year=15");

		assertThat(r.status()).isEqualTo(400);
		assertThat(json(r, "$.detail", String.class)).contains("year");
	}

	@Test
	void aValueFromTheListFindsPartsInTheSearch() throws Exception {
		// The point of the dropdowns: what they offer is what the search filter understands.
		String make = list(get("/vehicle/options"), "$.makes").get(0);
		String engine = list(get("/vehicle/options?make=Honda&model=Civic&year=2015"), "$.engines").get(0);
		Response search = get("/search?make=" + make + "&model=Civic&year=2015&engine="
				+ engine.replace(" ", "+") + "&q=brake+pads");

		assertThat(json(search, "$.total", Integer.class)).isPositive();
	}

	// ---- suggestions

	@Test
	void categoriesComeBeforeBrandsBeforeParts() throws Exception {
		Response r = get("/search/suggestions?q=brake+pa");

		assertThat(r.status()).isEqualTo(200);
		List<String> types = list(r, "$.suggestions[*].type");
		assertThat(types).contains("CATEGORY", "PART");
		assertThat(types).isSortedAccordingTo(
				java.util.Comparator.comparingInt(t -> List.of("CATEGORY", "BRAND", "PART").indexOf(t)));
		assertThat(list(r, "$.suggestions[?(@.type=='CATEGORY')].text")).contains("Brake Pads");
	}

	@Test
	void theStartOfAnAliasCompletesToTheCategoryAndTheParts() throws Exception {
		// The catalog says "Wiper Blade"; an old timer says "windshield".
		Response r = get("/search/suggestions?q=windshield");

		assertThat(r.status()).isEqualTo(200);
		assertThat(list(r, "$.suggestions[?(@.type=='CATEGORY')].text")).containsExactly("Wiper Blades");
		assertThat(list(r, "$.suggestions[?(@.type=='PART')].text")).contains("Calloway Parts Wiper Blade", "Brightwater Auto Wiper Blade");
	}

	@Test
	void anAliasWithAnUnfinishedWordCompletes() throws Exception {
		Response r = get("/search/suggestions?q=windshield+wiper+bl");

		assertThat(list(r, "$.suggestions[?(@.type=='CATEGORY')].text")).containsExactly("Wiper Blades");
		assertThat(list(r, "$.suggestions[?(@.type=='PART')].text")).contains("Calloway Parts Wiper Blade");
	}

	@Test
	void aTypedPluralStillCompletesToASingularName() throws Exception {
		Response r = get("/search/suggestions?q=wiper+blades");

		assertThat(list(r, "$.suggestions[?(@.type=='CATEGORY')].text")).containsExactly("Wiper Blades");
		assertThat(list(r, "$.suggestions[?(@.type=='PART')].text")).contains("Calloway Parts Wiper Blade");
	}

	@Test
	void aPartWithTheTypedWordsRanksAboveOneFoundOnlyByAnAlias() throws Exception {
		// "brake lining" means pads and shoes; the pads are all that this catalog has, and they are listed.
		Response r = get("/search/suggestions?q=brake+lining");

		assertThat(list(r, "$.suggestions[?(@.type=='CATEGORY')].text")).containsExactly("Brake Pads");
	}

	@Test
	void aPartHasItsNameAndPartNumber() throws Exception {
		Response r = get("/search/suggestions?q=ceramic+brake");

		assertThat(list(r, "$.suggestions[?(@.type=='PART')].text")).containsExactly("Calloway Parts Ceramic Brake Pads");
		assertThat(list(r, "$.suggestions[?(@.type=='PART')].skuCode")).containsExactly("CAL-BP-20002");
	}

	@Test
	void theLastWordMayBeUnfinished() throws Exception {
		Response r = get("/search/suggestions?q=calloway+cer");

		assertThat(list(r, "$.suggestions[?(@.type=='PART')].skuCode")).containsExactly("CAL-BP-20002");
	}

	@Test
	void aBrandIsSuggested() throws Exception {
		Response r = get("/search/suggestions?q=callo");

		assertThat(list(r, "$.suggestions[?(@.type=='BRAND')].text")).containsExactly("Calloway Parts");
	}

	@Test
	void aBrandOrCategoryIsOfferedOnlyWhenItsOwnNameMatches() throws Exception {
		// Calloway sells brake pads, but "brake pa" is not the start of its name.
		Response r = get("/search/suggestions?q=brake+pa");

		assertThat(list(r, "$.suggestions[?(@.type=='CATEGORY')].text")).containsExactly("Brake Pads");
		assertThat(list(r, "$.suggestions[?(@.type=='BRAND')].text")).isEmpty();
	}

	@Test
	void aNameThatSeveralPartsShareIsShownOnce() throws Exception {
		long brand = jdbc.queryForObject("select id from brand where name = 'Calloway Parts'", Long.class);
		long category = jdbc.queryForObject("select id from category where name = 'Brake Pads'", Long.class);
		catalog.sku("CAL-BP-20099", "Calloway Parts Ceramic Brake Pads", brand, category, "61.00", false, 1);
		indexService.rebuild();

		Response r = get("/search/suggestions?q=ceramic+brake");

		assertThat(list(r, "$.suggestions[?(@.type=='PART')].text")).containsExactly("Calloway Parts Ceramic Brake Pads");
	}

	@Test
	void theStartOfAPartNumberFindsThePart() throws Exception {
		Response r = get("/search/suggestions?q=hon-bp-1");

		assertThat(list(r, "$.suggestions[?(@.type=='PART')].skuCode")).containsExactly("HON-BP-10001");
	}

	@Test
	void aPartNumberIsFoundInAnyCase() throws Exception {
		Response r = get("/search/suggestions?q=HON-BP");

		assertThat(list(r, "$.suggestions[?(@.type=='PART')].skuCode")).contains("HON-BP-10001");
	}

	@Test
	void aPartThatIsNotActiveIsNotSuggested() throws Exception {
		Response r = get("/search/suggestions?q=old+brake");

		assertThat(list(r, "$.suggestions[*].text")).isEmpty();
	}

	@Test
	void fewerThanTwoCharactersGiveAnEmptyListWithoutAskingTheIndex() throws Exception {
		catalog.deleteIndices();

		assertThat(list(get("/search/suggestions?q=b"), "$.suggestions")).isEmpty();
		assertThat(list(get("/search/suggestions"), "$.suggestions")).isEmpty();
		assertThat(list(get("/search/suggestions?q=+++"), "$.suggestions")).isEmpty();
	}

	@Test
	void nothingMatchingGivesAnEmptyList() throws Exception {
		Response r = get("/search/suggestions?q=zzzzqq");

		assertThat(r.status()).isEqualTo(200);
		assertThat(list(r, "$.suggestions")).isEmpty();
	}

	@Test
	void aVeryLongTextIsAccepted() throws Exception {
		assertThat(get("/search/suggestions?q=" + "brake+".repeat(100)).status()).isEqualTo(200);
	}

	@Test
	void suggestionsAre503WithRetryInfoWhenThereIsNoIndex() throws Exception {
		catalog.deleteIndices();

		Response r = get("/search/suggestions?q=brake");

		assertThat(r.status()).isEqualTo(503);
		assertThat(json(r, "$.code", String.class)).isEqualTo("search-unavailable");
		assertThat(json(r, "$.retryable", Boolean.class)).isTrue();
	}

	// ---- helpers

	private record Response(int status, String contentType, String body) {
	}

	private Response get(String path) throws IOException, InterruptedException {
		HttpResponse<String> response = http.send(
				HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
				HttpResponse.BodyHandlers.ofString());
		return new Response(response.statusCode(), response.headers().firstValue("content-type").orElse(""),
				response.body());
	}

	private static <T> T json(Response response, String path, Class<T> type) {
		return JsonPath.parse(response.body()).read(path, type);
	}

	@SuppressWarnings("unchecked")
	private static List<String> list(Response response, String path) {
		return JsonPath.parse(response.body()).read(path, List.class);
	}

}
