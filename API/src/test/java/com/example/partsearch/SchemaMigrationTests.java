package com.example.partsearch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Applies the real migration files (the ones migrate.sh applies) to a throwaway Postgres
 * and checks the constraints. Each test rolls back its changes.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class SchemaMigrationTests {

	private static final String MIGRATIONS = "filesystem:../DataSources/Postgres/migrations";

	@Autowired
	private DataSource dataSource;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void migrate() {
		Flyway.configure().dataSource(dataSource).locations(MIGRATIONS).load().migrate();
	}

	@Test
	void createsTheTablesAndMigratingAgainDoesNothing() {
		List<String> tables = jdbc.queryForList(
				"select table_name from information_schema.tables where table_schema = 'public'", String.class);
		assertThat(tables).contains("brand", "brand_make", "category", "vehicle", "sku", "fitment",
				"inventory");
		assertThat(Flyway.configure().dataSource(dataSource).locations(MIGRATIONS).load().migrate()
				.migrationsExecuted).isZero();
	}

	@Test
	void aSkuCanFitManyVehicles() {
		long sku = insertSku("SKU-1", 19.99);
		long first = insertVehicle(2014);
		long second = insertVehicle(2015);
		jdbc.update("insert into fitment (sku_id, vehicle_id) values (?, ?), (?, ?)", sku, first, sku, second);
		assertThat(jdbc.queryForObject("select count(*) from fitment where sku_id = ?", Integer.class, sku))
				.isEqualTo(2);
	}

	@Test
	void skusInTheSameInterchangeGroupAreFoundTogether() {
		insertSku("SKU-6", 30, 77L);
		insertSku("SKU-7", 20, 77L);
		insertSku("SKU-8", 25, 78L);
		assertThat(jdbc.queryForList("select sku_code from sku where interchange_group_id = 77 order by sku_code",
				String.class)).containsExactly("SKU-6", "SKU-7");
	}

	@Test
	void rejectsABrandTypeThatIsNotOemOrAftermarket() {
		assertThatThrownBy(() -> jdbc.update("insert into brand (name, type) values ('X', 'OTHER')"))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void rejectsAPriceThatIsNotPositive() {
		assertThatThrownBy(() -> insertSku("SKU-2", 0)).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void rejectsFitmentForAVehicleThatDoesNotExist() {
		long sku = insertSku("SKU-3", 5);
		assertThatThrownBy(() -> jdbc.update("insert into fitment (sku_id, vehicle_id) values (?, ?)", sku, -1L))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void aSkuHasOneInventoryRowAndStockCannotBeNegative() {
		long sku = insertSku("SKU-4", 5);
		jdbc.update("insert into inventory (sku_id, on_hand, warehouse) values (?, 3, 40)", sku);
		assertThatThrownBy(() -> jdbc.update("insert into inventory (sku_id, on_hand, warehouse) values (?, 1, 1)", sku))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void rejectsNegativeStock() {
		long sku = insertSku("SKU-5", 5);
		assertThatThrownBy(() -> jdbc.update("insert into inventory (sku_id, on_hand, warehouse) values (?, -1, 0)", sku))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	private long insertSku(String code, double price) {
		return insertSku(code, price, 1L);
	}

	private long insertSku(String code, double price, long group) {
		long brand = jdbc.queryForObject(
				"insert into brand (name, type) values (?, 'AFTERMARKET') returning id", Long.class, code + "-brand");
		long category = jdbc.queryForObject(
				"insert into category (path, name, depth, is_leaf) values (?, 'Test', 1, true) returning id",
				Long.class, code + "-category");
		return jdbc.queryForObject(
				"insert into sku (sku_code, name, description, brand_id, category_id, price, interchange_group_id) "
						+ "values (?, 'Test part', 'Test part', ?, ?, ?, ?) returning id",
				Long.class, code, brand, category, price, group);
	}

	private long insertVehicle(int year) {
		return jdbc.queryForObject(
				"insert into vehicle (make, model, generation, year, engine) values ('Toyota', 'Camry', 'XV50', ?, '2.5L I4') returning id",
				Long.class, year);
	}

}
