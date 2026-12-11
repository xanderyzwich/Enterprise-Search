package com.example.partsearch.support;

import java.io.IOException;

import javax.sql.DataSource;

import co.elastic.clients.elasticsearch.ElasticsearchClient;

import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * A small catalog for tests that need real Postgres and Elasticsearch. It applies the real
 * migration files, inserts rows and removes everything again.
 */
public class TestCatalog {

	private final JdbcTemplate jdbc;

	private final DataSource dataSource;

	private final ElasticsearchClient client;

	public TestCatalog(JdbcTemplate jdbc, DataSource dataSource, ElasticsearchClient client) {
		this.jdbc = jdbc;
		this.dataSource = dataSource;
		this.client = client;
	}

	/** Creates the schema if needed, then empties the catalog and deletes every parts index. */
	public void reset() throws IOException {
		Flyway.configure().dataSource(dataSource).locations("filesystem:../DataSources/Postgres/migrations").load()
				.migrate();
		deleteIndices();
		clear();
	}

	public void clear() {
		jdbc.execute("truncate fitment, inventory, sku, vehicle, category, brand_make, brand restart identity cascade");
	}

	public void deleteIndices() throws IOException {
		// Elasticsearch refuses wildcard deletes, so list the names first.
		var existing = client.indices().get(g -> g.index("parts-*").ignoreUnavailable(true).allowNoIndices(true));
		for (String name : existing.indices().keySet()) {
			client.indices().delete(d -> d.index(name));
		}
	}

	public long brand(String name, String type) {
		return jdbc.queryForObject("insert into brand (name, type) values (?, ?) returning id", Long.class, name, type);
	}

	public long category(Long parent, String path, String name) {
		return jdbc.queryForObject(
				"insert into category (parent_id, path, name, depth, is_leaf) values (?, ?, ?, ?, ?) returning id",
				Long.class, parent, path, name, parent == null ? 1 : 2, parent != null);
	}

	public long vehicle(String make, String model, String generation, int year, String engine) {
		return jdbc.queryForObject(
				"insert into vehicle (make, model, generation, year, engine) values (?, ?, ?, ?, ?) returning id",
				Long.class, make, model, generation, year, engine);
	}

	public long sku(String code, String name, long brand, long category, String price, boolean universal, long group) {
		return sku(code, name, brand, category, price, universal, group, "ACTIVE");
	}

	public long sku(String code, String name, long brand, long category, String price, boolean universal, long group,
			String status) {
		return jdbc.queryForObject("""
				insert into sku (sku_code, name, description, brand_id, category_id, price, status, universal,
				                 attributes, interchange_group_id)
				values (?, ?, ?, ?, ?, ?::numeric, ?, ?, '{"position":"front"}'::jsonb, ?) returning id
				""", Long.class, code, name, name + ". Test part.", brand, category, price, status, universal, group);
	}

	public void fit(long sku, long vehicle) {
		jdbc.update("insert into fitment (sku_id, vehicle_id) values (?, ?)", sku, vehicle);
	}

	public void stock(long sku, int onHand, int warehouse) {
		jdbc.update("insert into inventory (sku_id, on_hand, warehouse) values (?, ?, ?)", sku, onHand, warehouse);
	}

	public void setPrice(long sku, String price) {
		jdbc.update("update sku set price = ?::numeric where id = ?", price, sku);
	}

	public void deleteSku(long sku) {
		jdbc.update("delete from fitment where sku_id = ?", sku);
		jdbc.update("delete from inventory where sku_id = ?", sku);
		jdbc.update("delete from sku where id = ?", sku);
	}

