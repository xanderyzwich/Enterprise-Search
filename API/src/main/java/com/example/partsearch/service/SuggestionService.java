package com.example.partsearch.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.example.partsearch.elasticsearch.exception.IndexUnavailableException;
import com.example.partsearch.elasticsearch.search.PartSuggester;
import com.example.partsearch.elasticsearch.search.dto.PartSuggestions;
import com.example.partsearch.service.dto.Suggestion;
import com.example.partsearch.service.exception.SearchUnavailableException;


import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Type-ahead for the search box. The list shows categories first, then brands, then parts:
 * the broad choices before the exact ones.
 */
@Service
@RequiredArgsConstructor
public class SuggestionService {

	/** A shorter text matches too much to help, and the index has no one-letter prefixes. */
	static final int MIN_LENGTH = 2;

	static final int MAX_LENGTH = 100;

	/** How many of each kind the list shows. */
	static final int CATEGORIES = 3;

	static final int BRANDS = 2;

	static final int PARTS = 5;

	/**
	 * How many the index is asked for. More than are shown, because some are dropped: a brand
	 * or category must match the text itself, and many parts share one name.
	 */
	static final int CATEGORY_CANDIDATES = 25;

	static final int BRAND_CANDIDATES = 25;

	static final int PART_CANDIDATES = 20;

	private final PartSuggester suggester;

	public List<Suggestion> suggest(String text) {
		String typed = text == null ? "" : text.strip();
		if (typed.length() < MIN_LENGTH) {
			return List.of();
		}
		if (typed.length() > MAX_LENGTH) {
			typed = typed.substring(0, MAX_LENGTH);
		}
		PartSuggestions found;
		try {
			found = suggester.suggest(typed, PART_CANDIDATES, CATEGORY_CANDIDATES, BRAND_CANDIDATES);
		}
		catch (IndexUnavailableException e) {
			throw new SearchUnavailableException(e.getMessage(), e);
		}
		List<Suggestion> out = new ArrayList<>();
		List<String> words = words(typed);
		found.categories().stream().filter(c -> startsWords(c, words)).limit(CATEGORIES)
				.forEach(c -> out.add(new Suggestion(Suggestion.Type.CATEGORY, c, null)));
		found.brands().stream().filter(b -> startsWords(b, words)).limit(BRANDS)
				.forEach(b -> out.add(new Suggestion(Suggestion.Type.BRAND, b, null)));
		// Many parts share a name (the brand sells one for each side and size). Show a name once.
		Set<String> seen = new HashSet<>();
		found.parts().stream().filter(p -> seen.add(p.name().toLowerCase())).limit(PARTS)
				.forEach(p -> out.add(new Suggestion(Suggestion.Type.PART, p.name(), p.skuCode())));
		return out;
	}

	/**
	 * The index finds categories and brands through the parts that match. That is too loose:
	 * "catal" matches parts of many brands. A brand or category is offered only when each typed
	 * word starts a word of its own name.
	 */
	private static boolean startsWords(String name, List<String> typedWords) {
		List<String> nameWords = words(name);
		return typedWords.stream().allMatch(t -> nameWords.stream().anyMatch(n -> n.startsWith(t)));
	}

	private static List<String> words(String text) {
		return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")).filter(w -> !w.isEmpty()).toList();
	}

}
