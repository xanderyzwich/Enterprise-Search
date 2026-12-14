package com.example.partsearch.service;

import com.example.partsearch.elasticsearch.search.PartSuggester;
import com.example.partsearch.elasticsearch.search.dto.PartSuggestions;
import com.example.partsearch.service.dto.Suggestion;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Which categories and brands the list offers. The index is replaced by a fake that returns what
 * it would for the parts it found, so only the rule of the service is tested. No containers needed.
 */
class SuggestionServiceTests {

	private final PartSuggester suggester = mock(PartSuggester.class);

	private final SuggestionService service = new SuggestionService(suggester);

	/** The index found these categories and brands, and the typed text may also mean the other texts. */
	private List<String> categoriesFor(List<String> found, String... texts) {
		when(suggester.suggest(anyString(), anyInt(), anyInt(), anyInt()))
				.thenReturn(new PartSuggestions(List.of(), found, List.of(), List.of(texts)));
		return service.suggest(texts[0]).stream().filter(s -> s.type() == Suggestion.Type.CATEGORY).map(Suggestion::text).toList();
	}

	private List<String> brandsFor(List<String> found, String... texts) {
		when(suggester.suggest(anyString(), anyInt(), anyInt(), anyInt()))
				.thenReturn(new PartSuggestions(List.of(), List.of(), found, List.of(texts)));
		return service.suggest(texts[0]).stream().filter(s -> s.type() == Suggestion.Type.BRAND).map(Suggestion::text).toList();
	}

	@Test
	void aCategoryIsOfferedWhenEachTypedWordStartsAWordOfItsName() {
		assertThat(categoriesFor(List.of("Brake Pads", "Brake Rotors"), "brake pa")).containsExactly("Brake Pads");
	}

	@Test
	void aPluralEndingDoesNotMatter() {
		assertThat(categoriesFor(List.of("Headlight Assemblies", "Headlight Bulbs"), "headlight assembly")).containsExactly("Headlight Assemblies");
		assertThat(categoriesFor(List.of("Shocks and Struts"), "shock", "shock")).containsExactly("Shocks and Struts");
		assertThat(categoriesFor(List.of("Car Batteries"), "car battery")).containsExactly("Car Batteries");
	}

	@Test
	void aCategoryIsOfferedWhenItsNameIsInsideAnAliasOfTheText() {
		// "starting motor" means "starter motor"; the category is only "Starters".
		assertThat(categoriesFor(List.of("Starters", "Alternators"), "starting motor", "starter motor")).containsExactly("Starters");
	}

	@Test
	void aCategoryOfAnAliasIsOfferedWhenTheTextStartsItsName() {
		assertThat(categoriesFor(List.of("Wiper Blades", "Washer Fluid"), "windshield", "wiper", "washer")).containsExactly("Wiper Blades", "Washer Fluid");
	}

	@Test
	void theTypedTextItselfMustNotBeLongerThanTheName() {
		// Only an alias may contain the category. Typed words that the name does not have are not a match.
		assertThat(categoriesFor(List.of("Brake Pads"), "brake pads for honda")).isEmpty();
	}

	@Test
	void aCategoryUnrelatedToTheTextIsNotOffered() {
		assertThat(categoriesFor(List.of("Alternators"), "windshield", "wiper", "washer")).isEmpty();
	}

	@Test
	void aBrandIsNeverOfferedBecauseItIsInsideAnAlias() {
		assertThat(brandsFor(List.of("Calloway"), "x", "calloway parts")).isEmpty();
		assertThat(brandsFor(List.of("Calloway Parts"), "callo")).containsExactly("Calloway Parts");
	}

	@Test
	void pluralEndingsAreCutOnlyToCompareWords() {
		assertThat(SuggestionService.withoutPlural("batteries")).isEqualTo("battery");
		assertThat(SuggestionService.withoutPlural("shocks")).isEqualTo("shock");
		assertThat(SuggestionService.withoutPlural("glass")).isEqualTo("glass");
		assertThat(SuggestionService.withoutPlural("bus")).isEqualTo("bus");
	}

}
