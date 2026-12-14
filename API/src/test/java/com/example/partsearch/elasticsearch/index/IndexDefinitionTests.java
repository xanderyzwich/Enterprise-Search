package com.example.partsearch.elasticsearch.index;

import com.example.partsearch.elasticsearch.index.entity.PartDocument;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The index files are valid before Elasticsearch ever sees them. No containers needed. */
class IndexDefinitionTests {

	private final IndexDefinition definition = new IndexDefinition(new SynonymRules());

	@Test
	void synonymRulesSkipCommentsAndBlankLines() {
		assertThat(new SynonymRules().rules()).isNotEmpty().allSatisfy(rule -> {
			assertThat(rule).doesNotStartWith("#");
			assertThat(rule).isNotBlank();
		});
		assertThat(new SynonymRules().rules()).contains("rotor, brake rotor, brake disc, brake disk");
	}

	@Test
	void theJsonHasTheRulesInPlaceOfThePlaceholder() {
		String json = definition.json();
		assertThat(json).doesNotContain("__SYNONYMS__");
		assertThat(json).contains("\"rotor, brake rotor, brake disc, brake disk\"");
		assertThat(json).contains("\"brake line, brake lines => brake hose\"");
		assertThat(json).contains("\"dynamic\": \"strict\"");
	}

	@Test
	void everyFieldTheDocumentWritesIsInTheMapping() {
		String json = definition.json();
		var source = new PartDocument(1, "A-1", "n", "d", "b", "OEM", "c", "g", "p", java.util.Map.of("k", "v"), "v",
				java.math.BigDecimal.ONE, "ACTIVE", false, 1, java.util.List.of()).source();
		assertThat(source.keySet()).allSatisfy(field -> assertThat(json).contains("\"" + field + "\""));
	}

}
