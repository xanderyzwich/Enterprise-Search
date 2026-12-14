package com.example.partsearch.service;

import com.example.partsearch.TestcontainersConfiguration;
import com.example.partsearch.service.dto.SearchCriteria;
import com.example.partsearch.service.dto.SearchPage;
import com.example.partsearch.support.SeedCatalog;
import com.example.partsearch.support.TestCatalog;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.sql.DataSource;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

/**
 * The searches a shopper makes, run on the real catalog (the committed 50,000-part seed) with the
 * real index. Each line of {@code golden-queries.tsv} is one test. It asks what the best answer
 * is, and does not repeat what the other tests check (a filter, a facet count, the escaping).
 *
 * <p>A line marked {@code known} is a failure we know of. It must fail: when a change makes it
 * pass, the test says so, and the mark is removed. This way a fix cannot go unnoticed and a
 * known failure cannot be forgotten.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GoldenQueryTests {

	/** How many results from the top of the list a line looks at. */
	private static final int TOP = 24;

	/** How many of those must be right for a category line. A few off-topic hits are not a failure. */
	private static final double SHARE = 0.9;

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

	private TestCatalog catalog;

	@BeforeAll
	void loadTheSeedAndBuildTheIndex() throws Exception {
		catalog = new TestCatalog(jdbc, dataSource, client);
		catalog.reset();
		SeedCatalog.load(dataSource);
		indexService.rebuild();
	}

	@AfterAll
	void cleanUp() throws IOException {
		catalog.deleteIndices();
		catalog.clear();
	}

	/** One line of the file: the query, an optional vehicle, what is expected, and a note when it is a known failure. */
	private record Golden(int line, String query, String vehicle, String expect, String known) {

		String name() {
			return query + (vehicle.isEmpty() ? "" : " [" + vehicle + "]") + " -> " + expect + (known.isEmpty() ? "" : "  (known)");
		}

	}

	@TestFactory
	Stream<DynamicTest> everyGoldenQuery() {
		return golden().stream().map(g -> DynamicTest.dynamicTest(g.name(), () -> check(g)));
	}

	private void check(Golden g) {
		SearchPage page = search.search(criteria(g), false);
		String problem = problem(g.expect(), page);
		if (g.known().isEmpty()) {
			assertThat(problem).as("line %d: %s%n%s", g.line(), g.name(), top(page)).isNull();
		}
		else if (problem == null) {
			fail("line %d is marked known (%s) but passes now. Remove the mark: %s", g.line(), g.known(), g.name());
		}
	}

	/** What is wrong with the page, or null when it is as expected. Several expectations may be joined with |. */
	private static String problem(String expect, SearchPage page) {
		// A search runs as typed unless the line says "relaxed: one" or "relaxed: product".
		if (!expect.contains("relaxed:") && page.relaxation() != null) {
			return "the search was relaxed (" + page.relaxation().kind() + ") and the line has no relaxed: expectation";
		}
		for (String one : expect.split("\\|")) {
			String problem = oneProblem(one.strip(), page);
			if (problem != null) {
				return problem;
			}
		}
		return null;
	}

	private static String oneProblem(String expect, SearchPage page) {
		int colon = expect.indexOf(':');
		String kind = expect.substring(0, colon).strip();
		String value = expect.substring(colon + 1).strip();
		List<SearchPage.Item> top = page.items().stream().limit(TOP).toList();
		switch (kind) {
			case "category" -> {
				Set<String> wanted = Arrays.stream(value.split(";")).map(String::strip).collect(Collectors.toSet());
				long right = top.stream().filter(i -> wanted.contains(i.category())).count();
				return top.isEmpty() || right < Math.ceil(top.size() * SHARE)
						? right + " of the top " + top.size() + " are in " + wanted : null;
			}
			case "names" -> {
				List<String> words = Arrays.stream(value.split(";")).map(w -> w.strip().toLowerCase()).toList();
				long right = top.stream().filter(i -> words.stream().allMatch(w -> i.name().toLowerCase().contains(w))).count();
				return top.isEmpty() || right < Math.ceil(top.size() * SHARE)
						? right + " of the top " + top.size() + " names do not hold every one of " + words : null;
			}
			case "relaxed" -> {
				SearchPage.Relaxation.Kind wanted = switch (value) {
					case "one" -> SearchPage.Relaxation.Kind.ONE_WORD_MAY_MISS;
					case "product" -> SearchPage.Relaxation.Kind.PRODUCT_WORD_ONLY;
					default -> null;
				};
				SearchPage.Relaxation actual = page.relaxation();
				return (actual == null ? null : actual.kind()) == wanted ? null
						: "the relaxation is " + (actual == null ? "none" : actual.kind()) + ", not " + value;
			}
			case "first" -> {
				return !top.isEmpty() && top.get(0).skuCode().equalsIgnoreCase(value) ? null
						: "the first result is not " + value;
			}
			case "codes" -> {
				return !top.isEmpty() && top.stream().allMatch(i -> i.skuCode().toUpperCase().startsWith(value.toUpperCase())) ? null
						: "not every code of the top " + top.size() + " starts with " + value;
			}
			case "total" -> {
				String[] range = value.split("-");
				long min = Long.parseLong(range[0].strip());
				long max = Long.parseLong(range[1].strip());
				return page.total() >= min && page.total() <= max ? null : "the total is " + page.total() + ", not " + value;
			}
			default -> throw new IllegalArgumentException("unknown expectation: " + expect);
		}
	}

	private static SearchCriteria criteria(Golden g) {
		SearchCriteria.Vehicle vehicle = null;
		if (!g.vehicle().isEmpty()) {
			String[] v = g.vehicle().split("/");
			vehicle = new SearchCriteria.Vehicle(v[0], v.length > 1 ? v[1] : null, v.length > 2 ? Integer.valueOf(v[2]) : null,
					v.length > 3 ? v[3] : null);
		}
		return new SearchCriteria(g.query(), vehicle, null, null, null, null, null, null, 1, TOP);
	}

	private static String top(SearchPage page) {
		return page.items().stream().limit(6).map(i -> "  " + i.category() + " | " + i.name()).collect(Collectors.joining("\n"))
				+ "\n  total " + page.total();
	}

	private static List<Golden> golden() {
		try {
			String text = new String(new ClassPathResource("golden-queries.tsv").getInputStream().readAllBytes(), StandardCharsets.UTF_8);
			String[] lines = text.split("\n", -1);
			List<Golden> rows = new java.util.ArrayList<>();
			for (int i = 0; i < lines.length; i++) {
				String line = lines[i].stripTrailing();
				if (line.isBlank() || line.startsWith("#")) {
					continue;
				}
				String[] cells = line.split("\t", -1);
				if (cells.length < 3) {
					throw new IllegalStateException("golden-queries.tsv line " + (i + 1) + " needs a query, a vehicle and an expectation");
				}
				rows.add(new Golden(i + 1, cells[0].strip(), cells[1].strip(), cells[2].strip(), cells.length > 3 ? cells[3].strip() : ""));
			}
			return rows;
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

}
