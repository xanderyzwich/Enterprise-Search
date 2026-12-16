package com.example.partsearch.service;

import com.example.partsearch.elasticsearch.index.SynonymRules;
import com.example.partsearch.elasticsearch.search.dto.PartSearchQuery.CategoryBoost;
import com.example.partsearch.postgres.repository.CategoryRepository;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Finds the categories that the typed words name, so a more specific name can rank first.
 *
 * <p>A category matches when every word of its name is in the text. "oil filter" names Oil
 * Filters; "oil" alone names nothing, because Motor Oil, Synthetic Oil and Oil Filters all need
 * more words. A category with more words is more specific and gets a larger boost. The last word
 * of a name is the product and the words before it describe it (an oil filter is a filter), so a
 * category that ends with the last word of the text gets a bonus. That decides
 * "synthetic oil filter": Oil Filters and Synthetic Oil match two words each, and only Oil
 * Filters ends with "filter". A category also matches when it holds the last word and more than half of
 * its words are in the text (and at least two): "brake pad hardware" names Brake Hardware Kits.
 *
 * <p>The text is also read with its aliases ("cam belt" as "timing belt"). The result is a boost
 * only: nothing is hidden when a guess is wrong.
 */
@Component
public class CategoryMatcher {

	static final float WEIGHT_PER_WORD = 4f;

	static final float HEAD_WORD_BONUS = 4f;

	/** More matches than this are noise: a long text can name many categories. */
	static final int MAX_MATCHES = 3;

	private final Supplier<List<String>> names;

	private final SynonymRules synonyms;

	/** Read from Postgres on the first search, and again after {@link #refresh()}. */
	private volatile List<Category> loaded;

	@Autowired
	public CategoryMatcher(CategoryRepository categories, SynonymRules synonyms) {
		this(categories::leafNames, synonyms);
	}

	CategoryMatcher(Supplier<List<String>> names, SynonymRules synonyms) {
		this.names = names;
		this.synonyms = synonyms;
	}

	/** The categories named by the text, most specific first. Empty for a text that names none. */
	public List<CategoryBoost> match(String text) {
		if (text == null || text.isBlank()) {
			return List.of();
		}
		List<String> readings = new ArrayList<>();
		readings.add(text);
		readings.addAll(synonyms.expansions(text));

		Map<String, Float> best = new LinkedHashMap<>();
		for (String reading : readings) {
			List<String> words = words(reading);
			String product = words.get(words.size() - 1);
			for (Category category : categories()) {
				long matched = category.words().stream()
						.filter(words::contains)
						.count();
				boolean every = matched == category.words().size();
				// Not every word, but the product and most of the name: "brake pad hardware" is the
				// Brake Hardware Kits ("kit" is not typed). Two words at least, so one word never does it.
				boolean most = matched >= 2 && matched * 2 > category.words().size() && category.words().contains(product);
				if (every || most) {
					boolean namesTheProduct = category.last().equals(product) || (most && !every);
					float bonus = namesTheProduct ? HEAD_WORD_BONUS : 0;
					float weight = matched * WEIGHT_PER_WORD + bonus;
					best.merge(category.name(), weight, Math::max);
				}
			}
		}
		return best.entrySet().stream()
				.map(e -> new CategoryBoost(e.getKey(), e.getValue()))
				.sorted(Comparator.comparing(CategoryBoost::weight).reversed())
				.limit(MAX_MATCHES)
				.toList();
	}

	/**
	 * Forgets the category names. The catalog changes only with a load that is followed by an
	 * index rebuild, so {@link IndexService} calls this after each rebuild.
	 */
	public void refresh() {
		loaded = null;
	}

	private List<Category> categories() {
		List<Category> now = loaded;
		if (now == null) {
			now = names.get().stream()
					.map(Category::of)
					.toList();
			loaded = now;
		}

		return now;
	}

	/** Lower case words, the plural cut off, so "Oil Filters" and "oil filter" are the same. */
	static List<String> words(String text) {
		return Arrays.stream(text.toLowerCase().split("[^a-z0-9]+"))
				.filter(w -> !w.isEmpty())
				.map(SuggestionService::withoutPlural)
				.collect(Collectors.toList());
	}

	private record Category(String name, Set<String> words, String last) {

		static Category of(String name) {
			List<String> words = CategoryMatcher.words(name);
			return new Category(name, Set.copyOf(words), words.get(words.size() - 1));
		}

	}

}
