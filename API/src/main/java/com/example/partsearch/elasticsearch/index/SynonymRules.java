package com.example.partsearch.elasticsearch.index;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * The names a shopper may use for a part, from {@code search/synonyms.txt}. One list serves
 * two uses, so the two cannot disagree:
 * <ul>
 * <li>search: the index applies the rules to the search text ({@link #rules()});</li>
 * <li>type-ahead: the suggester asks what else the typed start of a name may mean
 * ({@link #alternatives(String)}).</li>
 * </ul>
 * A line {@code a, b, c} says all the terms mean the same. A line {@code a, b => c, d} says a
 * search for {@code a} or {@code b} also finds {@code c} and {@code d}, but not the other way round.
 */
@Component
public class SynonymRules {

	private static final String FILE = "search/synonyms.txt";

	/** Type-ahead: a text shorter than this is not completed to an alias (it would match too many). */
	static final int MIN_PREFIX = 3;

	private record Rule(List<String> from, List<String> to) {
	}

	private final List<String> rules;

	private final List<Rule> parsed;

	/** The rules of {@code search/synonyms.txt}. */
	public SynonymRules() {
		this(read());
	}

	/** Rules from text, one on each line (a test can give its own). */
	SynonymRules(String content) {
		this.rules = content.lines()
				.map(String::strip)
				.filter(line -> !line.isEmpty() && !line.startsWith("#"))
				.toList();
		this.parsed = rules.stream()
				.map(SynonymRules::parse)
				.toList();
	}

	/** The rules as the index wants them: no comments and no blank lines. */
	public List<String> rules() {
		return rules;
	}

	/**
	 * The other names that may be meant by what the shopper has typed so far. A rule applies when
	 * <ul>
	 * <li>the typed text is one of its terms, or the start of one ("windshield" for "windshield wiper"), or</li>
	 * <li>the typed text starts with one of its terms and has more words ("headlamp bulb": the
	 * term is replaced and the rest is kept, which gives "headlight bulb").</li>
	 * </ul>
	 * The typed text itself is not returned.
	 */
	public List<String> alternatives(String typed) {
		return find(typed, true);
	}

	/**
	 * The same as {@link #alternatives(String)}, but a term must be complete: "brake" does not
	 * become "brake pad", because that is a guess about what the shopper will type next. For
	 * a reader of the whole text, such as the category matcher.
	 */
	public List<String> expansions(String typed) {
		return find(typed, false);
	}

	private List<String> find(String typed, boolean completeTheStartOfATerm) {
		String text = normalize(typed);
		if (text.isEmpty()) {
			return List.of();
		}

		Set<String> found = new LinkedHashSet<>();
		for (Rule rule : parsed) {
			for (String term : rule.from()) {
				boolean isTheTerm = term.equals(text);
				boolean isTheStartOfTheTerm = completeTheStartOfATerm && text.length() >= MIN_PREFIX && term.startsWith(text);
				if (isTheTerm || isTheStartOfTheTerm) {
					found.addAll(rule.to());
				}
				else if (text.startsWith(term + " ")) {
					String rest = text.substring(term.length());
					rule.to().forEach(replacement -> found.add(replacement + rest));
				}
			}
		}

		found.remove(text);
		return List.copyOf(found);
	}

	private static Rule parse(String line) {
		int arrow = line.indexOf("=>");
		List<String> from = terms(arrow < 0 ? line : line.substring(0, arrow));
		return new Rule(from, arrow < 0 ? from : terms(line.substring(arrow + 2)));
	}

	private static List<String> terms(String list) {
		return Arrays.stream(list.split(","))
				.map(SynonymRules::normalize)
				.filter(t -> !t.isEmpty())
				.toList();
	}

	/** Lower case words with single spaces; "A/C" and "sway-bar" become "a c" and "sway bar", as the index reads them. */
	static String normalize(String text) {
		List<String> words = Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
				.filter(w -> !w.isEmpty())
				.toList();
		return String.join(" ", words);
	}

	private static String read() {
		try {
			return new String(new ClassPathResource(FILE).getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		}
		catch (IOException e) {
			throw new UncheckedIOException("Cannot read " + FILE, e);
		}
	}

}
