package com.example.partsearch.service;

import com.example.partsearch.elasticsearch.exception.IndexUnavailableException;
import com.example.partsearch.elasticsearch.search.PartSuggester;
import com.example.partsearch.elasticsearch.search.dto.PartSuggestions;
import com.example.partsearch.service.dto.Suggestion;
import com.example.partsearch.service.exception.SearchUnavailableException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
		found.categories().stream()
				.filter(c -> offered(c, found.texts(), false))
				.limit(CATEGORIES)
				.forEach(c -> out.add(new Suggestion(Suggestion.Type.CATEGORY, c, null)));

		found.brands().stream()
				.filter(b -> offered(b, found.texts(), true))
				.limit(BRANDS)
				.forEach(b -> out.add(new Suggestion(Suggestion.Type.BRAND, b, null)));

		// Many parts share a name (the brand sells one for each side and size). Show a name once.
		Set<String> seen = new HashSet<>();
		found.parts().stream()
				.filter(p -> seen.add(p.name().toLowerCase()))
				.limit(PARTS)
				.forEach(p -> out.add(new Suggestion(Suggestion.Type.PART, p.name(), p.skuCode())));

		return out;
	}

	/**
	 * The index finds categories and brands through the parts that match. That is too loose:
	 * "catal" matches parts of many brands. A brand or category is offered only when its own name
	 * fits what was typed. {@code texts} holds the typed text first, then the other names it may mean
	 * ("windshield" means a wiper, "starting motor" a starter motor).
	 * <ul>
	 * <li>The typed text fits when each typed word starts a word of the name.</li>
	 * <li>An alias also fits when the name is inside it: the category "Starters" is inside "starter
	 * motor". A brand is not offered this way, because a brand name is never part of an alias.</li>
	 * </ul>
	 * Words are compared without a plural ending, so "assembly" fits "Assemblies".
	 */
	private static boolean offered(String name, List<String> texts, boolean brand) {
		List<String> nameWords = words(name);
		for (int i = 0; i < texts.size(); i++) {
			List<String> typedWords = words(texts.get(i));
			boolean typedTextFitsName = eachTypedWordStartsANameWord(typedWords, nameWords);
			if (typedTextFitsName) {
				return true;
			}

			boolean mayFitAsAlias = i > 0 && !brand;
			if (mayFitAsAlias && eachNameWordStartsWithATypedWord(nameWords, typedWords)) {
				return true;
			}
		}

		return false;
	}

	/** Each typed word is the start of some word of the name. */
	private static boolean eachTypedWordStartsANameWord(List<String> typedWords, List<String> nameWords) {
		return typedWords.stream()
				.allMatch(typed -> nameWords.stream()
						.anyMatch(word -> word.startsWith(typed)));
	}

	/** Each word of the name starts with some typed word: the name is inside the typed text. */
	private static boolean eachNameWordStartsWithATypedWord(List<String> nameWords, List<String> typedWords) {
		return nameWords.stream()
				.allMatch(word -> typedWords.stream()
						.anyMatch(typed -> word.startsWith(typed)));
	}

	private static List<String> words(String text) {
		return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
				.filter(w -> !w.isEmpty())
				.map(SuggestionService::withoutPlural)
				.toList();
	}

	/** "batteries" to "battery", "shocks" to "shock", "glass" stays. Only to compare words, not to show them. */
	static String withoutPlural(String word) {
		if (word.length() > 4 && word.endsWith("ies")) {
			return word.substring(0, word.length() - 3) + "y";
		}

		boolean endsInPluralS = word.endsWith("s") && !word.endsWith("ss");
		if (word.length() > 3 && endsInPluralS) {
			return word.substring(0, word.length() - 1);
		}

		return word;
	}

}
