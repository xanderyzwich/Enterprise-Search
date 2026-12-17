package com.example.partsearch.seed;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import java.util.zip.GZIPOutputStream;

/**
 * Generates the synthetic catalog as CSV files, one interchange group at a time.
 *
 * <p>A group is one OEM SKU and two to five aftermarket alternatives for the same
 * application (make, model, years, optional engines). Universal parts are groups of one.
 * The same seed, count and input files always give the same output. The generator uses only
 * the JDK, so it runs without Spring or a database. The rules it follows are in
 * docs/data-rules.md.
 *
 * <p>Usage: {@code --seed 42 --count 50000 --out DataSources/Postgres/seed [--gzip]}
 * With {@code --gzip} each table file is written as {@code name.csv.gz}.
 */
public final class SeedGenerator {

	/** Increase when a change to the generator changes its output. */
	public static final String GENERATOR_VERSION = "1";

	private static final double SCOPE_ACROSS_GENERATIONS = 0.30;

	record Generation(String make, String model, String name, int from, int to, List<String> engines) {
	}

	record Vehicle(long id, String make, String model, String generation, int year, String engine) {
	}

	record Attr(String name, List<String> values) {
	}

	record Archetype(String name, int nameAttrs, Attr first, Attr second) {
	}

	record Category(long id, Long parentId, String path, String name, int depth, boolean leaf) {
	}

	record Leaf(Category category, Archetype archetype, String noun, int priceMin, int priceMax, boolean universal,
			boolean engineSpecific, int stock) {
	}

	record Brand(long id, String name, String type, double priceFactor, String code) {
	}

	private SeedGenerator() {
	}

	public static void main(String[] args) throws IOException {
		long seed = 42;
		int count = 50000;
		Path out = null;
		boolean gzip = false;
		for (int i = 0; i < args.length; i++) {
			switch (args[i]) {
				case "--seed" -> seed = Long.parseLong(args[++i]);
				case "--count" -> count = Integer.parseInt(args[++i]);
				case "--out" -> out = Path.of(args[++i]);
				case "--gzip" -> gzip = true;
				default -> throw new IllegalArgumentException("Unknown option: " + args[i]
						+ " (use --seed N --count N --out DIRECTORY [--gzip])");
			}
		}

		if (out == null) {
			throw new IllegalArgumentException("--out DIRECTORY is required");
		}

		generate(seed, count, out, gzip);
		System.out.println("Generated " + count + " SKUs (seed " + seed + ") in " + out);
	}

	public static void generate(long seed, int count, Path out) throws IOException {
		generate(seed, count, out, false);
	}

