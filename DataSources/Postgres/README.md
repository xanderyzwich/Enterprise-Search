# Postgres

System of record.

## Running

```bash
./DataSources/Postgres/start.sh            # from the repository root
./DataSources/Postgres/stop.sh             # keeps the data
./DataSources/Postgres/stop.sh --volumes   # deletes the data volume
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
  `POSTGRES_PASSWORD`, `POSTGRES_SSLMODE`. The local defaults are development
  credentials only.
- Data lives in the named volume `postgres-data`.
- Port 5432 already in use? Change `POSTGRES_PORT` in the config file.

## Planned contents

- Flyway migrations defining the schema (SKUs, category tree, vehicles, fitment,
  cross-reference part numbers), applied by a separate migrate step
- Committed seed data files (gzipped CSV or JSONL) and a script that loads them

Status: container scripts done; schema and seed data not yet created.
