package com.example.partsearch.support;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.zip.GZIPInputStream;
import javax.sql.DataSource;

import org.postgresql.PGConnection;

/**
 * The real catalog for tests that need real data: the committed seed in
 * {@code DataSources/Postgres/seed} (50,000 parts), loaded with COPY in the order of
 * {@code load.sql}. Use it after {@link TestCatalog#reset()}, which creates the schema.
 */
public final class SeedCatalog {

	private static final Path SEED = Path.of("../DataSources/Postgres/seed");

	private record Table(String name, String columns) {
	}

	/** The load order of load.sql: a table comes after the tables it points to. */
	private static final List<Table> TABLES = List.of(
			new Table("brand", "id, name, type"),
			new Table("brand_make", "brand_id, make"),
			new Table("category", "id, parent_id, path, name, depth, is_leaf"),
			new Table("vehicle", "id, make, model, generation, year, engine"),
			new Table("sku", "id, sku_code, name, description, brand_id, category_id, price, status, universal, attributes, interchange_group_id"),
			new Table("fitment", "sku_id, vehicle_id"),
			new Table("inventory", "sku_id, on_hand, warehouse"));

	private SeedCatalog() {
	}

	/** Loads every table. The tables must be empty. */
	public static void load(DataSource dataSource) throws SQLException, IOException {
		try (Connection connection = dataSource.getConnection()) {
			PGConnection postgres = connection.unwrap(PGConnection.class);
			for (Table table : TABLES) {
				try (Reader in = new InputStreamReader(new GZIPInputStream(Files.newInputStream(SEED.resolve(table.name() + ".csv.gz"))),
						StandardCharsets.UTF_8)) {
					postgres.getCopyAPI().copyIn("COPY " + table.name() + " (" + table.columns() + ") FROM STDIN WITH (FORMAT csv, HEADER true)", in);
				}
			}
			// The ids came from the files, so move each sequence past the largest id.
			try (Statement statement = connection.createStatement()) {
				for (String table : List.of("brand", "category", "vehicle", "sku")) {
					statement.execute("select setval(pg_get_serial_sequence('" + table + "', 'id'), (select max(id) from " + table + "))");
				}
			}
		}
	}

}
