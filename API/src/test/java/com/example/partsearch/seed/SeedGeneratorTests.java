package com.example.partsearch.seed;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The generator needs no Spring and no containers, so these tests run in seconds. */
class SeedGeneratorTests {

	private static final String[] FILES = { "brand.csv", "brand_make.csv", "category.csv", "vehicle.csv", "sku.csv",
			"fitment.csv", "inventory.csv", "manifest.properties" };

	@TempDir
	Path tmp;

	@Test
	void producesTheRequestedNumberOfSkusAndFollowsTheRules() throws IOException {
		Path out = tmp.resolve("a");
		SeedGenerator.generate(42, 500, out);
		assertThat(Csv.read(Files.readString(out.resolve("sku.csv")))).hasSize(500);
		assertThat(SeedRules.violations(out)).isEmpty();
	}

	@Test
	void followsTheRulesForOtherSeedsAndSizes() throws IOException {
		for (long seed : List.of(1L, 7L, 2024L)) {
			for (int count : List.of(3, 4, 5, 50, 1234)) {
				Path out = tmp.resolve(seed + "-" + count);
				SeedGenerator.generate(seed, count, out);
				assertThat(Csv.read(Files.readString(out.resolve("sku.csv")))).hasSize(count);
				assertThat(SeedRules.violations(out)).as("seed %d count %d", seed, count).isEmpty();
			}
		}
	}

	@Test
	void theRulesCheckNoticesBrokenData() throws IOException {
		Path out = tmp.resolve("broken");
		SeedGenerator.generate(42, 100, out);
		// Remove the fitment of SKU 1 (F1), the inventory of the last SKU (I1) and one make's OEM brand (B2).
		List<String> fitment = Files.readAllLines(out.resolve("fitment.csv")).stream()
				.filter(l -> !l.startsWith("1,")).toList();
		Files.write(out.resolve("fitment.csv"), fitment);
		List<String> inventory = Files.readAllLines(out.resolve("inventory.csv"));
		Files.write(out.resolve("inventory.csv"), inventory.subList(0, inventory.size() - 1));
		List<String> brandMake = Files.readAllLines(out.resolve("brand_make.csv"));
		Files.write(out.resolve("brand_make.csv"), brandMake.subList(0, brandMake.size() - 1));
		assertThat(SeedRules.violations(out)).anyMatch(v -> v.startsWith("F1:")).anyMatch(v -> v.startsWith("I1:"))
				.anyMatch(v -> v.startsWith("B2:"));
	}

	@Test
	void theSameSeedGivesTheSameFilesAndAnotherSeedDoesNot() throws IOException {
		SeedGenerator.generate(42, 300, tmp.resolve("one"));
		SeedGenerator.generate(42, 300, tmp.resolve("two"));
		SeedGenerator.generate(43, 300, tmp.resolve("three"));
		for (String file : FILES) {
			assertThat(Files.readString(tmp.resolve("one").resolve(file))).as(file)
					.isEqualTo(Files.readString(tmp.resolve("two").resolve(file)));
		}
		assertThat(Files.readString(tmp.resolve("one/sku.csv")))
				.isNotEqualTo(Files.readString(tmp.resolve("three/sku.csv")));
	}

}
