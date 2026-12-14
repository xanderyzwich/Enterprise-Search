package com.example.partsearch.elasticsearch.index;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The checked-in alias file (search/synonyms.txt) follows its own rules. No containers needed. */
class SynonymFileTests {

	private final SynonymRules synonyms = new SynonymRules();

	@Test
	void everyRuleHasTermsOnEverySide() {
		assertThat(synonyms.rules()).isNotEmpty().allSatisfy(rule -> {
			assertThat(rule.split("=>")).hasSizeLessThanOrEqualTo(2);
			for (String side : rule.split("=>")) {
				assertThat(side.split(",")).isNotEmpty().allSatisfy(term -> assertThat(term).isNotBlank());
			}
		});
	}

	@Test
	void aTermIsTheLeftSideOfOneAliasRuleOnly() {
		// Two rules for one term would mean two things at once, and the later one is easy to miss.
		Set<String> seen = new HashSet<>();
		synonyms.rules().stream().filter(rule -> rule.contains("=>")).forEach(rule -> {
			for (String term : rule.substring(0, rule.indexOf("=>")).split(",")) {
				assertThat(seen.add(SynonymRules.normalize(term))).as("left side term '%s' is in two rules", term.strip()).isTrue();
			}
		});
	}

	@Test
	void aTermIsNotBothInAnEqualRuleAndOnTheLeftOfAnAliasRule() {
		Set<String> equal = new HashSet<>();
		synonyms.rules().stream().filter(rule -> !rule.contains("=>"))
				.forEach(rule -> List.of(rule.split(",")).forEach(term -> equal.add(SynonymRules.normalize(term))));
		synonyms.rules().stream().filter(rule -> rule.contains("=>")).forEach(rule -> {
			for (String term : rule.substring(0, rule.indexOf("=>")).split(",")) {
				assertThat(equal).as("term '%s' is in an equal rule and an alias rule", term.strip()).doesNotContain(SynonymRules.normalize(term));
			}
		});
	}

	@Test
	void theAliasesOfTheCounterAreInTheFile() {
		// The names this file exists for: what the customer says, and what the catalog calls the part.
		assertThat(synonyms.alternatives("windshield")).contains("wiper", "washer");
		assertThat(synonyms.alternatives("cam belt")).containsExactly("timing belt");
		assertThat(synonyms.alternatives("fan belt")).containsExactly("drive belt");
		assertThat(synonyms.alternatives("motor mount")).containsExactly("engine mount");
		assertThat(synonyms.alternatives("sealed beam")).containsExactly("headlight assembly");
		assertThat(synonyms.alternatives("generator")).containsExactly("alternator");
		assertThat(synonyms.alternatives("o2 sensor")).containsExactly("oxygen sensor");
	}

}