	public static void generate(long seed, int count, Path out, boolean gzip) throws IOException {
		if (count < 3) {
			throw new IllegalArgumentException("--count must be at least 3");
		}
		SplittableRandom rng = new SplittableRandom(seed);

		// ---- Fixed inputs ----
		List<Generation> generations = readGenerations();
		List<Category> categories = readCategories();
		Map<String, Archetype> archetypes = readArchetypes();
		List<Leaf> leaves = readLeaves(categories, archetypes);
		List<Leaf> universalLeaves = leaves.stream()
				.filter(Leaf::universal)
				.toList();

		// ---- Brands: one OEM brand for each make (B2), then the aftermarket brands (B4) ----
		List<Brand> brands = new ArrayList<>();
		Map<String, Brand> oemByMake = new LinkedHashMap<>();
		for (Generation g : generations) {
			if (!oemByMake.containsKey(g.make())) {
				Brand brand = new Brand(brands.size() + 1, g.make() + " OEM", "OEM", 1.0,
						g.make().substring(0, 3).toUpperCase(Locale.ROOT));
				brands.add(brand);
				oemByMake.put(g.make(), brand);
			}
		}
		List<String> aftermarketNames = readRows("/seed/brands.csv").stream()
				.map(r -> r.get("name"))
				.toList();
		List<Brand> aftermarket = new ArrayList<>();
		for (int i = 0; i < aftermarketNames.size(); i++) {
			String name = aftermarketNames.get(i);
			// Price factor 0.55 to 0.80 (S3): a different tier for each brand.
			double factor = 0.55 + (i % 6) * 0.05;
			Brand brand = new Brand(brands.size() + 1, name, "AFTERMARKET", factor,
					name.replaceAll("[^A-Za-z]", "").substring(0, 3).toUpperCase(Locale.ROOT));
			brands.add(brand);
			aftermarket.add(brand);
		}

		// ---- Vehicles: one for each year and engine of each generation ----
		List<Vehicle> vehicles = new ArrayList<>();
		Map<String, List<Vehicle>> vehiclesByGeneration = new LinkedHashMap<>();
		for (Generation g : generations) {
			List<Vehicle> list = new ArrayList<>();
			for (int year = g.from(); year <= g.to(); year++) {
				for (String engine : g.engines()) {
					Vehicle v = new Vehicle(vehicles.size() + 1, g.make(), g.model(), g.name(), year, engine);
					vehicles.add(v);
					list.add(v);
				}
			}
			vehiclesByGeneration.put(g.make() + "|" + g.model() + "|" + g.name(), list);
		}

		// ---- Groups and SKUs ----
		StringBuilder skuCsv = row(new StringBuilder(), "id", "sku_code", "name", "description", "brand_id",
				"category_id", "price", "status", "universal", "attributes", "interchange_group_id");
		StringBuilder fitmentCsv = row(new StringBuilder(), "sku_id", "vehicle_id");
		StringBuilder inventoryCsv = row(new StringBuilder(), "sku_id", "on_hand", "warehouse");
		long skuId = 0;
		long groupId = 0;
		while (skuId < count) {
			groupId++;
			long remaining = count - skuId;
			Leaf leaf = leaves.get(rng.nextInt(leaves.size()));
			if (leaf.universal() || remaining < 3) {
				// A universal part is a group of one (IG6). It also fills the last 1 or 2 places.
				if (!leaf.universal()) {
					leaf = universalLeaves.get(rng.nextInt(universalLeaves.size()));
				}
				Brand brand = aftermarket.get(rng.nextInt(aftermarket.size()));
				double price = leaf.priceMin() + rng.nextDouble() * (leaf.priceMax() - leaf.priceMin());
				skuId++;
				Map<String, String> attrs = attributes(leaf.archetype(), rng, null);
				String name = name(brand.name(), leaf, attrs);
				skuCsv = sku(skuCsv, skuId, brand, leaf, name, name + ". Universal fit.", price, true, attrs,
						groupId);
				inventoryCsv = inventory(inventoryCsv, skuId, leaf.stock(), rng);
				continue;
			}

			// A fitted group: pick the application (make, model, generation, maybe the next one).
			int generationIndex = rng.nextInt(generations.size());
			Generation first = generations.get(generationIndex);
			List<Vehicle> scope = new ArrayList<>(
					vehiclesByGeneration.get(first.make() + "|" + first.model() + "|" + first.name()));
			boolean hasNextGeneration = generationIndex + 1 < generations.size();
			// The random number is drawn only when there is a next generation: that keeps the seed data the same.
			if (hasNextGeneration && rng.nextDouble() < SCOPE_ACROSS_GENERATIONS) {
				Generation next = generations.get(generationIndex + 1);
				boolean sameMakeAndModel = next.make().equals(first.make()) && next.model().equals(first.model());
				if (sameMakeAndModel) {
					// One model across generations (F4): the part did not change.
					scope.addAll(vehiclesByGeneration.get(next.make() + "|" + next.model() + "|" + next.name()));
				}
			}
			List<String> engineList = null;
			if (leaf.engineSpecific()) {
				List<String> engines = new ArrayList<>(scope.stream()
						.map(Vehicle::engine)
						.collect(Collectors.toCollection(LinkedHashSet::new)));
				shuffle(engines, rng);
				engineList = engines.subList(0, 1 + rng.nextInt(engines.size()));
				Set<String> chosen = new LinkedHashSet<>(engineList);
				scope.removeIf(v -> !chosen.contains(v.engine()));
			}
			int minYear = scope.stream()
					.mapToInt(Vehicle::year)
					.min()
					.orElseThrow();
			int maxYear = scope.stream()
					.mapToInt(Vehicle::year)
					.max()
					.orElseThrow();
			String application = first.make() + " " + first.model() + " " + minYear
					+ (minYear == maxYear ? "" : "-" + maxYear)
					+ (engineList == null ? "" : " with " + String.join(" / ", engineList));

			int alternatives = Math.min(2 + rng.nextInt(4), (int) remaining - 1);

			List<Brand> pool = new ArrayList<>(aftermarket);
			shuffle(pool, rng);
			Map<String, String> sharedAttrs = attributes(leaf.archetype(), rng, null);
			double oemPrice = leaf.priceMin() + rng.nextDouble() * (leaf.priceMax() - leaf.priceMin());

			List<Brand> groupBrands = new ArrayList<>();
			groupBrands.add(oemByMake.get(first.make()));
			groupBrands.addAll(pool.subList(0, alternatives));
			for (Brand brand : groupBrands) {
				skuId++;
				boolean oem = brand.type().equals("OEM");
				// An aftermarket price is a share of the OEM price (S3), a little different for each SKU.
				double price = oem ? oemPrice : oemPrice * brand.priceFactor() * (0.95 + rng.nextDouble() * 0.10);
				Map<String, String> attrs = attributes(leaf.archetype(), rng, sharedAttrs);
				String name = name(brand.name(), leaf, attrs);
				String description = name + ". Fits " + application + ". "
						+ (oem ? "Original equipment replacement." : "Aftermarket replacement.");
				skuCsv = sku(skuCsv, skuId, brand, leaf, name, description, price, false, attrs, groupId);
				for (Vehicle v : scope) {
					fitmentCsv = row(fitmentCsv, skuId, v.id());
				}
				inventoryCsv = inventory(inventoryCsv, skuId, leaf.stock(), rng);
			}
		}

		// ---- Files ----
		Files.createDirectories(out);
		StringBuilder brandCsv = row(new StringBuilder(), "id", "name", "type");
		StringBuilder brandMakeCsv = row(new StringBuilder(), "brand_id", "make");
		for (Brand b : brands) {
			brandCsv = row(brandCsv, b.id(), b.name(), b.type());
		}
		for (Map.Entry<String, Brand> e : oemByMake.entrySet()) {
			brandMakeCsv = row(brandMakeCsv, e.getValue().id(), e.getKey());
		}
		StringBuilder categoryCsv = row(new StringBuilder(), "id", "parent_id", "path", "name", "depth", "is_leaf");
		for (Category c : categories) {
			categoryCsv = row(categoryCsv, c.id(), c.parentId() == null ? "" : c.parentId(), c.path(), c.name(),
					c.depth(), c.leaf());
		}
		StringBuilder vehicleCsv = row(new StringBuilder(), "id", "make", "model", "generation", "year", "engine");
		for (Vehicle v : vehicles) {
			vehicleCsv = row(vehicleCsv, v.id(), v.make(), v.model(), v.generation(), v.year(), v.engine());
		}
		write(out, "brand.csv", brandCsv, gzip);
		write(out, "brand_make.csv", brandMakeCsv, gzip);
		write(out, "category.csv", categoryCsv, gzip);
		write(out, "vehicle.csv", vehicleCsv, gzip);
		write(out, "sku.csv", skuCsv, gzip);
		write(out, "fitment.csv", fitmentCsv, gzip);
		write(out, "inventory.csv", inventoryCsv, gzip);
		write(out, "manifest.properties", new StringBuilder("seed=" + seed + "\ncount=" + count
				+ "\ngeneratorVersion=" + GENERATOR_VERSION + "\n"), false);
	}

