package com.example.partsearch.elasticsearch.index;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * The settings, analyzers and mapping of the parts index. The JSON lives in
 * {@code search/parts-index.json}; the synonym rules in {@code search/synonyms.txt} are
 * put into it when the index is created.
 */
@Component
public class IndexDefinition {

	private final SynonymRules synonyms;

	public IndexDefinition(SynonymRules synonyms) {
		this.synonyms = synonyms;
	}

	private static final String SYNONYMS_PLACEHOLDER = "__SYNONYMS__";

	/** The index JSON with the synonym rules filled in. */
	public String json() {
		String template = read("search/parts-index.json");
		if (!template.contains(SYNONYMS_PLACEHOLDER)) {
			throw new IllegalStateException("parts-index.json has no " + SYNONYMS_PLACEHOLDER);
		}
		String rules = synonyms.rules().stream()
				.map(IndexDefinition::quote)
				.collect(Collectors.joining(", ", "[", "]"));
		return template.replace(SYNONYMS_PLACEHOLDER, rules);
	}

	private static String quote(String rule) {
		return "\"" + rule.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
	}

	private static String read(String path) {
		try {
			return new String(new ClassPathResource(path).getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		}
		catch (IOException e) {
			throw new UncheckedIOException("Cannot read " + path, e);
		}
	}

}
