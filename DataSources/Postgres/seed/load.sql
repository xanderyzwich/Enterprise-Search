-- Loads the generated gzipped CSV files (this directory, mounted at /seed) into the schema.
-- Replaces all catalog data. Run by DataSources/Postgres/load.sh as the migrate user.
\set ON_ERROR_STOP on

BEGIN;

TRUNCATE fitment, inventory, sku, vehicle, category, brand_make, brand RESTART IDENTITY;

\echo LOAD brand
\copy brand (id, name, type) FROM PROGRAM 'gunzip -c /seed/brand.csv.gz' WITH (FORMAT csv, HEADER true)
\echo LOAD brand_make
\copy brand_make (brand_id, make) FROM PROGRAM 'gunzip -c /seed/brand_make.csv.gz' WITH (FORMAT csv, HEADER true)
\echo LOAD category
\copy category (id, parent_id, path, name, depth, is_leaf) FROM PROGRAM 'gunzip -c /seed/category.csv.gz' WITH (FORMAT csv, HEADER true)
\echo LOAD vehicle
\copy vehicle (id, make, model, generation, year, engine) FROM PROGRAM 'gunzip -c /seed/vehicle.csv.gz' WITH (FORMAT csv, HEADER true)
\echo LOAD sku
\copy sku (id, sku_code, name, description, brand_id, category_id, price, status, universal, attributes, interchange_group_id) FROM PROGRAM 'gunzip -c /seed/sku.csv.gz' WITH (FORMAT csv, HEADER true)
\echo LOAD fitment
\copy fitment (sku_id, vehicle_id) FROM PROGRAM 'gunzip -c /seed/fitment.csv.gz' WITH (FORMAT csv, HEADER true)
\echo LOAD inventory
\copy inventory (sku_id, on_hand, warehouse) FROM PROGRAM 'gunzip -c /seed/inventory.csv.gz' WITH (FORMAT csv, HEADER true)

-- The ids came from the files, so move each sequence past the largest id.
SELECT setval(pg_get_serial_sequence('brand', 'id'), (SELECT max(id) FROM brand));
SELECT setval(pg_get_serial_sequence('category', 'id'), (SELECT max(id) FROM category));
SELECT setval(pg_get_serial_sequence('vehicle', 'id'), (SELECT max(id) FROM vehicle));
SELECT setval(pg_get_serial_sequence('sku', 'id'), (SELECT max(id) FROM sku));

COMMIT;

SELECT 'skus' AS loaded, count(*) FROM sku
UNION ALL SELECT 'fitment rows', count(*) FROM fitment
UNION ALL SELECT 'vehicles', count(*) FROM vehicle
UNION ALL SELECT 'brands', count(*) FROM brand;
