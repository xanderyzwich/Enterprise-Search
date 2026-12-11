# Postgres

System of record.

## Running

Defined in [compose.yaml](compose.yaml) and included by the root `compose.yaml`.
From the repository root:

```bash
docker compose up -d --wait postgres
```

- Image: `postgres:17` (pinned; the API's Testcontainers tests use the same version)
- Defaults: database, user and password are all `partsearch`, port `5432`. Override any
  of them with `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` and `POSTGRES_PORT`
  (copy `.env.example` to `.env`). These are local development credentials only.
- Data lives in the named volume `postgres-data`. Remove it with
  `docker compose down -v`.
- A health check (`pg_isready`) lets other services wait for it.
- Port 5432 already in use? Set `POSTGRES_PORT` to another value.

## Planned contents

- Flyway migrations defining the schema (SKUs, category tree, vehicles, fitment,
  cross-reference part numbers)
- Committed seed data files (gzipped CSV or JSONL) loaded on first start

Status: container running; schema and seed data not yet created.