	// ---------------------------------------------------------------- rows

	private static StringBuilder sku(StringBuilder csv, long id, Brand brand, Leaf leaf, String name,
			String description, double price, boolean universal, Map<String, String> attrs, long groupId) {

		String abbreviation = abbreviation(leaf.category().name());
		String code = String.format(Locale.ROOT, "%s-%s-%05d", brand.code(), abbreviation,
				10000 + (id * 7919) % 90000);
		String json = attrs.entrySet().stream()
				.map(e -> "\"" + e.getKey() + "\":\"" + e.getValue() + "\"")
				.collect(Collectors.joining(",", "{", "}"));

		return row(csv, id, code, name, description, brand.id(), leaf.category().id(),
				String.format(Locale.ROOT, "%.2f", price), "ACTIVE", universal, json, groupId);
	}

	private static StringBuilder inventory(StringBuilder csv, long skuId, int stock, SplittableRandom rng) {
		double roll = rng.nextDouble();
		int onHand;
		int warehouse;
		if (roll < 0.07) {
			onHand = 0;
			warehouse = 0;
		}
		else if (roll < 0.22) {
			onHand = 0;
			warehouse = 5 + rng.nextInt(60);
		}
		else {
			int base = switch (stock) {
				case 2 -> 30;
				case 1 -> 12;
				default -> 5;
			};
			onHand = 1 + rng.nextInt(base);
			warehouse = onHand * (2 + rng.nextInt(6)) + rng.nextInt(20);
		}

		return row(csv, skuId, onHand, warehouse);
	}

