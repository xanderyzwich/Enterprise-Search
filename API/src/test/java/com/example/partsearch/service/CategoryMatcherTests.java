package com.example.partsearch.service;

import com.example.partsearch.elasticsearch.index.SynonymRules;
import com.example.partsearch.elasticsearch.search.dto.PartSearchQuery.CategoryBoost;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Which categories the typed words name. No containers: the names are given, the rules are the real alias file. */
class CategoryMatcherTests {

	private static final List<String> NAMES = List.of("Oil Filters", "Synthetic Oil", "Motor Oil", "Gear Oil", "Brake Pads",
			"Brake Hoses", "Brake Hardware Kits", "Timing Belts", "Drive Belts", "Starters", "Wiper Blades");

	private final CategoryMatcher matcher = new CategoryMatcher(() -> NAMES, new SynonymRules());

	private List<String> names(String text) {
		return matcher.match(text).stream().map(CategoryBoost::category).toList();
	}

	@Test
	void aCategoryMatchesWhenEveryWordOfItsNameIsInTheText() {
		assertThat(names("oil filter")).containsExactly("Oil Filters");
		assertThat(names("front brake pads")).containsExactly("Brake Pads");
	}

	@Test
	void aGeneralWordNamesNoCategory() {
		// Motor Oil, Synthetic Oil, Gear Oil and Oil Filters all need more than "oil".
		assertThat(names("oil")).isEmpty();
		assertThat(names("belt")).isEmpty();
		assertThat(names("brake")).isEmpty();
	}

	@Test
	void aPluralOrSingularWordIsTheSame() {
		assertThat(names("oil filters")).containsExactly("Oil Filters");
		assertThat(names("starter")).containsExactly("Starters");
	}

	@Test
	void theWordThatEndsTheTextBreaksATie() {
		// Oil Filters and Synthetic Oil have two words each. An oil filter is a filter, so it wins.
		assertThat(names("synthetic oil filter")).startsWith("Oil Filters");
		assertThat(names("synthetic oil filter")).contains("Synthetic Oil");
		// The same words in another order are oil: "filter" does not end the text now.
		assertThat(names("filter synthetic oil")).startsWith("Synthetic Oil");
	}

	@Test
	void aLongerCategoryNameIsMoreSpecific() {
		List<CategoryBoost> matches = matcher.match("synthetic oil");
		assertThat(matches.get(0).category()).isEqualTo("Synthetic Oil");
		assertThat(matches.get(0).weight()).isEqualTo(2 * CategoryMatcher.WEIGHT_PER_WORD + CategoryMatcher.HEAD_WORD_BONUS);
	}

	@Test
	void anAliasIsReadAsTheCatalogName() {
		assertThat(names("cam belt")).containsExactly("Timing Belts");
	}

	@Test
	void anAliasThatIsOnlyTheFrontOfALongerNameDoesNotHideTheLongerName() {
		// The alias file says "engine oil" is "motor oil". In "engine oil filter" the text still names Oil Filters,
		// and it ends with "filter", so Oil Filters ranks above Motor Oil.
		List<String> names = names("engine oil filter");
		assertThat(names).startsWith("Oil Filters");
	}

	@Test
	void theNamesAreReadAgainAfterARefresh() {
		java.util.concurrent.atomic.AtomicReference<List<String>> names = new java.util.concurrent.atomic.AtomicReference<>(List.of("Brake Pads"));
		CategoryMatcher own = new CategoryMatcher(names::get, new SynonymRules());
		assertThat(own.match("oil filter")).isEmpty();
		names.set(List.of("Brake Pads", "Oil Filters"));
		assertThat(own.match("oil filter")).isEmpty(); // not yet: the names are kept until a refresh
		own.refresh();
		assertThat(own.match("oil filter")).extracting(CategoryBoost::category).containsExactly("Oil Filters");
	}

	@Test
	void theProductAndMostOfTheNameIsEnough() {
		// "kit" is not typed, but "hardware" is the product, and "brake hardware" is most of the name.
		// Brake Pads names all its words, and it is a modifier here: hardware for pads.
		assertThat(names("brake pad hardware")).startsWith("Brake Hardware Kits");
		assertThat(names("brake pad kit")).startsWith("Brake Hardware Kits");
	}

	@Test
	void oneWordOrAnotherProductIsNotEnough() {
		// One word of a name is never enough, and a text about pads is not about hardware kits.
		assertThat(names("front hardware")).isEmpty();
		assertThat(names("hardware brake pads")).doesNotContain("Brake Hardware Kits");
	}

	@Test
	void noTextNamesNothing() {
		assertThat(matcher.match(null)).isEmpty();
		assertThat(matcher.match("  ")).isEmpty();
	}

	@Test
	void atMostThreeCategoriesAreReturned() {
		assertThat(matcher.match("oil filter synthetic oil motor oil gear oil brake pads brake hoses")).hasSizeLessThanOrEqualTo(3);
	}

}
