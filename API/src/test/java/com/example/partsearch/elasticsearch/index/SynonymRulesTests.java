package com.example.partsearch.elasticsearch.index;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** What a typed text may mean, from rules given in the test. No containers needed. */
class SynonymRulesTests {

	private final SynonymRules synonyms = new SynonymRules("""
			# a comment, and a blank line below

			windshield, windscreen => wiper, washer
			windshield wiper, windshield wipers => wiper blade
			cam belt, cambelt => timing belt
			brake line, brake lines => brake hose
			brake lining => brake pad, brake shoe
			headlamp, headlight, head lamp
			alternator, generator
			ac, a/c, air conditioning
			""");

	@Test
	void theStartOfAnAliasGivesTheNamesItMeans() {
		assertThat(synonyms.alternatives("windshield")).contains("wiper", "washer");
		assertThat(synonyms.alternatives("windshield wip")).contains("wiper blade");
		assertThat(synonyms.alternatives("WINDSHIELD Wiper")).contains("wiper blade");
	}

	@Test
	void aWholeAliasGivesTheNameTheCatalogUses() {
		assertThat(synonyms.alternatives("cam belt")).containsExactly("timing belt");
		assertThat(synonyms.alternatives("brake lining")).containsExactly("brake pad", "brake shoe");
	}

	@Test
	void expansionsNeedACompleteTerm() {
		// "windshield" is a whole term, so it expands. "windshield wip" is the start of one: that is a
		// guess for type-ahead (alternatives), and not a name to read the text with (expansions).
		assertThat(synonyms.expansions("windshield")).contains("wiper", "washer");
		assertThat(synonyms.expansions("windshield wip")).doesNotContain("wiper blade");
		assertThat(synonyms.alternatives("windshield wip")).contains("wiper blade");
		// A whole term with more words keeps the rest, as in alternatives.
		assertThat(synonyms.expansions("headlamp bulb")).containsExactly("headlight bulb", "head lamp bulb");
	}

	@Test
	void anAliasWithMoreWordsKeepsTheRest() {
		assertThat(synonyms.alternatives("headlamp bulb")).containsExactly("headlight bulb", "head lamp bulb");
		assertThat(synonyms.alternatives("cam belt kit")).containsExactly("timing belt kit");
		assertThat(synonyms.alternatives("brake lining set")).containsExactly("brake pad set", "brake shoe set");
	}

	@Test
	void anAliasRuleWorksOneWay() {
		assertThat(synonyms.alternatives("brake line")).containsExactly("brake hose");
		assertThat(synonyms.alternatives("brake hose")).isEmpty();
	}

	@Test
	void anEqualRuleWorksBothWays() {
		assertThat(synonyms.alternatives("alternator")).containsExactly("generator");
		assertThat(synonyms.alternatives("generator")).containsExactly("alternator");
	}

	@Test
	void aShortStartIsNotCompletedToAnAlias() {
		// "wi" would match half of the file. A whole short term still counts ("ac").
		assertThat(synonyms.alternatives("wi")).isEmpty();
		assertThat(synonyms.alternatives("ac")).containsExactly("a c", "air conditioning");
	}

	@Test
	void theTypedTextIsNotItsOwnAlternative() {
		assertThat(synonyms.alternatives("brake disc")).doesNotContain("brake disc");
	}

	@Test
	void nothingTypedOrNothingKnownGivesNothing() {
		assertThat(synonyms.alternatives("")).isEmpty();
		assertThat(synonyms.alternatives("   ")).isEmpty();
		assertThat(synonyms.alternatives("zzzz")).isEmpty();
	}

	@Test
	void punctuationIsReadAsTheIndexReadsIt() {
		assertThat(SynonymRules.normalize("A/C")).isEqualTo("a c");
		assertThat(SynonymRules.normalize("sway-bar  Link")).isEqualTo("sway bar link");
		assertThat(synonyms.alternatives("a/c")).containsExactly("ac", "air conditioning");
	}

}
