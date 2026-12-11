package com.example.partsearch.seed;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The seed data in the repository is what the generator makes, and it follows the rules. */
class CommittedSeedDataTests {

	private static final Path COMMITTED = Path.of("../DataSources/Postgres/seed");

	private static final String[] FILES = { "brand.csv", "brand_make.csv", "category.csv", "vehicle.csv", "sku.csv",
			"fitment.csv", "inventory.csv", "manifest.properties" };

	@TempDir
	Path tmp;

	@Test
	void theCommittedFilesAreWhatTheGeneratorMakes() throws IOException {
		Properties manifest = new Properties();
		try (var in = Files.newInputStream(COMMITTED.resolve("manifest.properties"))) {
			manifest.load(in);
		}
		SeedGenerator.generate(Long.parseLong(manifest.getProperty("seed")),
				Integer.parseInt(manifest.getProperty("count")), tmp);
		for (String file : FILES) {
			assertThat(Csv.readText(COMMITTED, file)).as("%s differs from the generator output", file)
					.isEqualTo(Csv.readText(tmp, file));
		}
		assertThat(manifest.getProperty("generatorVersion")).isEqualTo(SeedGenerator.GENERATOR_VERSION);
	}

	@Test
	void theCommittedDataFollowsTheRules() throws IOException {
		assertThat(SeedRules.violations(COMMITTED)).isEmpty();
	}

	@Test
	void theLoaderIsNextToTheData() {
		assertThat(COMMITTED.resolve("load.sql")).exists();
	}

}