	private static Map<String, String> attributes(Archetype a, SplittableRandom rng, Map<String, String> shared) {
		Map<String, String> attrs = new LinkedHashMap<>();
		// The first attribute (for example position) is the same across a group; the second varies.
		attrs.put(a.first().name(), shared != null ? shared.get(a.first().name()) : pick(a.first().values(), rng));
		attrs.put(a.second().name(), pick(a.second().values(), rng));
		return attrs;
	}

	private static String name(String brand, Leaf leaf, Map<String, String> attrs) {
		List<String> values = new ArrayList<>(attrs.values());
		StringBuilder name = new StringBuilder(brand);
		for (int i = 0; i < leaf.archetype().nameAttrs(); i++) {
			name.append(' ').append(values.get(i));
		}
		return name.append(' ').append(leaf.noun()).toString();
	}

	private static String abbreviation(String categoryName) {
		StringBuilder sb = new StringBuilder();
		for (String word : categoryName.split("[^A-Za-z]+")) {
			if (!word.isEmpty() && sb.length() < 4) {
				sb.append(Character.toUpperCase(word.charAt(0)));
			}
		}
		return sb.toString();
	}

	private static <T> T pick(List<T> list, SplittableRandom rng) {
		return list.get(rng.nextInt(list.size()));
	}

	/** Fisher-Yates with the seeded generator, so the order is the same on every run. */
	private static <T> void shuffle(List<T> list, SplittableRandom rng) {
		for (int i = list.size() - 1; i > 0; i--) {
			Collections.swap(list, i, rng.nextInt(i + 1));
		}
	}

	// ---------------------------------------------------------------- input files

	private static List<Generation> readGenerations() {
		return readRows("/seed/vehicle_generations.csv").stream()
				.map(r -> new Generation(r.get("make"), r.get("model"), r.get("generation"),
						Integer.parseInt(r.get("year_from")), Integer.parseInt(r.get("year_to")),
						List.of(r.get("engines").split(";"))))
				.toList();
	}

	private static List<Category> readCategories() {
		List<Map<String, String>> rows = readRows("/seed/categories.csv");
		Map<String, Long> ids = new LinkedHashMap<>();
		for (Map<String, String> r : rows) {
			ids.put(r.get("path"), (long) ids.size() + 1);
		}

		Set<String> parents = new LinkedHashSet<>();
		for (String path : ids.keySet()) {
			if (path.contains("/")) {
				parents.add(path.substring(0, path.lastIndexOf('/')));
			}
		}

		List<Category> categories = new ArrayList<>();
		for (Map<String, String> r : rows) {
			String path = r.get("path");
			Long parent = path.contains("/") ? ids.get(path.substring(0, path.lastIndexOf('/'))) : null;
			categories.add(new Category(ids.get(path), parent, path, r.get("name"), path.split("/").length,
					!parents.contains(path)));
		}

		return categories;
	}