	/**
	 * The catalog most search tests use. Ids are returned by code through {@link Parts}.
	 *
	 * <pre>
	 * HON-BP-10001 Honda OEM Brake Pads              89.99  fits Civic 2015, Accord 2017
	 * CAL-BP-20002 Calloway Parts Ceramic Brake Pads 59.99  fits Civic 2015
	 * BRI-BP-20003 Brightwater Auto Semi-Metallic Brake Pads 44.50 fits Civic 2015, Civic 2016
	 * CAL-BR-30001 Calloway Parts Brake Rotor       120.00  fits Civic 2015
	 * TOY-BP-40001 Toyota OEM Brake Pads             95.00  fits Camry 2015
	 * CAL-WB-50001 Calloway Parts Wiper Blade        12.50  universal
	 * BRI-WB-50002 Brightwater Auto Wiper Blade       9.99  universal
	 * CAL-BP-99999 Calloway Parts Old Brake Pads     30.00  DISCONTINUED, fits Civic 2015
	 * </pre>
	 */
	public Parts standardParts() {
		long honda = brand("Honda OEM", "OEM");
		long toyota = brand("Toyota OEM", "OEM");
		long calloway = brand("Calloway Parts", "AFTERMARKET");
		long brightwater = brand("Brightwater Auto", "AFTERMARKET");
		long brakes = category(null, "brakes", "Brakes");
		long pads = category(brakes, "brakes/brake-pads", "Brake Pads");
		long rotors = category(brakes, "brakes/brake-rotors", "Brake Rotors");
		long wipersGroup = category(null, "wipers", "Wipers");
		long wipers = category(wipersGroup, "wipers/wiper-blades", "Wiper Blades");
		long civic2015 = vehicle("Honda", "Civic", "FB", 2015, "1.8L I4");
		long civic2016 = vehicle("Honda", "Civic", "FC", 2016, "1.5L I4");
		long accord2017 = vehicle("Honda", "Accord", "CR", 2017, "2.4L I4");
		long camry2015 = vehicle("Toyota", "Camry", "XV50", 2015, "2.5L I4");

		long hondaPads = sku("HON-BP-10001", "Honda OEM Brake Pads", honda, pads, "89.99", false, 1);
		long callowayPads = sku("CAL-BP-20002", "Calloway Parts Ceramic Brake Pads", calloway, pads, "59.99", false, 1);
		long brightwaterPads = sku("BRI-BP-20003", "Brightwater Auto Semi-Metallic Brake Pads", brightwater, pads,
				"44.50", false, 1);
		long rotor = sku("CAL-BR-30001", "Calloway Parts Brake Rotor", calloway, rotors, "120.00", false, 2);
		long toyotaPads = sku("TOY-BP-40001", "Toyota OEM Brake Pads", toyota, pads, "95.00", false, 3);
		long callowayWiper = sku("CAL-WB-50001", "Calloway Parts Wiper Blade", calloway, wipers, "12.50", true, 4);
		long brightwaterWiper = sku("BRI-WB-50002", "Brightwater Auto Wiper Blade", brightwater, wipers, "9.99", true,
				4);
		long oldPads = sku("CAL-BP-99999", "Calloway Parts Old Brake Pads", calloway, pads, "30.00", false, 5,
				"DISCONTINUED");

		fit(hondaPads, civic2015);
		fit(hondaPads, accord2017);
		fit(callowayPads, civic2015);
		fit(brightwaterPads, civic2015);
		fit(brightwaterPads, civic2016);
		fit(rotor, civic2015);
		fit(toyotaPads, camry2015);
		fit(oldPads, civic2015);

		stock(hondaPads, 0, 0);
		stock(callowayPads, 8, 40);
		stock(brightwaterPads, 3, 25);
		stock(rotor, 2, 10);
		stock(toyotaPads, 5, 5);
		stock(callowayWiper, 20, 100);
		stock(brightwaterWiper, 0, 60);
		stock(oldPads, 0, 0);
		return new Parts(hondaPads, callowayPads, brightwaterPads, rotor, toyotaPads, callowayWiper, brightwaterWiper,
				oldPads);
	}

	public record Parts(long hondaPads, long callowayPads, long brightwaterPads, long rotor, long toyotaPads,
			long callowayWiper, long brightwaterWiper, long oldPads) {
	}

}
