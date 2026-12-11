# Postgres

System of record.

## Running

```bash
./DataSources/Postgres/start.sh            # from the repository root
./DataSources/Postgres/stop.sh             # keeps the data
./DataSources/Postgres/stop.sh --volumes   # deletes the data volume
./DataSources/Postgres/migrate.sh          # creates or updates the schema
./DataSources/Postgres/load.sh             # loads the seed data (replaces the catalog)
```

The scripts read `config/local.env` by default. Use another file with
`CONFIG_FILE=path/to/file`.

- **Local mode** (`POSTGRES_MODE=local`): `start.sh` runs the container from
  [compose.yaml](compose.yaml) and waits for its `pg_isready` health check.
- **Remote mode** (`POSTGRES_MODE=remote`): `start.sh` and `stop.sh` do nothing. The
  API and the init scripts connect to `POSTGRES_HOST:POSTGRES_PORT` instead. Set
  `POSTGRES_SSLMODE=require` for a real remote database.
- Image: `postgres:17` (pinned; the API's Testcontainers tests use the same version).
- Variables: `POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER`,
  `POSTGRES_PASSWORD`, `POSTGRES_SSLMODE`, `POSTGRES_MIGRATE_USER`,
  `POSTGRES_MIGRATE_PASSWORD`. The local defaults are development
  credentials only.
- Data lives in the named volume `postgres-data`.
- Port 5432 already in use? Change `POSTGRES_PORT` in the config file.

## Schema and migrations

The migration files are in [migrations](migrations). Flyway applies them in version order
and records them in the table `flyway_schema_history`.

```bash
./DataSources/Postgres/migrate.sh
```

- `./run.sh` runs `migrate.sh` for a local database. It never changes a remote database.
  For a remote database, run `migrate.sh` yourself.
- The script runs the Flyway container (the same version as the API's tests use). It
  connects as `POSTGRES_MIGRATE_USER`. If that is not set, it uses `POSTGRES_USER`.
- The API never migrates the database. Its account needs only to read and write data.
- Running the script again changes nothing.
- To change the schema, add a new file (`V2__description.sql`). Never edit an applied file.
- The API tests apply the same files to a throwaway database and check the constraints.

```mermaid
erDiagram
    brand ||--o{ brand_make : covers
    brand ||--o{ sku : makes
    category ||--o{ sku : contains
    category ||--o{ category : "has children"
    sku ||--o{ fitment : fits
    vehicle ||--o{ fitment : "is fitted by"
    sku ||--|| inventory : "has stock"
```

| Table | Contents |
|---|---|
| `brand` | OEM and aftermarket brands |
| `brand_make` | The makes each brand covers |
| `category` | The category tree |
| `vehicle` | One row for each year and engine of a generation |
| `sku` | The products, with a `universal` flag, part attributes in `jsonb` and an `interchange_group_id` (SKUs that can replace each other share it) |
| `fitment` | One row for each SKU and vehicle it fits |
| `inventory` | Stock for each SKU: on hand in the store, and in the warehouse |

The rules for the data are in [docs/data-rules.md](../../docs/data-rules.md).

## Seed data

The directory [seed](seed) holds the generated catalog as gzipped CSV files (50,000 SKUs)
and `load.sql`. Make new files with `API/seed.sh`.

```bash
./DataSources/Postgres/load.sh             # replace all catalog data with the seed files
./DataSources/Postgres/load.sh --if-empty  # do nothing when SKUs are already loaded
```

- `./run.sh` runs `load.sh --if-empty` for a local database, after the migration. A remote
  database is never loaded by `run.sh`.
- The load is one transaction. It replaces all catalog data, then moves the id sequences
  past the loaded ids.
- The script runs `psql` in a `postgres:17` container, as the migrate account. Loading about
  50,000 SKUs and 440,000 fitment rows takes a few seconds.

Status: container scripts, schema and seed data are done.