	private static Map<String, Archetype> readArchetypes() {
		Map<String, Archetype> archetypes = new LinkedHashMap<>();
		for (Map<String, String> r : readRows("/seed/part_archetypes.csv")) {
			archetypes.put(r.get("archetype"),
					new Archetype(r.get("archetype"), Integer.parseInt(r.get("name_attrs")),
							new Attr(r.get("attr1"), List.of(r.get("values1").split(";"))),
							new Attr(r.get("attr2"), List.of(r.get("values2").split(";")))));
		}

		return archetypes;
	}

	private static List<Leaf> readLeaves(List<Category> categories, Map<String, Archetype> archetypes) {
		Map<String, Category> byPath = new LinkedHashMap<>();
		categories.forEach(c -> byPath.put(c.path(), c));

		List<Leaf> leaves = new ArrayList<>();
		for (Map<String, String> r : readRows("/seed/part_specs.csv")) {
			Category category = byPath.get(r.get("path"));
			Archetype archetype = archetypes.get(r.get("archetype"));
			boolean hasLeafCategory = category != null && category.leaf();
			if (!hasLeafCategory || archetype == null) {
				throw new IllegalStateException("Bad part spec: " + r);
			}

			leaves.add(new Leaf(category, archetype, r.get("noun"), Integer.parseInt(r.get("price_min")),
					Integer.parseInt(r.get("price_max")), Boolean.parseBoolean(r.get("universal")),
					Boolean.parseBoolean(r.get("engine_specific")), Integer.parseInt(r.get("stock"))));
		}

		long leafCount = categories.stream()
				.filter(Category::leaf)
				.count();
		if (leaves.size() != leafCount) {
			throw new IllegalStateException("part_specs.csv has " + leaves.size() + " rows for " + leafCount
					+ " leaf categories");
		}

		return leaves;
	}

	/** Reads an input file from the class path. Input files have no quoted fields. */
	private static List<Map<String, String>> readRows(String resource) {
		try (InputStream in = SeedGenerator.class.getResourceAsStream(resource)) {
			if (in == null) {
				throw new IllegalStateException("Missing resource " + resource);
			}

			List<String> lines = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
					.filter(l -> !l.isBlank())
					.toList();
			String[] header = lines.get(0).split(",", -1);
			List<Map<String, String>> rows = new ArrayList<>();
			for (String line : lines.subList(1, lines.size())) {
				String[] cells = line.split(",", -1);
				if (cells.length != header.length) {
					throw new IllegalStateException(resource + ": wrong number of columns in: " + line);
				}

				Map<String, String> row = new LinkedHashMap<>();
				for (int i = 0; i < header.length; i++) {
					row.put(header[i], cells[i]);
				}
				rows.add(row);
			}

			return rows;
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	// ---------------------------------------------------------------- output files

	private static StringBuilder row(StringBuilder csv, Object... cells) {
		for (int i = 0; i < cells.length; i++) {
			if (i > 0) {
				csv.append(',');
			}

			String cell = String.valueOf(cells[i]);
			boolean needsQuotes = cell.contains(",") || cell.contains("\"") || cell.contains("\n");
			if (needsQuotes) {
				cell = "\"" + cell.replace("\"", "\"\"") + "\"";
			}
			csv.append(cell);
		}

		return csv.append('\n');
	}

	private static void write(Path dir, String file, StringBuilder content, boolean gzip) throws IOException {
		byte[] bytes = content.toString().getBytes(StandardCharsets.UTF_8);
		if (!gzip) {
			Files.write(dir.resolve(file), bytes);
			return;
		}

		// Java writes a fixed gzip header (no time stamp), so the same input gives the same bytes.
		try (GZIPOutputStream out = new GZIPOutputStream(Files.newOutputStream(dir.resolve(file + ".gz")))) {
			out.write(bytes);
		}
	}

}
